import { createHash, randomUUID } from 'node:crypto';
import type { Server } from 'node:http';
import { setTimeout as sleep } from 'node:timers/promises';
import { WebSocket, WebSocketServer, type RawData } from 'ws';
import { AgentBridgeError, type IAgentBridge, type PermissionRequest, type PromptStatus } from './acpBridge.js';
import {
  extractFileTags, findLiveSplitPoint, looksStructuredOrLong, splitStickerTailForStream, stripTrailingPeriod,
} from './chatFormatter.js';
import { bodyObject, checkToken, GatewayError, optionalString, publicMessage } from './gatewaySupport.js';
import type { EffectivePersona } from './personaExtension.js';
import type { ChatMessage, ChatStore, DesktopEventRecord, TodoNoteRecord } from './store.js';
import type { UploadStore } from './uploads.js';

export interface GatewaySocketOptions {
  defaultSegmented?: boolean;
  delayScale?: number;
  allowOutboundFiles?: boolean;
  getPersona?: () => EffectivePersona;
  isAllowedOrigin?: (origin: string) => boolean;
  isAllowedClientAddress?: (address: string | undefined) => boolean;
  authRateLimit?: {
    isLimited(address: string | undefined): boolean;
    recordFailure(address: string | undefined): void;
    reset(address: string | undefined): void;
  };
}

type VisibleMessage = Omit<ChatMessage, 'imagePath'>;
type TurnStatus = 'idle' | PromptStatus;
type ServerEvent =
  | { type: 'pong' }
  | { type: 'status'; chatId: string; state: TurnStatus }
  | { type: 'message_ack'; chatId: string; clientMsgId?: string; message: VisibleMessage }
  | { type: 'assistant_start'; chatId: string; messageId: string }
  | { type: 'assistant_delta'; chatId: string; messageId: string; delta: string }
  | { type: 'assistant_done'; chatId: string; message: VisibleMessage }
  | { type: 'persona_updated'; botName: string; avatarVersion: string; provider: string | null; hasStickers: boolean }
  | { type: 'desktop_event'; event: DesktopEventRecord }
  | { type: 'desktop_events_read' }
  | { type: 'desktop_events_deleted'; id: string }
  | { type: 'desktop_events_cleared' }
  | { type: 'todos_updated'; todos: TodoNoteRecord[] }
  | ({ type: 'permission_request' } & PermissionRequest)
  | { type: 'permission_resolved'; requestId: string; chatId: string }
  | { type: 'error'; chatId?: string; message: string };

interface Turn {
  state: TurnStatus;
  cancelled: boolean;
  done: Promise<void>;
  resolveDone: () => void;
}

export function attachGatewaySocket(
  server: Server,
  token: string | (() => string),
  store: ChatStore,
  uploads: UploadStore,
  bridge: IAgentBridge,
  options: GatewaySocketOptions = {},
) {
  const defaultSegmented = options.defaultSegmented ?? true;
  const delayScale = options.delayScale ?? 1;
  const allowOutboundFiles = options.allowOutboundFiles ?? true;
  const sockets = new WebSocketServer({ noServer: true, maxPayload: 1024 * 1024, perMessageDeflate: false });
  const active = new Map<string, Turn>();
  const pending = new Map<string, PermissionRequest>();
  const work = new Set<Promise<void>>();
  const alive = new WeakSet<WebSocket>();
  let stopping = false;

  function deliver(socket: WebSocket, event: ServerEvent): void {
    if (socket.readyState !== WebSocket.OPEN) return;
    if (socket.bufferedAmount > 2 * 1024 * 1024) {
      socket.terminate();
      return;
    }
    socket.send(JSON.stringify(event), (error) => { if (error) socket.terminate(); });
  }

  function broadcast(event: ServerEvent): void {
    for (const socket of sockets.clients) deliver(socket, event);
  }

  function setStatus(chatId: string, turn: Turn, state: TurnStatus): void {
    if (turn.state === state) return;
    turn.state = state;
    broadcast({ type: 'status', chatId, state });
  }

  function clearPermissions(chatId: string): void {
    for (const [id, request] of pending) {
      if (request.chatId === chatId) pending.delete(id);
    }
  }

  async function interruptActiveTurn(chatId: string): Promise<void> {
    const prev = active.get(chatId);
    if (!prev) return;
    prev.cancelled = true;
    clearPermissions(chatId);
    await bridge.cancel(chatId).catch(() => {});
    await Promise.race([prev.done, sleep(2500)]);
  }

  async function runTurn(sender: WebSocket, chatId: string, event: Record<string, unknown>): Promise<void> {
    const chat = store.getChat(chatId);
    if (!chat) throw new GatewayError(404, '对话不存在');
    const attachmentId = optionalString(event.fileId, 'fileId', 100) ?? optionalString(event.imageId, 'imageId', 100);
    const replyToId = optionalString(event.replyToId, 'replyToId', 256);
    const clientMsgId = optionalString(event.clientMsgId, 'clientMsgId', 256);
    const text = event.text;
    if (typeof text !== 'string' || (!text.trim() && !attachmentId)) {
      throw new GatewayError(400, '请输入消息或选择文件');
    }

    const attachment = attachmentId ? uploads.findById(attachmentId) : null;
    if (attachmentId && !attachment) throw new GatewayError(404, '上传的文件不存在');
    const reply = replyToId ? store.getMessage(replyToId) : undefined;
    if (replyToId && reply?.chatId !== chatId) throw new GatewayError(404, '引用消息不存在');
    const userId = clientMsgId && 'client-' + createHash('sha256').update(JSON.stringify([chatId, clientMsgId])).digest('hex');
    const previous = userId ? store.getMessage(userId) : undefined;
    if (previous) {
      if (previous.text !== text || previous.imageUrl !== (attachment?.url ?? null) ||
          previous.replyToId !== (replyToId ?? null)) {
        throw new GatewayError(409, '消息标识已被其他内容使用');
      }
      deliver(sender, { type: 'message_ack', chatId, clientMsgId, message: publicMessage(previous) });
      return;
    }

    // Barge-in / interrupt support: if user sends a new message while AI is still busy, cancel old turn cleanly
    if (active.has(chatId)) {
      await interruptActiveTurn(chatId);
      if (active.has(chatId)) throw new GatewayError(409, '上一条回复正在停止，请稍候再试');
    }

    const user = store.addMessage({
      id: userId,
      chatId,
      role: 'user',
      text,
      imageUrl: attachment?.url,
      imagePath: attachment?.absolutePath,
      attachmentName: attachment?.originalName,
      attachmentMime: attachment?.mimeType,
      attachmentSize: attachment?.sizeBytes,
      replyToId,
    });

    let resolveDone!: () => void;
    const done = new Promise<void>((resolve) => { resolveDone = resolve; });
    const turn: Turn = { state: 'idle', cancelled: false, done, resolveDone };
    active.set(chatId, turn);

    const useSegmented = typeof event.segmented === 'boolean' ? event.segmented : defaultSegmented;
    let currentBubbleId = randomUUID();
    let currentBubbleStarted = false;
    let currentBubbleRaw = '';
    let currentBubbleStreamedLen = 0;
    let totalRaw = '';
    let finalizedBubbles = 0;
    let lockedSingle = !useSegmented;
    let extractedSticker: string | null = null;
    let lastAssistantTextMessageId: string | null = null;
    const queuedFilePaths: string[] = [];
    const seenFilePaths = new Set<string>();

    function collectFilePaths(paths: string[]): void {
      for (const filePath of paths) {
        if (queuedFilePaths.length >= 5) break;
        if (!seenFilePaths.has(filePath)) {
          seenFilePaths.add(filePath);
          queuedFilePaths.push(filePath);
        }
      }
    }

    function ensureBubbleStarted(): void {
      if (!currentBubbleStarted) {
        currentBubbleStarted = true;
        broadcast({ type: 'assistant_start', chatId, messageId: currentBubbleId });
      }
    }

    function streamCurrentVisible(): void {
      const parsed = splitStickerTailForStream(currentBubbleRaw);
      collectFilePaths(parsed.filePaths);
      if (useSegmented && parsed.sticker) extractedSticker = parsed.sticker;
      const visible = useSegmented ? parsed.visible : (parsed.sticker ? `${parsed.visible}${parsed.sticker}` : parsed.visible);
      const toDisplay = useSegmented && !lockedSingle ? visible.replace(/。+$/u, '') : visible;
      if (toDisplay.length > currentBubbleStreamedLen) {
        const diff = toDisplay.slice(currentBubbleStreamedLen);
        if (diff.length > 0) {
          ensureBubbleStarted();
          broadcast({ type: 'assistant_delta', chatId, messageId: currentBubbleId, delta: diff });
          currentBubbleStreamedLen = toDisplay.length;
        }
      }
    }

    function finalizeBubble(finalText: string): void {
      const { cleanText, filePaths } = extractFileTags(finalText);
      collectFilePaths(filePaths);
      const cleaned = useSegmented && !lockedSingle ? stripTrailingPeriod(cleanText) : cleanText;
      if (!cleaned.trim()) return;
      const message = store.addMessage({ id: currentBubbleId, chatId, role: 'assistant', text: cleaned });
      lastAssistantTextMessageId = message.id;
      broadcast({ type: 'assistant_done', chatId, message: publicMessage(message) });
      finalizedBubbles++;
      currentBubbleId = randomUUID();
      currentBubbleStarted = false;
      currentBubbleRaw = '';
      currentBubbleStreamedLen = 0;
    }

    function handleStreamDelta(delta: string): void {
      if (turn.cancelled || !delta) return;
      totalRaw += delta;
      currentBubbleRaw += delta;

      if (!useSegmented) {
        streamCurrentVisible();
        return;
      }

      if (!lockedSingle && looksStructuredOrLong(totalRaw)) {
        lockedSingle = true;
      }

      if (!lockedSingle && finalizedBubbles < 3) {
        let split = findLiveSplitPoint(currentBubbleRaw);
        while (split && finalizedBubbles < 3) {
          const { visible: headVis, sticker: headSticker, filePaths } = splitStickerTailForStream(split.head);
          collectFilePaths(filePaths);
          if (headSticker) extractedSticker = headSticker;
          if (headVis.trim()) {
            finalizeBubble(headVis);
          }
          currentBubbleRaw = split.tail;
          currentBubbleStreamedLen = 0;
          split = findLiveSplitPoint(currentBubbleRaw);
        }
      }

      streamCurrentVisible();
    }

    async function flushOutboundFiles(): Promise<void> {
      if (!allowOutboundFiles || !queuedFilePaths.length || turn.cancelled || stopping) return;
      for (const filePath of queuedFilePaths) {
        if (turn.cancelled || stopping) break;
        try {
          const imported = await uploads.importOutboundSource(filePath);
          const attachment = {
            imageUrl: imported.url,
            imagePath: imported.absolutePath,
            attachmentName: imported.filename,
            attachmentMime: imported.mimeType,
            attachmentSize: imported.sizeBytes,
          };
          if (!imported.isImage && lastAssistantTextMessageId !== null) {
            const updated = store.attachToMessage(lastAssistantTextMessageId, attachment);
            if (updated) {
              lastAssistantTextMessageId = null;
              broadcast({ type: 'assistant_done', chatId, message: publicMessage(updated) });
              continue;
            }
          }
          const fileMsg = store.addMessage({
            id: randomUUID(),
            chatId,
            role: 'assistant',
            text: '',
            ...attachment,
          });
          broadcast({ type: 'assistant_done', chatId, message: publicMessage(fileMsg) });
        } catch (error) {
          const reason = error instanceof GatewayError ? error.message : '发送电脑文件失败';
          const errMsg = store.addMessage({
            id: randomUUID(),
            chatId,
            role: 'assistant',
            text: `（附件发送失败：${reason}）`,
          });
          broadcast({ type: 'assistant_done', chatId, message: publicMessage(errMsg) });
        }
      }
    }

    async function flushRemaining(): Promise<void> {
      if (!useSegmented) {
        const { cleanText, filePaths } = extractFileTags(currentBubbleRaw);
        collectFilePaths(filePaths);
        if (cleanText.length > 0 || (!turn.cancelled && queuedFilePaths.length === 0)) {
          if (!currentBubbleStarted) broadcast({ type: 'assistant_start', chatId, messageId: currentBubbleId });
          const message = store.addMessage({ id: currentBubbleId, chatId, role: 'assistant', text: cleanText });
          if (cleanText.trim()) lastAssistantTextMessageId = message.id;
          broadcast({ type: 'assistant_done', chatId, message: publicMessage(message) });
        }
        await flushOutboundFiles();
        return;
      }

      const { visible, sticker, filePaths } = splitStickerTailForStream(currentBubbleRaw);
      collectFilePaths(filePaths);
      if (sticker) extractedSticker = sticker;
      if (visible.trim()) {
        finalizeBubble(visible);
      } else if (!turn.cancelled && finalizedBubbles === 0 && !extractedSticker && !queuedFilePaths.length && totalRaw.trim()) {
        finalizeBubble(totalRaw);
      }

      await flushOutboundFiles();

      if (extractedSticker && !turn.cancelled && !stopping) {
        const waitMs = Math.round(240 * delayScale);
        if (waitMs > 0) await sleep(waitMs);
        if (!turn.cancelled && !stopping) {
          const stickerMsg = store.addMessage({ id: randomUUID(), chatId, role: 'assistant', text: extractedSticker });
          broadcast({ type: 'assistant_done', chatId, message: publicMessage(stickerMsg) });
        }
      }
    }

    try {
      const ack: ServerEvent = { type: 'message_ack', chatId, message: publicMessage(user) };
      for (const socket of sockets.clients) {
        deliver(socket, socket === sender ? { ...ack, clientMsgId } : ack);
      }
      setStatus(chatId, turn, 'thinking');
      try {
        const persona = options.getPersona?.();
        const mergedSystemPrompt = [persona?.systemPrompt?.trim(), chat.systemPrompt?.trim()].filter(Boolean).join('\n\n') || undefined;
        await bridge.sendPrompt({
          chatId,
          acpSessionId: chat.acpSessionId,
          cwd: chat.cwd,
          model: chat.model,
          thinkingLevel: chat.thinkingLevel,
          mode: chat.mode,
          text,
          imagePath: attachment?.absolutePath,
          imageMimeType: attachment?.mimeType,
          attachmentName: attachment?.originalName,
          attachmentSize: attachment?.sizeBytes,
          attachmentIsImage: attachment?.isImage,
          replyToText: reply?.text,
          casualMobileStyle: useSegmented,
          systemPrompt: mergedSystemPrompt,
          casualStylePrompt: persona?.casualStylePrompt,
          callbacks: {
            onSessionId: (sessionId) => store.setAcpSessionId(chatId, sessionId),
            onStatus: (state) => { if (!turn.cancelled) setStatus(chatId, turn, state); },
            onDelta: handleStreamDelta,
            onPermissionRequest: (request) => {
              if (turn.cancelled) return;
              pending.set(request.requestId, request);
              broadcast({ type: 'permission_request', ...request });
            },
            onPermissionResolved: (requestId) => {
              pending.delete(requestId);
              broadcast({ type: 'permission_resolved', requestId, chatId });
            },
          },
        });
      } catch (error) {
        if (currentBubbleRaw.trim() || extractedSticker) await flushRemaining();
        if (!turn.cancelled) broadcast({ type: 'error', chatId, message: errorMessage(error) });
        return;
      }
      if (!turn.cancelled || currentBubbleRaw.trim()) {
        await flushRemaining();
      }
    } finally {
      clearPermissions(chatId);
      if (active.get(chatId) === turn) {
        active.delete(chatId);
        setStatus(chatId, turn, 'idle');
      }
      turn.resolveDone();
    }
  }

  function errorMessage(error: unknown): string {
    if (error instanceof GatewayError || error instanceof AgentBridgeError) return error.message;
    console.error('Gateway WebSocket operation failed', error);
    return '电脑端网关处理请求失败';
  }

  async function handle(socket: WebSocket, data: RawData, binary: boolean): Promise<void> {
    let chatId: string | undefined;
    try {
      if (binary) throw new GatewayError(400, '仅支持 JSON 文本消息');
      const buffer = Array.isArray(data) ? Buffer.concat(data) : Buffer.isBuffer(data) ? data : Buffer.from(data);
      let value: unknown;
      try {
        value = JSON.parse(buffer.toString('utf8'));
      } catch {
        throw new GatewayError(400, '无效的 JSON 消息');
      }
      const event = bodyObject(value);
      switch (event.type) {
        case 'ping':
          deliver(socket, { type: 'pong' });
          break;
        case 'send':
        case 'cancel': {
          chatId = optionalString(event.chatId, 'chatId', 256);
          if (!chatId) throw new GatewayError(400, '缺少对话标识');
          if (event.type === 'send') {
            await runTurn(socket, chatId, event);
          } else {
            await interruptActiveTurn(chatId);
          }
          break;
        }
        case 'permission_response': {
          const requestId = optionalString(event.requestId, 'requestId', 256);
          const optionId = optionalString(event.optionId, 'optionId', 256);
          if (!requestId || !optionId || !pending.has(requestId) || !bridge.respondPermission(requestId, optionId)) {
            throw new GatewayError(400, '授权请求已失效或选项无效');
          }
          pending.delete(requestId);
          break;
        }
        default:
          throw new GatewayError(400, '未知的消息类型');
      }
    } catch (error) {
      deliver(socket, { type: 'error', chatId, message: errorMessage(error) });
    }
  }

  server.on('upgrade', (request, socket, head) => {
    socket.on('error', () => socket.destroy());
    const reject = (status: string) => {
      socket.end(`HTTP/1.1 ${status}\r\nConnection: close\r\nContent-Length: 0\r\n\r\n`);
    };
    const [pathname, query] = (request.url ?? '').split(/\?(.*)/s, 2);
    if (stopping || pathname !== '/ws') {
      reject('404 Not Found');
      return;
    }
    const address = request.socket.remoteAddress;
    const origin = request.headers.origin;
    if (options.isAllowedClientAddress?.(address) === false ||
        (origin && options.isAllowedOrigin?.(origin) === false)) {
      reject('403 Forbidden');
      return;
    }
    if (options.authRateLimit?.isLimited(address)) {
      reject('429 Too Many Requests');
      return;
    }
    const tokens = new URLSearchParams(query).getAll('token');
    const expected = typeof token === 'function' ? token() : token;
    if (tokens.length !== 1 || !checkToken(tokens[0], expected)) {
      options.authRateLimit?.recordFailure(address);
      reject('401 Unauthorized');
      return;
    }
    options.authRateLimit?.reset(address);
    sockets.handleUpgrade(request, socket, head, (ws) => sockets.emit('connection', ws));
  });

  sockets.on('connection', (socket) => {
    socket.on('error', () => socket.terminate());
    alive.add(socket);
    socket.on('pong', () => alive.add(socket));
    for (const [chatId, turn] of active) deliver(socket, { type: 'status', chatId, state: turn.state });
    for (const request of pending.values()) deliver(socket, { type: 'permission_request', ...request });
    socket.on('message', (message, binary) => {
      if (stopping || socket.readyState !== WebSocket.OPEN) return;
      const task = handle(socket, message, binary);
      work.add(task);
      void task.then(() => work.delete(task));
    });
  });

  const heartbeat = setInterval(() => {
    for (const socket of sockets.clients) {
      if (!alive.delete(socket)) socket.terminate();
      else if (socket.readyState === WebSocket.OPEN) socket.ping();
    }
  }, 30_000).unref();

  async function pushAssistantFile(
    chatId: string,
    input: { source: string; filename?: string; text?: string },
  ): Promise<VisibleMessage[]> {
    const chat = store.getChat(chatId);
    if (!chat) throw new GatewayError(404, '对话不存在');
    const imported = await uploads.importOutboundSource(input.source, input.filename);
    const created: VisibleMessage[] = [];
    const caption = input.text?.trim();
    if (caption && imported.isImage) {
      const textMsg = store.addMessage({ id: randomUUID(), chatId, role: 'assistant', text: caption });
      const pubText = publicMessage(textMsg);
      broadcast({ type: 'assistant_done', chatId, message: pubText });
      created.push(pubText);
    }
    const fileMsg = store.addMessage({
      id: randomUUID(),
      chatId,
      role: 'assistant',
      text: imported.isImage ? '' : caption ?? '',
      imageUrl: imported.url,
      imagePath: imported.absolutePath,
      attachmentName: imported.filename,
      attachmentMime: imported.mimeType,
      attachmentSize: imported.sizeBytes,
    });
    const pubFile = publicMessage(fileMsg);
    broadcast({ type: 'assistant_done', chatId, message: pubFile });
    created.push(pubFile);
    return created;
  }

  function notifyPersonaUpdated(payload: {
    botName: string;
    avatarVersion: string;
    provider: string | null;
    hasStickers: boolean;
  }): void {
    broadcast({ type: 'persona_updated', ...payload });
  }

  return {
    isActive: (chatId: string) => active.has(chatId),
    clientCount: () => sockets.clients.size,
    pushAssistantFile,
    notifyPersonaUpdated,
    broadcastDesktopEvent(event: DesktopEventRecord): void {
      broadcast({ type: 'desktop_event', event });
    },
    broadcastDesktopEventsRead(): void {
      broadcast({ type: 'desktop_events_read' });
    },
    broadcastDesktopEventDeleted(id: string): void {
      broadcast({ type: 'desktop_events_deleted', id });
    },
    broadcastDesktopEventsCleared(): void {
      broadcast({ type: 'desktop_events_cleared' });
    },
    broadcastTodosUpdated(todos: TodoNoteRecord[]): void {
      broadcast({ type: 'todos_updated', todos });
    },
    disconnectAllClients(reason?: string): void {
      for (const socket of sockets.clients) {
        if (socket.readyState === WebSocket.OPEN) socket.close(4001, reason);
      }
    },
    stop(): void {
      stopping = true;
      clearInterval(heartbeat);
      for (const socket of sockets.clients) socket.terminate();
      sockets.close();
    },
    async drain(): Promise<void> {
      await Promise.allSettled(work);
    },
  };
}
