import { spawn } from 'node:child_process';
import { randomUUID } from 'node:crypto';
import { readFile } from 'node:fs/promises';
import path from 'node:path';
import { Readable, Writable } from 'node:stream';
import { stripVTControlCharacters } from 'node:util';
import {
  client, methods, ndJsonStream, PROTOCOL_VERSION, RequestError,
  type AgentCapabilities, type ClientConnection, type ContentBlock, type NewSessionRequest,
  type PermissionOption, type RequestPermissionRequest, type RequestPermissionResponse,
  type SessionConfigOption, type SessionConfigSelectOption, type SessionModeState, type SessionNotification,
  type ToolKind,
} from '@agentclientprotocol/sdk';
import type { GatewayConfig } from './config.js';

export type PromptStatus = 'thinking' | 'streaming';
export interface DiscoveredModel { id: string; name: string }
export interface DiscoveredMode { id: string; name: string; description?: string }
export interface PermissionRequest {
  requestId: string;
  chatId: string;
  title: string;
  kind?: ToolKind;
  toolName?: string;
  detail?: string;
  locations?: string[];
  timeoutMs?: number;
  options: Array<Pick<PermissionOption, 'optionId' | 'name' | 'kind'>>;
}

export interface PromptRequest {
  chatId: string;
  acpSessionId?: string | null;
  cwd: string;
  model?: string | null;
  thinkingLevel?: string | null;
  mode?: string | null;
  text: string;
  imagePath?: string;
  imageMimeType?: string;
  attachmentName?: string;
  attachmentSize?: number;
  attachmentIsImage?: boolean;
  replyToText?: string;
  casualMobileStyle?: boolean;
  systemPrompt?: string;
  casualStylePrompt?: string;
  callbacks: {
    onSessionId(sessionId: string): void;
    onStatus(status: PromptStatus): void;
    onDelta(text: string): void;
    onPermissionRequest(request: PermissionRequest): void;
    onPermissionResolved?(requestId: string): void;
  };
}

export interface IAgentBridge {
  sendPrompt(request: PromptRequest): Promise<void>;
  cancel(chatId: string): Promise<void>;
  respondPermission(requestId: string, optionId: string): boolean;
  getDiscoveredModels(): DiscoveredModel[];
  getDiscoveredThinkingLevels(): string[];
  getDiscoveredModes?(): DiscoveredMode[];
  getDefaultModel?(): string | null;
  getDefaultThinkingLevel?(): string | null;
  getDefaultMode?(): string | null;
  warmup?(cwd: string): Promise<void>;
  resetAnnouncements?(): void;
  isReady(): boolean;
  ensureConnected(): Promise<void>;
  dispose(): Promise<void>;
}

export class AgentBridgeError extends Error {}

const loginMessage = '电脑端尚未安装或登录 agy CLI，请先在终端完成 agy 登录';
const permissionTimeout = 120_000;
export const SAFE_AUTO_APPROVE_TOOLS = new Set<ToolKind>(['read', 'search', 'think']);
const cancelled: RequestPermissionResponse = { outcome: { outcome: 'cancelled' } };
const selected = (optionId: string): RequestPermissionResponse => ({ outcome: { outcome: 'selected', optionId } });
const agentMethods = methods.agent.session;
const requestTimeout = 20_000;

type SelectOption = Extract<SessionConfigOption, { type: 'select' }>;
type Selection = 'model' | 'thought_level' | 'mode';
const selectionIds: Record<Selection, string[]> = {
  model: ['model'],
  thought_level: ['thoughtlevel', 'thinkinglevel', 'reasoningeffort'],
  mode: ['mode'],
};
const unsupportedSelection: Record<Selection, string> = {
  model: '当前 agy 会话不支持所选模型',
  thought_level: '当前 agy 会话不支持所选思考级别',
  mode: '当前 agy 会话不支持所选权限模式',
};

interface Session {
  id: string;
  cwd: string;
  options: SessionConfigOption[];
  modes?: SessionModeState | null;
  defaults: Partial<Record<Selection, string>>;
}

interface ProcessState {
  connection: ClientConnection;
  capabilities: AgentCapabilities;
  closed: Promise<void>;
  stderr: string;
  unexpectedExit?: string;
  launchError?: NodeJS.ErrnoException;
  sessions: Map<string, Session>;
  promptedSessions: Map<string, RunningPrompt>;
}

interface RunningPrompt {
  input: PromptRequest;
  abort: AbortController;
  process?: ProcessState;
  sessionId?: string;
  cancelTimer?: NodeJS.Timeout;
}

interface PendingPermission {
  optionIds: Set<string>;
  finish(response: RequestPermissionResponse): void;
}

function findOption(options: SessionConfigOption[], kind: Selection): SelectOption | undefined {
  return options.find((option): option is SelectOption =>
    option.type === 'select' && (option.category === kind ||
      selectionIds[kind].includes(option.id.toLowerCase().replace(/[^a-z]/g, ''))));
}

function values(option: SelectOption | undefined): SessionConfigSelectOption[] {
  return option?.options.flatMap((entry) => 'options' in entry ? entry.options : [entry]) ?? [];
}

function isAuthError(error: unknown): boolean {
  return (error instanceof RequestError && error.code === RequestError.authRequired().code) ||
    (error instanceof Error && /authentication required|not (?:logged|signed) in|(?:login|sign.in) required|unauthenticated/i.test(error.message));
}

function sanitizeDisplayText(text: string): string {
  return stripVTControlCharacters(text).replace(/[\p{Cc}\p{Cf}\p{Zl}\p{Zp}]/gu, '').trim();
}

function summarizePermissionInput(rawInput: unknown): string | undefined {
  const summarize = (text: string) => sanitizeDisplayText(text).slice(0, 300)
    .replace(/[\uD800-\uDBFF]$/u, '') || undefined;
  if (typeof rawInput === 'string') return summarize(rawInput);
  if (rawInput == null) return undefined;
  if (typeof rawInput === 'object' && !Array.isArray(rawInput)) {
    const fields = new Map(Object.entries(rawInput).map(([key, value]) => [key.toLowerCase(), value]));
    for (const key of ['commandline', 'command', 'cmd', 'script', 'path', 'filepath', 'targetfile', 'url', 'uri', 'query']) {
      const value = fields.get(key);
      if (typeof value !== 'string') continue;
      const detail = summarize(value);
      if (detail) return detail;
    }
  }
  const json = JSON.stringify(rawInput);
  return json && json !== '{}' && json !== '[]' ? summarize(json) : undefined;
}

export class AcpAgentBridge implements IAgentBridge {
  private process?: ProcessState;
  private connecting?: Promise<ProcessState>;
  private disposed = false;
  private ready = false;
  private models: DiscoveredModel[] = [];
  private thinkingLevels: string[] = [];
  private modes: DiscoveredMode[] = [];
  private defaultModel: string | null = null;
  private defaultThinkingLevel: string | null = null;
  private defaultMode: string | null = null;
  private readonly running = new Map<string, RunningPrompt>();
  private readonly permissions = new Map<string, PendingPermission>();
  private readonly announcedSessions = new Set<string>();

  constructor(
    private readonly config: Pick<
      GatewayConfig,
      'agyPath' | 'proxyUrl' | 'autoApproveSafe' | 'autoApproveAll' | 'allowOutboundFiles'
    >,
  ) {}

  isReady(): boolean {
    return this.ready && this.process?.connection.signal.aborted === false;
  }

  getDiscoveredModels(): DiscoveredModel[] {
    return this.models.map((model) => ({ ...model }));
  }

  getDiscoveredThinkingLevels(): string[] {
    return [...this.thinkingLevels];
  }

  getDiscoveredModes(): DiscoveredMode[] {
    return this.modes.map((mode) => ({ ...mode }));
  }

  getDefaultModel(): string | null {
    return this.defaultModel;
  }

  getDefaultThinkingLevel(): string | null {
    return this.defaultThinkingLevel;
  }

  getDefaultMode(): string | null {
    return this.defaultMode;
  }

  resetAnnouncements(): void {
    this.announcedSessions.clear();
  }

  async warmup(cwd: string): Promise<void> {
    if (!this.config.agyPath || this.models.length > 0) return;
    const state = await this.getProcess();
    const created = await state.connection.agent.request(
      agentMethods.new,
      { cwd: path.resolve(cwd), mcpServers: [] },
      { cancellationSignal: AbortSignal.timeout(requestTimeout), stopWaitingOnCancel: true },
    );
    this.discover(created.configOptions ?? [], created.modes);
    this.ready = true;
    if (state.capabilities.sessionCapabilities?.close) {
      await state.connection.agent.request(
        agentMethods.close,
        { sessionId: created.sessionId },
        { cancellationSignal: AbortSignal.timeout(5000), stopWaitingOnCancel: true },
      ).catch(() => {});
    }
  }

  async ensureConnected(): Promise<void> {
    await this.getProcess();
  }

  async sendPrompt(input: PromptRequest): Promise<void> {
    if (this.running.has(input.chatId)) throw new AgentBridgeError('此对话正在生成回复，请稍后再试');
    const turn: RunningPrompt = { input, abort: new AbortController() };
    this.running.set(input.chatId, turn);
    try {
      const state = await this.getProcess();
      turn.process = state;
      if (turn.abort.signal.aborted) return;
      const session = await this.getSession(state, turn);
      if (turn.abort.signal.aborted) return;
      this.ready = true;
      input.callbacks.onSessionId(session.id);
      await this.applyChoice(state, session, turn, 'model', input.model);
      await this.applyChoice(state, session, turn, 'thought_level', input.thinkingLevel);
      await this.applyChoice(state, session, turn, 'mode', input.mode);
      const firstInProcess = !this.announcedSessions.has(session.id);
      this.announcedSessions.add(session.id);
      const prompt = await this.buildPrompt(input, state.capabilities, firstInProcess);
      if (turn.abort.signal.aborted) return;

      turn.sessionId = session.id;
      state.promptedSessions.set(session.id, turn);
      await state.connection.agent.request(agentMethods.prompt, { sessionId: session.id, prompt });
    } catch (error) {
      if (turn.abort.signal.aborted) return;
      const state = turn.process;
      // ACP can observe stdout closing before the subprocess emits 'close'.
      if (state?.connection.signal.aborted) await state.closed;
      if (turn.abort.signal.aborted) return;
      if (isAuthError(error) || (state?.connection.signal.aborted && this.loginFailed(state))) {
        this.ready = false;
        throw new AgentBridgeError(loginMessage, { cause: error });
      }
      if (state?.unexpectedExit) throw new AgentBridgeError(state.unexpectedExit, { cause: error });
      if (error instanceof AgentBridgeError) throw error;
      throw new AgentBridgeError('agy CLI 未能完成请求，请稍后重试', { cause: error });
    } finally {
      turn.abort.abort();
      if (turn.cancelTimer) clearTimeout(turn.cancelTimer);
      if (turn.sessionId) turn.process?.promptedSessions.delete(turn.sessionId);
      this.running.delete(input.chatId);
    }
  }

  async cancel(chatId: string): Promise<void> {
    const turn = this.running.get(chatId);
    if (!turn || turn.abort.signal.aborted) return;
    turn.abort.abort();
    if (!turn.sessionId || !turn.process || turn.process.connection.signal.aborted) return;
    const { connection } = turn.process;
    turn.cancelTimer = setTimeout(() => connection.close(), 10_000).unref();
    await connection.agent.notify(agentMethods.cancel, { sessionId: turn.sessionId }).catch(() => {});
  }

  respondPermission(requestId: string, optionId: string): boolean {
    const pending = this.permissions.get(requestId);
    if (!pending?.optionIds.has(optionId)) return false;
    pending.finish(selected(optionId));
    return true;
  }

  async dispose(): Promise<void> {
    this.disposed = true;
    this.ready = false;
    for (const turn of this.running.values()) turn.abort.abort();
    const state = this.process;
    if (!state) return;
    state.connection.close();
    await state.closed;
  }

  private getProcess(): Promise<ProcessState> {
    if (this.disposed) return Promise.reject(new AgentBridgeError('电脑端网关正在关闭'));
    if (this.connecting) return this.connecting;
    if (this.process && !this.process.connection.signal.aborted) return Promise.resolve(this.process);
    this.connecting = this.startProcess().finally(() => { this.connecting = undefined; });
    return this.connecting;
  }

  private async startProcess(): Promise<ProcessState> {
    if (!this.config.agyPath) throw new AgentBridgeError(loginMessage);
    const env = { ...process.env };
    delete env.PAIR_TOKEN;
    if (this.config.proxyUrl && !env.HTTP_PROXY && !env.HTTPS_PROXY && !env.http_proxy && !env.https_proxy) {
      env.HTTP_PROXY = this.config.proxyUrl;
      env.HTTPS_PROXY = this.config.proxyUrl;
      env.ALL_PROXY = this.config.proxyUrl;
      env.NO_PROXY = env.NO_PROXY || '127.0.0.1,localhost,::1';
    }
    const child = spawn(this.config.agyPath, ['acp'], { env, stdio: ['pipe', 'pipe', 'pipe'], windowsHide: true });
    const stdout = Readable.toWeb(child.stdout) as unknown as Parameters<typeof ndJsonStream>[1];
    const connection = client({ name: 'FloatNeko Mobile Gateway' })
      .onNotification(methods.client.session.update, ({ params }) => this.handleUpdate(state, params))
      .onRequest(methods.client.session.requestPermission, ({ params, signal }) => this.requestPermission(state, params, signal))
      .connect(ndJsonStream(Writable.toWeb(child.stdin), stdout, { maxMessageBytes: 20 * 1024 * 1024 }));
    const closed = new Promise<void>((resolve) => {
      child.once('close', (code, signal) => {
        if (!this.disposed && !state.launchError) {
          const status = `code=${code}, signal=${signal}`;
          state.unexpectedExit = `agy acp subprocess exited unexpectedly (${status})`;
          if ((code !== null && code !== 0) || signal) {
            const stderr = sanitizeDisplayText(state.stderr.replace(/[\r\n]+/g, ' '));
            console.error(`[FloatNeko ACP] subprocess exited (${status}): ${stderr}`);
          }
        }
        resolve();
      });
    });
    const state: ProcessState = {
      connection, closed, capabilities: {}, stderr: '',
      sessions: new Map(), promptedSessions: new Map(),
    };
    this.process = state;
    child.stderr.setEncoding('utf8');
    child.stderr.on('data', (chunk: string) => { state.stderr = (state.stderr + chunk).slice(-4096); });
    child.on('error', (error) => {
      state.launchError = error;
      connection.close(error);
    });
    void closed.then(() => connection.close());
    void connection.closed.then(() => {
      if (this.process === state) this.ready = false;
      for (const turn of state.promptedSessions.values()) {
        if (turn.cancelTimer) clearTimeout(turn.cancelTimer);
      }
      child.stdin.end();
      if (child.exitCode === null && child.signalCode === null && child.pid) {
        const terminate = setTimeout(() => child.kill(), 1000).unref();
        const force = setTimeout(() => child.kill('SIGKILL'), 3000).unref();
        void closed.then(() => { clearTimeout(terminate); clearTimeout(force); });
      }
    });

    try {
      const init = await connection.agent.request(methods.agent.initialize, {
        protocolVersion: PROTOCOL_VERSION,
        clientInfo: { name: 'floatneko-gateway', version: '1.0.0' },
        clientCapabilities: {},
      }, { cancellationSignal: AbortSignal.timeout(requestTimeout), stopWaitingOnCancel: true });
      if (init.protocolVersion !== PROTOCOL_VERSION) throw new AgentBridgeError('agy CLI 的 ACP 协议版本与网关不兼容');
      state.capabilities = init.agentCapabilities ?? {};
      return state;
    } catch (error) {
      connection.close();
      if (isAuthError(error) || this.loginFailed(state)) throw new AgentBridgeError(loginMessage, { cause: error });
      if (error instanceof AgentBridgeError) throw error;
      throw new AgentBridgeError('无法连接 agy CLI，请检查电脑端 agy CLI 后重试', { cause: error });
    }
  }

  private loginFailed(state: ProcessState): boolean {
    return ['ENOENT', 'EACCES', 'EPERM'].includes(state.launchError?.code ?? '') ||
      /authentication required|not (?:logged|signed) in|(?:login|sign.in) required|please (?:log|sign) in|unauthenticated|请先登录/i.test(state.stderr);
  }

  private async getSession(state: ProcessState, turn: RunningPrompt): Promise<Session> {
    const { input } = turn;
    const cwd = path.resolve(input.cwd);
    const cached = state.sessions.get(input.chatId);
    if (cached && cached.id === input.acpSessionId && cached.cwd === cwd) return cached;
    if (cached && state.capabilities.sessionCapabilities?.close) {
      await state.connection.agent.request(agentMethods.close, { sessionId: cached.id }, this.requestOptions(turn));
    }
    const base: NewSessionRequest = { cwd, mcpServers: [] };
    const sessionId = input.acpSessionId;
    const recover = state.capabilities.sessionCapabilities?.resume ? agentMethods.resume
      : state.capabilities.loadSession ? agentMethods.load : undefined;
    if (recover && sessionId && cached?.id !== sessionId) {
      try {
        const loaded = await state.connection.agent.request(recover, { ...base, sessionId }, this.requestOptions(turn));
        return this.saveSession(state, input.chatId, sessionId, cwd, loaded?.configOptions ?? [], loaded?.modes);
      } catch (error) {
        if (!(error instanceof RequestError) || ![RequestError.resourceNotFound().code,
          RequestError.methodNotFound(recover).code].includes(error.code)) throw error;
      }
    }
    const created = await state.connection.agent.request(agentMethods.new, base, this.requestOptions(turn));
    return this.saveSession(state, input.chatId, created.sessionId, cwd, created.configOptions ?? [], created.modes);
  }

  private saveSession(
    state: ProcessState, chatId: string, id: string, cwd: string, options: SessionConfigOption[], modes?: SessionModeState | null,
  ): Session {
    const defaults = {
      model: findOption(options, 'model')?.currentValue,
      thought_level: findOption(options, 'thought_level')?.currentValue,
      mode: findOption(options, 'mode')?.currentValue ?? modes?.currentModeId,
    };
    const session: Session = { id, cwd, options, modes, defaults };
    state.sessions.set(chatId, session);
    this.discover(options, modes);
    return session;
  }

  private requestOptions(turn: RunningPrompt) {
    return {
      cancellationSignal: AbortSignal.any([turn.abort.signal, AbortSignal.timeout(requestTimeout)]),
      stopWaitingOnCancel: true,
    };
  }

  private async applyChoice(state: ProcessState, session: Session, turn: RunningPrompt, kind: Selection, choice?: string | null) {
    turn.abort.signal.throwIfAborted();
    const option = findOption(session.options, kind);
    const modes = kind === 'mode' && !option ? session.modes : undefined;
    const value = choice ?? session.defaults[kind];
    if (value == null || (option?.currentValue ?? modes?.currentModeId) === value) return;
    if (modes?.availableModes.some((mode) => mode.id === value)) {
      await state.connection.agent.request(agentMethods.setMode, {
        sessionId: session.id, modeId: value,
      }, this.requestOptions(turn));
      modes.currentModeId = value;
      return;
    }
    if (!option || !values(option).some((entry) => entry.value === value)) {
      if (!choice) return;
      throw new AgentBridgeError(unsupportedSelection[kind]);
    }
    const response = await state.connection.agent.request(agentMethods.setConfigOption, {
      sessionId: session.id, configId: option.id, value,
    }, this.requestOptions(turn));
    session.options = response.configOptions;
    this.discover(session.options);
  }

  private discover(options: SessionConfigOption[], modes?: SessionModeState | null): void {
    const model = findOption(options, 'model');
    const thinking = findOption(options, 'thought_level');
    const mode = findOption(options, 'mode');
    if (model) {
      this.models = values(model).map(({ value: id, name }) => ({ id, name }));
      if (!this.defaultModel && model.currentValue) this.defaultModel = model.currentValue;
    }
    if (thinking) {
      this.thinkingLevels = values(thinking).map(({ value }) => value);
      if (!this.defaultThinkingLevel && thinking.currentValue) this.defaultThinkingLevel = thinking.currentValue;
    }
    if (mode) {
      this.modes = values(mode).map(({ value: id, name, description }) => ({ id, name, description: description ?? undefined }));
      this.defaultMode ??= mode.currentValue;
    } else if (modes) {
      this.modes = modes.availableModes.map(({ id, name, description }) => ({ id, name, description: description ?? undefined }));
      this.defaultMode ??= modes.currentModeId;
    }
  }

  private async buildPrompt(
    input: PromptRequest,
    capabilities: AgentCapabilities,
    firstInProcess = false,
  ): Promise<ContentBlock[]> {
    const prompt: ContentBlock[] = [];
    const wantsFileDelivery = /(发给我|传给我|发过来|传过来|发到手机|发手机|给我发|传输文件|传文件|发文件|截图|生成.*图|画.*图|下载.*给|拉取.*给|pdf|zip|安装包|音频|视频|文件)/i.test(input.text);
    const fileCue = this.config.allowOutboundFiles
      ? '手机端双向传文件能力（已启用）：你可以把电脑本地文件、新生成的文件（如图片/PDF/脚本/压缩包）或从网上拉取的文件直接发到用户手机聊天气泡。只需确保文件已保存（或给出可访问的 https 链接），并在回复中单独一行写 `[文件: 绝对路径]` 或 `[文件: https://...]`，网关会自动以图片/GIF/文件卡片发到手机（单文件上限 50 MB）。'
      : '';

    if (!input.acpSessionId || firstInProcess) {
      const cues: string[] = [];
      if (input.systemPrompt?.trim()) {
        cues.push(input.systemPrompt.trim());
      }
      if (input.casualMobileStyle) {
        cues.push(
          input.casualStylePrompt?.trim() ||
          '手机聊天窗口模式：当前用户在手机端与你像即时通讯软件一样对话。日常闲聊时请使用自然简短的口语分句，减少冗长书面段落；若用户交代了电脑操作、查文件或技术任务，则按严谨标准准确完成。',
        );
      }
      if (fileCue) cues.push(fileCue);
      if (cues.length) prompt.push({ type: 'text', text: `[${cues.join('\n')}]` });
    } else if (fileCue && wantsFileDelivery) {
      prompt.push({ type: 'text', text: `[${fileCue}]` });
    }

    if (input.replyToText) prompt.push({ type: 'text', text: '引用消息：\n' + input.replyToText });
    if (input.text) prompt.push({ type: 'text', text: input.text });

    if (input.imagePath && input.imageMimeType) {
      const mime = input.imageMimeType.toLowerCase();
      const name = input.attachmentName || path.basename(input.imagePath);
      const sizeKb = input.attachmentSize ? `${Math.max(1, Math.round(input.attachmentSize / 1024))} KB` : '';
      const inlineImageMimes = new Set(['image/png', 'image/jpeg', 'image/webp']);
      const isTextLike = mime.startsWith('text/') ||
        ['application/json', 'application/xml', 'application/yaml', 'application/javascript'].includes(mime) ||
        /\.(txt|md|json|yaml|yml|xml|csv|tsv|log|ini|toml|html|css|js|mjs|cjs|ts|tsx|jsx|py|kt|java|c|cpp|h|rs|go|sh|ps1|sql|bat)$/i.test(name);

      if (inlineImageMimes.has(mime) && capabilities.promptCapabilities?.image) {
        const data = await readFile(input.imagePath);
        prompt.push({
          type: 'text',
          text: `[用户随消息发送了图片：${name}${sizeKb ? ` (${sizeKb})` : ''}，已保存在电脑本地路径：${input.imagePath}]`,
        });
        prompt.push({ type: 'image', data: data.toString('base64'), mimeType: mime });
      } else if (mime === 'image/gif') {
        prompt.push({
          type: 'text',
          text: `[用户随消息发送了 GIF 动图：${name}${sizeKb ? ` (${sizeKb})` : ''}，已保存在电脑本地路径：${input.imagePath}。如需查看动图内容，可直接用 read_file 读取或拆帧查看。]`,
        });
      } else if (isTextLike) {
        const rawBuf = await readFile(input.imagePath);
        const maxInline = 16 * 1024;
        const preview = rawBuf.subarray(0, maxInline).toString('utf8');
        const truncated = rawBuf.length > maxInline ? `\n...（文件较大，仅内联前 16 KB，完整内容请用 read_file 读取 ${input.imagePath}）` : '';
        prompt.push({
          type: 'text',
          text: `[用户随消息上传了文本/代码文件：${name}${sizeKb ? ` (${sizeKb})` : ''}，类型：${mime}，电脑本地路径：${input.imagePath}]\n\`\`\`\n${preview}${truncated}\n\`\`\``,
        });
      } else {
        prompt.push({
          type: 'text',
          text: `[用户随消息上传了文件：${name}${sizeKb ? ` (${sizeKb})` : ''}，类型：${mime}，已保存在电脑本地路径：${input.imagePath}。可使用 read_file（支持 PDF/音视频/图片等）或本地命令读取并处理该文件。]`,
        });
      }
    }
    return prompt;
  }

  private handleUpdate(state: ProcessState, { sessionId, update }: SessionNotification): void {
    const turn = state.promptedSessions.get(sessionId);
    const session = turn && state.sessions.get(turn.input.chatId);
    if (update.sessionUpdate === 'config_option_update') {
      if (session) session.options = update.configOptions;
      this.discover(update.configOptions);
      return;
    }
    if (update.sessionUpdate === 'current_mode_update' && session?.modes) {
      session.modes.currentModeId = update.currentModeId;
    }
    if (!turn || turn.abort.signal.aborted) return;
    const { callbacks } = turn.input;
    switch (update.sessionUpdate) {
      case 'agent_thought_chunk':
      case 'tool_call':
      case 'tool_call_update':
      case 'plan':
      case 'plan_update':
      case 'plan_removed':
        callbacks.onStatus('thinking');
        break;
      case 'agent_message_chunk':
        if (update.content.type === 'text' && update.content.text.length > 0) {
          callbacks.onStatus('streaming');
          callbacks.onDelta(update.content.text);
        }
        break;
    }
  }

  private requestPermission(state: ProcessState, params: RequestPermissionRequest, signal: AbortSignal): Promise<RequestPermissionResponse> {
    const turn = state.promptedSessions.get(params.sessionId);
    if (!turn || !params.options.length) return Promise.resolve(cancelled);
    const stop = AbortSignal.any([signal, state.connection.signal, turn.abort.signal]);
    if (stop.aborted) return Promise.resolve(cancelled);
    const { kind, title, rawInput, locations: toolLocations } = params.toolCall;
    const { name } = params.toolCall as { name?: string };
    const toolName = typeof name === 'string' ? sanitizeDisplayText(name) || undefined : undefined;
    const allowOnce = params.options.find((option) => option.kind === 'allow_once');
    if (allowOnce && (this.config.autoApproveAll || (this.config.autoApproveSafe && kind && SAFE_AUTO_APPROVE_TOOLS.has(kind)))) {
      return Promise.resolve(selected(allowOnce.optionId));
    }
    const locations: string[] = [];
    for (const { path } of toolLocations ?? []) {
      const location = sanitizeDisplayText(path);
      if (location && !locations.includes(location)) locations.push(location);
      if (locations.length === 4) break;
    }
    const detail = summarizePermissionInput(rawInput);
    const requestId = randomUUID();
    const options = params.options.map(({ optionId, name, kind }) => ({ optionId, name, kind }));
    const reject = options.find((option) => option.kind === 'reject_once' || option.kind === 'reject_always');
    return new Promise((resolve) => {
      const finish = (response: RequestPermissionResponse) => {
        clearTimeout(timeout);
        stop.removeEventListener('abort', abort);
        this.permissions.delete(requestId);
        resolve(response);
        turn.input.callbacks.onPermissionResolved?.(requestId);
      };
      const abort = () => finish(cancelled);
      const timeout = setTimeout(() => finish(reject ? selected(reject.optionId) : cancelled), permissionTimeout).unref();
      stop.addEventListener('abort', abort, { once: true });
      this.permissions.set(requestId, { optionIds: new Set(options.map((option) => option.optionId)), finish });
      try {
        turn.input.callbacks.onPermissionRequest({
          requestId, chatId: turn.input.chatId, title: title || 'agy 请求授权', kind: kind ?? undefined, options,
          toolName, detail, locations: locations.length ? locations : undefined, timeoutMs: permissionTimeout,
        });
      } catch {
        finish(cancelled);
      }
    });
  }
}
