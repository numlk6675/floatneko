import { existsSync, statSync } from 'node:fs';
import { createServer } from 'node:http';
import path from 'node:path';
import cors from 'cors';
import express, { type ErrorRequestHandler, type RequestHandler } from 'express';
import type { IAgentBridge } from './acpBridge.js';
import {
  detectLanIp, detectTailscaleIp, GATEWAY_DIR, isAllowedClientAddress, normalizeClientAddress, rotatePairingToken,
  saveConfigPatch, type GatewayConfig, type SavedGatewaySettings,
} from './config.js';
import {
  isAutoStartEnabled, isLocalRequest, renderDesktopHtml, renderQrSvg, resolveApkInfo, setAutoStartEnabled,
} from './desktopPage.js';
import { attachGatewaySocket } from './gatewaySocket.js';
import { bodyObject, checkToken, GatewayError, optionalString, publicMessage } from './gatewaySupport.js';
import { PersonaRegistry } from './personaExtension.js';
import type { StickerCatalog } from './stickers.js';
import type { ChatStore } from './store.js';
import { maxUploadBytes, type UploadStore, uploadJsonLimit } from './uploads.js';

export interface AppDependencies {
  config: GatewayConfig;
  store: ChatStore;
  stickers: StickerCatalog;
  uploads: UploadStore;
  bridge: IAgentBridge;
  personas?: PersonaRegistry;
  webDist?: string;
  authRateLimitMax?: number;
}

function chatPatch(input: unknown) {
  const body = bodyObject(input ?? {});
  const title = optionalString(body.title, 'title', 200);
  const cwd = optionalString(body.cwd, 'cwd', 2048);
  let systemPrompt: string | null | undefined;
  if (body.systemPrompt === null || body.systemPrompt === '') {
    systemPrompt = null;
  } else if (body.systemPrompt !== undefined) {
    systemPrompt = optionalString(body.systemPrompt, 'systemPrompt', 8000) ?? null;
  }
  return {
    title, cwd: cwd === undefined ? undefined : path.resolve(cwd),
    model: body.model === null ? null : optionalString(body.model, 'model', 300),
    thinkingLevel: body.thinkingLevel === null ? null : optionalString(body.thinkingLevel, 'thinkingLevel', 100),
    mode: body.mode === null ? null : optionalString(body.mode, 'mode', 100),
    systemPrompt,
  };
}

function optionalText(value: unknown, field: string): string | undefined {
  if (value === undefined) return undefined;
  if (typeof value !== 'string' || value.includes('\0')) {
    throw new GatewayError(400, '无效的字段 ' + field);
  }
  return value.trim();
}

function isTokenAuthorized(request: express.Request, expected: string, allowQueryToken = true): boolean {
  const header = request.get('Authorization');
  const bearer = header?.match(/^Bearer ([^\s]+)$/i)?.[1];
  const query = request.query.token;
  return checkToken(bearer, expected) || (allowQueryToken && typeof query === 'string' && checkToken(query, expected));
}

const handleError: ErrorRequestHandler = (error, _request, response, next) => {
  if (response.headersSent) {
    next(error);
    return;
  }
  if (error instanceof GatewayError) {
    response.status(error.status).json({ error: error.message });
    return;
  }
  switch (error.status) {
    case 400:
      response.status(400).json({ error: '请求内容无效' });
      return;
    case 403:
    case 404:
      response.status(404).json({ error: '资源不存在' });
      return;
    case 413:
      response.status(413).json({ error: '请求内容过大' });
      return;
    case 415:
      response.status(415).json({ error: '不支持此请求格式' });
      return;
    default:
      console.error('Gateway HTTP operation failed', error);
      response.status(500).json({ error: '电脑端网关处理请求失败' });
  }
};

export function createApp({
  config, store, stickers, uploads, bridge, personas: injectedPersonas, webDist, authRateLimitMax = 25,
}: AppDependencies) {
  const app = express();
  const server = createServer(app);
  const authWindowMs = 60_000;
  const authFailures = new Map<string, { count: number; expiresAt: number }>();
  const authSweep = setInterval(() => {
    const now = Date.now();
    for (const [address, entry] of authFailures) {
      if (entry.expiresAt <= now) authFailures.delete(address);
    }
  }, authWindowMs).unref();
  const authRateLimit = {
    isLimited(address: string | undefined): boolean {
      const entry = authFailures.get(normalizeClientAddress(address));
      return Boolean(entry && entry.expiresAt > Date.now() && entry.count >= authRateLimitMax);
    },
    recordFailure(address: string | undefined): void {
      const key = normalizeClientAddress(address);
      const now = Date.now();
      const entry = authFailures.get(key);
      if (entry && entry.expiresAt > now) entry.count++;
      else authFailures.set(key, { count: 1, expiresAt: now + authWindowMs });
    },
    reset(address: string | undefined): void {
      authFailures.delete(normalizeClientAddress(address));
    },
  };
  function requireToken(allowLocal = false, allowQueryToken = true): RequestHandler {
    return (request, response, next) => {
      response.setHeader('Cache-Control', 'no-store');
      if (allowLocal && isLocalRequest(request)) return next();
      const address = request.socket.remoteAddress;
      if (authRateLimit.isLimited(address)) {
        throw new GatewayError(429, '配对令牌尝试过于频繁，请稍后再试');
      }
      if (!isTokenAuthorized(request, config.token, allowQueryToken)) {
        authRateLimit.recordFailure(address);
        response.setHeader('WWW-Authenticate', 'Bearer');
        throw new GatewayError(401, allowLocal ? '仅允许本机插件或携带有效配对令牌访问' : '配对令牌无效');
      }
      authRateLimit.reset(address);
      next();
    };
  }

  const personas = injectedPersonas ?? new PersonaRegistry(config);
  const getPersona = () => {
    const eff = personas.getEffective();
    stickers.reload(eff.stickersDir);
    return eff;
  };
  const allowClientAddress = (address: string | undefined) => isAllowedClientAddress(address, config.allowLanAccess);
  const socket = attachGatewaySocket(server, () => config.token, store, uploads, bridge, {
    defaultSegmented: config.segmentedChat,
    allowOutboundFiles: config.allowOutboundFiles,
    getPersona,
    isAllowedOrigin,
    isAllowedClientAddress: allowClientAddress,
    authRateLimit,
  });
  const json = express.json({ limit: '64kb' });
  const extensionJson = express.json({ limit: '8mb' });

  function notifyPersonaChange() {
    const eff = getPersona();
    bridge.resetAnnouncements?.();
    socket.notifyPersonaUpdated({
      botName: eff.botName,
      avatarVersion: eff.avatarVersion,
      provider: eff.provider,
      hasStickers: stickers.list().length > 0,
    });
    return eff;
  }
  const stopPersonaWatch = personas.watch(() => notifyPersonaChange());

  app.disable('x-powered-by');
  app.use((request, response, next) => {
    response.setHeader('X-Content-Type-Options', 'nosniff');
    response.setHeader('Referrer-Policy', 'no-referrer');
    if (!allowClientAddress(request.socket.remoteAddress)) {
      response.status(403).json({ error: '安全拦截：仅允许本机或 Tailscale 网络访问（可在桌面面板开启局域网访问）' });
      return;
    }
    next();
  });
  function isAllowedOrigin(origin: string | undefined): boolean {
    if (!origin) return false;
    try {
      const parsed = new URL(origin);
      if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') return false;
      const host = parsed.hostname.replace(/^\[|\]$/g, '');
      return host === 'localhost' || allowClientAddress(host);
    } catch {
      return false;
    }
  }
  app.use(cors({
    origin: (origin, callback) => callback(null, isAllowedOrigin(origin)),
    methods: ['GET', 'HEAD', 'POST', 'PATCH', 'DELETE'],
    allowedHeaders: ['Content-Type', 'Authorization', 'X-File-Name'],
  }));

  app.get('/api/health', (_request, response) => {
    response.json({ ok: true, service: 'floatneko', port: config.port });
  });

  // Open Persona / Appearance Extension API (accessible to local Antigravity plugins or authenticated clients)
  app.get('/api/extensions/persona', requireToken(true), (_request, response) => {
    const eff = getPersona();
    response.json({
      ok: true,
      personaFile: personas.getPersonaFilePath(),
      active: {
        provider: eff.provider,
        botName: eff.botName,
        avatarVersion: eff.avatarVersion,
        hasCustomAvatar: eff.avatarPath !== config.avatarPath,
        hasSystemPrompt: Boolean(eff.systemPrompt),
        hasCasualStylePrompt: Boolean(eff.casualStylePrompt),
        stickerCount: stickers.list().length,
        cwd: eff.cwd,
      },
      raw: personas.getRaw(),
    });
  });
  app.post('/api/extensions/persona', requireToken(true), extensionJson, (request, response) => {
    personas.update(request.body);
    const eff = notifyPersonaChange();
    response.json({
      ok: true,
      active: {
        provider: eff.provider,
        botName: eff.botName,
        avatarVersion: eff.avatarVersion,
        stickerCount: stickers.list().length,
        cwd: eff.cwd,
      },
    });
  });
  app.delete('/api/extensions/persona', requireToken(true), (_request, response) => {
    personas.clear();
    const eff = notifyPersonaChange();
    response.json({
      ok: true,
      active: {
        provider: eff.provider,
        botName: eff.botName,
        avatarVersion: eff.avatarVersion,
        stickerCount: stickers.list().length,
        cwd: eff.cwd,
      },
    });
  });

  app.get('/desktop', (request, response) => {
    if (!isLocalRequest(request)) throw new GatewayError(403, '仅允许电脑本机访问桌面连接页面');
    response.setHeader('Cache-Control', 'no-store');
    const eff = getPersona();
    response.type('text/html; charset=utf-8').send(renderDesktopHtml(eff.botName));
  });
  app.get('/api/desktop/status', async (request, response) => {
    if (!isLocalRequest(request)) throw new GatewayError(403, '仅允许电脑本机访问');
    response.setHeader('Cache-Control', 'no-store');
    const eff = getPersona();
    const tailscaleIp = detectTailscaleIp() ?? config.tailscaleIp;
    const lanIp = detectLanIp();
    const baseHost = tailscaleIp ? `http://${tailscaleIp}:${config.port}` : `http://127.0.0.1:${config.port}`;
    const lanBase = lanIp ? `http://${lanIp}:${config.port}` : null;
    const encodedToken = encodeURIComponent(config.token);
    const pairUrl = `${baseHost}/?token=${encodedToken}`;
    const apkUrl = `${baseHost}/api/apk?token=${encodedToken}`;
    const lanPairUrl = lanBase ? `${lanBase}/?token=${encodedToken}` : null;
    const lanApkUrl = lanBase ? `${lanBase}/api/apk?token=${encodedToken}` : null;
    const [pairQrSvg, apkQrSvg, lanPairQrSvg, lanApkQrSvg] = await Promise.all([
      renderQrSvg(pairUrl), renderQrSvg(apkUrl),
      lanPairUrl ? renderQrSvg(lanPairUrl) : null,
      lanApkUrl ? renderQrSvg(lanApkUrl) : null,
    ]);
    response.json({
      ok: true,
      avatarVersion: eff.avatarVersion,
      defaultModel: bridge.getDefaultModel?.() ?? null,
      defaultThinkingLevel: bridge.getDefaultThinkingLevel?.() ?? null,
      defaultMode: bridge.getDefaultMode?.() ?? null,
      models: bridge.getDiscoveredModels(),
      thinkingLevels: bridge.getDiscoveredThinkingLevels(),
      modes: bridge.getDiscoveredModes?.() ?? [],
      desktopEvents: store.listDesktopEvents(30),
      unreadDesktopEventCount: store.getUnreadDesktopEventCount(),
      todos: store.listTodos(200),
      botName: eff.botName,
      configuredBotName: config.botName,
      defaultCwd: eff.cwd,
      proxyUrl: config.proxyUrl,
      allowOutboundFiles: config.allowOutboundFiles,
      allowLanAccess: config.allowLanAccess,
      personaExtension: {
        provider: eff.provider,
        enabled: eff.enabled,
        raw: personas.getRaw(),
        personaFile: personas.getPersonaFilePath(),
        hasSystemPrompt: Boolean(eff.systemPrompt),
        stickerCount: stickers.list().length,
      },
      chats: store.listChats(),
      tailscaleIp,
      port: config.port,
      token: config.token,
      pairUrl,
      apkUrl,
      localApkUrl: `http://127.0.0.1:${config.port}/api/apk?token=${encodedToken}`,
      pairQrSvg,
      apkQrSvg,
      lanIp,
      lanPairUrl,
      lanApkUrl,
      lanPairQrSvg,
      lanApkQrSvg,
      agyInstalled: config.agyInstalled,
      agyReady: bridge.isReady(),
      connectedClients: socket.clientCount(),
      autoStart: isAutoStartEnabled(),
      platform: process.platform,
      apk: resolveApkInfo(),
    });
  });
  app.post('/api/desktop/autostart', json, (request, response) => {
    if (!isLocalRequest(request)) throw new GatewayError(403, '仅允许电脑本机访问');
    const body = bodyObject(request.body ?? {});
    if (typeof body.enabled !== 'boolean') throw new GatewayError(400, 'enabled 必须是布尔值');
    const autoStart = setAutoStartEnabled(body.enabled);
    response.json({ ok: true, autoStart });
  });
  app.post('/api/desktop/config', json, (request, response) => {
    if (!isLocalRequest(request)) throw new GatewayError(403, '仅允许电脑本机访问');
    const body = bodyObject(request.body ?? {});
    const patch: Partial<SavedGatewaySettings> = {};
    let personaChanged = false;
    if (body.botName !== undefined) {
      const name = optionalString(body.botName, 'botName', 60);
      if (name) {
        config.botName = name;
        patch.botName = name;
        personaChanged = true;
      }
    }
    if (body.defaultCwd !== undefined) {
      const cwd = optionalString(body.defaultCwd, 'defaultCwd', 1024);
      if (cwd) {
        const resolved = path.resolve(cwd);
        if (!statSync(resolved, { throwIfNoEntry: false })?.isDirectory()) {
          throw new GatewayError(400, '工作目录不存在');
        }
        config.defaultCwd = resolved;
        patch.defaultCwd = resolved;
        // Also update the default chat's cwd if it's idle so switching drives takes effect immediately
        if (body.applyToDefaultChat !== false && store.getChat('default') && !socket.isActive('default')) {
          store.updateChat('default', { cwd: resolved });
        }
      }
    }
    if (body.proxyUrl !== undefined) {
      const raw = typeof body.proxyUrl === 'string' ? body.proxyUrl.trim() : '';
      config.proxyUrl = raw;
      patch.proxyUrl = raw;
    }
    if (typeof body.allowOutboundFiles === 'boolean') {
      config.allowOutboundFiles = body.allowOutboundFiles;
      patch.allowOutboundFiles = body.allowOutboundFiles;
    }
    if (typeof body.allowLanAccess === 'boolean') patch.allowLanAccess = body.allowLanAccess;
    if (body.rotateToken === true) {
      config.token = rotatePairingToken(config.dataDir, patch);
      socket.disconnectAllClients('配对令牌已重置');
    } else if (Object.keys(patch).length > 0) {
      saveConfigPatch(config.dataDir, patch);
    }
    if (patch.allowLanAccess !== undefined) config.allowLanAccess = patch.allowLanAccess;
    if (personaChanged) notifyPersonaChange();
    response.json({
      ok: true,
      botName: getPersona().botName,
      defaultCwd: config.defaultCwd,
      proxyUrl: config.proxyUrl,
      allowOutboundFiles: config.allowOutboundFiles,
      allowLanAccess: config.allowLanAccess,
      restartRecommended: Boolean(body.proxyUrl !== undefined || body.allowOutboundFiles !== undefined),
    });
  });
  app.post('/api/desktop/push-file', json, async (request, response) => {
    if (!isLocalRequest(request)) throw new GatewayError(403, '仅允许电脑本机访问');
    const body = bodyObject(request.body ?? {});
    const chatId = optionalString(body.chatId, 'chatId', 256) ?? store.listChats()[0]?.id ?? 'default';
    const source = optionalString(body.source, 'source', 2048)
      ?? optionalString(body.localPath, 'localPath', 2048)
      ?? optionalString(body.url, 'url', 2048);
    if (!source) throw new GatewayError(400, '请提供本地路径 localPath 或远程链接 url');
    const filename = optionalString(body.filename, 'filename', 255);
    const text = optionalString(body.text, 'text', 2000);
    const messages = await socket.pushAssistantFile(chatId, { source, filename, text });
    response.json({ ok: true, chatId, messages });
  });

  // Desktop local-only chat management endpoints for the side pane
  app.get('/api/desktop/chats', (request, response) => {
    if (!isLocalRequest(request)) throw new GatewayError(403, '仅允许电脑本机访问');
    response.json({ ok: true, chats: store.listChats() });
  });
  app.post('/api/desktop/chats', json, (request, response) => {
    if (!isLocalRequest(request)) throw new GatewayError(403, '仅允许电脑本机访问');
    const patch = chatPatch(request.body);
    const cwd = patch.cwd ?? getPersona().cwd;
    if (!statSync(cwd, { throwIfNoEntry: false })?.isDirectory()) {
      throw new GatewayError(400, '工作目录不存在');
    }
    response.status(201).json({ ok: true, chat: store.createChat({ ...patch, cwd }) });
  });
  app.patch('/api/desktop/chats/:id', json, (request, response) => {
    if (!isLocalRequest(request)) throw new GatewayError(403, '仅允许电脑本机访问');
    const chat = store.getChat(request.params.id);
    if (!chat) throw new GatewayError(404, '对话不存在');
    const patch = chatPatch(request.body);
    if (patch.cwd !== undefined) {
      if (!statSync(patch.cwd, { throwIfNoEntry: false })?.isDirectory()) {
        throw new GatewayError(400, '工作目录不存在');
      }
      if (patch.cwd !== chat.cwd && socket.isActive(chat.id)) {
        throw new GatewayError(409, '此对话正在生成回复，请稍后再试');
      }
    }
    response.json({ ok: true, chat: store.updateChat(chat.id, patch) });
  });
  app.post('/api/desktop/chats/:id/reset', json, (request, response) => {
    if (!isLocalRequest(request)) throw new GatewayError(403, '仅允许电脑本机访问');
    const chat = store.getChat(request.params.id);
    if (!chat) throw new GatewayError(404, '对话不存在');
    if (socket.isActive(chat.id)) throw new GatewayError(409, '此对话正在生成回复，请稍后再试');
    const { clearHistory } = bodyObject(request.body ?? {});
    store.resetChat(chat.id, clearHistory === true);
    response.json({ ok: true });
  });
  app.delete('/api/desktop/chats/:id', (request, response) => {
    if (!isLocalRequest(request)) throw new GatewayError(403, '仅允许电脑本机访问');
    const chat = store.getChat(request.params.id);
    if (!chat) throw new GatewayError(404, '对话不存在');
    if (socket.isActive(chat.id)) throw new GatewayError(409, '此对话正在生成回复，请稍后再试');
    if (!store.deleteChat(chat.id)) throw new GatewayError(409, '至少需要保留一个对话');
    response.json({ ok: true });
  });

  const addDesktopEvent = (local: boolean): RequestHandler => (request, response) => {
    const body = bodyObject(request.body);
    const title = optionalText(body.title, 'title');
    const summary = optionalText(body.summary, 'summary') || title;
    if (!summary || summary.length > 500) throw new GatewayError(400, '无效的字段 summary');
    const { status } = body;
    if (status !== undefined && status !== 'done' && status !== 'error') {
      throw new GatewayError(400, '无效的字段 status');
    }
    const event = store.addDesktopEvent({
      conversationId: body.conversationId === null ? null : optionalText(body.conversationId, 'conversationId'),
      projectName: optionalText(body.projectName, 'projectName'),
      title,
      summary,
      status,
    });
    socket.broadcastDesktopEvent(event);
    response.status(201).json({ ...(local ? { ok: true } : {}), event });
  };
  const readDesktopEvents: RequestHandler = (_request, response) => {
    store.markAllDesktopEventsRead();
    socket.broadcastDesktopEventsRead();
    response.json({ ok: true });
  };
  const deleteDesktopEvent: RequestHandler<{ id: string }> = (request, response) => {
    if (!store.deleteDesktopEvent(request.params.id)) throw new GatewayError(404, '桌面通知不存在');
    socket.broadcastDesktopEventDeleted(request.params.id);
    response.json({ ok: true });
  };
  const clearDesktopEvents: RequestHandler = (_request, response) => {
    store.clearDesktopEvents();
    socket.broadcastDesktopEventsCleared();
    response.json({ ok: true });
  };

  const addTodo = (local: boolean): RequestHandler => (request, response) => {
    const body = bodyObject(request.body);
    const text = optionalString(body.text, 'text', 500);
    if (text === undefined) throw new GatewayError(400, '无效的字段 text');
    const sourceEventId = body.sourceEventId === null ? null : optionalText(body.sourceEventId, 'sourceEventId');
    const todo = store.addTodo({ text, sourceEventId });
    const todos = store.listTodos(200);
    socket.broadcastTodosUpdated(todos);
    response.status(201).json({ ...(local ? { ok: true } : {}), todo, todos });
  };
  const updateTodo = (local: boolean): RequestHandler<{ id: string }> => (request, response) => {
    const body = bodyObject(request.body);
    const text = optionalString(body.text, 'text', 500);
    const { done } = body;
    if (done !== undefined && typeof done !== 'boolean') throw new GatewayError(400, '无效的字段 done');
    const todo = store.updateTodo(request.params.id, { text, done });
    if (!todo) throw new GatewayError(404, '待办事项不存在');
    const todos = store.listTodos(200);
    socket.broadcastTodosUpdated(todos);
    response.json({ ...(local ? { ok: true } : {}), todo, todos });
  };
  const deleteTodo: RequestHandler<{ id: string }> = (request, response) => {
    if (!store.deleteTodo(request.params.id)) throw new GatewayError(404, '待办事项不存在');
    const todos = store.listTodos(200);
    socket.broadcastTodosUpdated(todos);
    response.json({ ok: true, todos });
  };

  const requireDesktopLocal: RequestHandler = (request, _response, next) => {
    if (!isLocalRequest(request)) throw new GatewayError(403, '仅允许电脑本机访问');
    next();
  };
  app.post('/api/desktop/events', requireDesktopLocal, json, addDesktopEvent(true));
  app.post('/api/desktop/events/read-all', requireDesktopLocal, readDesktopEvents);
  app.delete('/api/desktop/events/:id', requireDesktopLocal, deleteDesktopEvent);
  app.delete('/api/desktop/events', requireDesktopLocal, clearDesktopEvents);
  app.post('/api/desktop/todos', requireDesktopLocal, json, addTodo(true));
  app.patch('/api/desktop/todos/:id', requireDesktopLocal, json, updateTodo(true));
  app.delete('/api/desktop/todos/:id', requireDesktopLocal, deleteTodo);

  app.get('/api/avatar', (_request, response) => {
    const eff = getPersona();
    if (!existsSync(eff.avatarPath)) throw new GatewayError(404, '头像不存在');
    response.setHeader('Cache-Control', 'no-cache');
    response.sendFile(eff.avatarPath, { dotfiles: 'allow' });
  });
  app.get('/api/stickers', (_request, response) => {
    getPersona();
    response.json({ stickers: stickers.list() });
  });
  app.get('/api/stickers/:filename', (request, response) => {
    getPersona();
    const file = stickers.resolve(request.params.filename);
    if (!file) throw new GatewayError(404, '表情不存在');
    response.sendFile(file, { maxAge: '7d', dotfiles: 'allow' });
  });

  app.use(['/api/desktop-events', '/api/todos'], requireToken(false, false));
  app.get('/api/desktop-events', (_request, response) => {
    response.json({ events: store.listDesktopEvents(60), unreadCount: store.getUnreadDesktopEventCount() });
  });
  app.post('/api/desktop-events', json, addDesktopEvent(false));
  app.post('/api/desktop-events/read-all', readDesktopEvents);
  app.delete('/api/desktop-events/:id', deleteDesktopEvent);
  app.delete('/api/desktop-events', clearDesktopEvents);

  app.get('/api/todos', (_request, response) => {
    response.json({ todos: store.listTodos(200) });
  });
  app.post('/api/todos', json, addTodo(false));
  app.patch('/api/todos/:id', json, updateTodo(false));
  app.delete('/api/todos/:id', deleteTodo);

  app.use('/api', requireToken());
  app.get('/api/meta', (_request, response) => {
    const tailscaleIp = detectTailscaleIp() ?? config.tailscaleIp;
    const apk = resolveApkInfo();
    const eff = getPersona();
    response.json({
      botName: eff.botName,
      avatarVersion: eff.avatarVersion,
      personaProvider: eff.provider,
      tailscaleIp,
      lanIp: detectLanIp(),
      allowLanAccess: config.allowLanAccess,
      port: config.port,
      agyInstalled: config.agyInstalled,
      agyReady: bridge.isReady(),
      defaultCwd: eff.cwd,
      defaultModel: bridge.getDefaultModel?.() ?? null,
      defaultThinkingLevel: bridge.getDefaultThinkingLevel?.() ?? null,
      defaultMode: bridge.getDefaultMode?.() ?? null,
      models: bridge.getDiscoveredModels(),
      thinkingLevels: bridge.getDiscoveredThinkingLevels(),
      modes: bridge.getDiscoveredModes?.() ?? [],
      latestApk: apk.exists
        ? {
            versionCode: apk.versionCode,
            versionName: apk.versionName,
            sizeBytes: apk.sizeBytes,
            updatedAt: apk.updatedAt,
            variant: apk.variant,
          }
        : null,
    });
  });
  app.get('/api/apk', (_request, response) => {
    const apk = resolveApkInfo();
    if (!apk.exists) throw new GatewayError(404, 'APK 尚未内置或构建');
    response.type('application/vnd.android.package-archive');
    response.setHeader('Content-Disposition', 'attachment; filename="floatneko.apk"');
    response.sendFile(apk.path, { dotfiles: 'allow' });
  });
  app.post('/api/upload', express.json({ limit: uploadJsonLimit, inflate: false }), async (request, response) => {
    const saved = await uploads.save(request.body);
    response.json({
      id: saved.id, filename: saved.filename, mimeType: saved.mimeType,
      sizeBytes: saved.sizeBytes, isImage: saved.isImage, url: saved.url,
    });
  });
  app.post('/api/upload-raw', express.raw({ type: '*/*', limit: maxUploadBytes, inflate: false }), async (request, response) => {
    const data = Buffer.isBuffer(request.body) ? request.body : Buffer.alloc(0);
    const rawHeaderName = request.get('X-File-Name') ?? (typeof request.query.filename === 'string' ? request.query.filename : undefined);
    let filename = rawHeaderName;
    if (rawHeaderName) {
      try { filename = decodeURIComponent(rawHeaderName); } catch { filename = rawHeaderName; }
    }
    const mimeType = request.get('Content-Type') ?? 'application/octet-stream';
    const saved = await uploads.saveBuffer(data, filename, mimeType);
    response.json({
      id: saved.id, filename: saved.filename, mimeType: saved.mimeType,
      sizeBytes: saved.sizeBytes, isImage: saved.isImage, url: saved.url,
    });
  });
  app.get('/api/uploads/:filename', (request, response) => {
    const file = uploads.resolve(request.params.filename);
    if (!file) throw new GatewayError(404, '上传的文件不存在');
    if (!file.isImage) {
      const encodedName = encodeURIComponent(file.originalName);
      response.setHeader('Content-Disposition', `attachment; filename*=UTF-8''${encodedName}`);
    }
    response.type(file.mimeType).sendFile(file.absolutePath, { cacheControl: false, dotfiles: 'allow' });
  });

  function chatOr404(id: string) {
    const chat = store.getChat(id);
    if (!chat) throw new GatewayError(404, '对话不存在');
    return chat;
  }
  function requireIdle(id: string): void {
    if (socket.isActive(id)) throw new GatewayError(409, '此对话正在生成回复，请稍后再试');
  }

  app.get('/api/chats', (_request, response) => response.json({ chats: store.listChats() }));
  app.post('/api/chats', json, (request, response) => {
    const patch = chatPatch(request.body);
    response.status(201).json({ chat: store.createChat({ ...patch, cwd: patch.cwd ?? getPersona().cwd }) });
  });
  app.patch('/api/chats/:id', json, (request, response) => {
    const { id, cwd, systemPrompt } = chatOr404(request.params.id);
    const patch = chatPatch(request.body);
    if ((patch.cwd !== undefined && patch.cwd !== cwd) || (patch.systemPrompt !== undefined && patch.systemPrompt !== systemPrompt)) {
      requireIdle(id);
    }
    response.json({ chat: store.updateChat(id, patch) });
  });
  app.delete('/api/chats/:id', (request, response) => {
    const { id } = chatOr404(request.params.id);
    requireIdle(id);
    if (!store.deleteChat(id)) throw new GatewayError(409, '至少需要保留一个对话');
    response.json({ ok: true });
  });
  app.get('/api/chats/:id/messages', (request, response) => {
    const { id } = chatOr404(request.params.id);
    const raw = request.query.limit;
    const limit = typeof raw === 'string' && /^\d+$/.test(raw) ? Number(raw) : undefined;
    if (raw !== undefined && (!limit || !Number.isSafeInteger(limit))) {
      throw new GatewayError(400, 'limit 必须是正整数');
    }
    response.json({ messages: store.listMessages(id, limit).map(publicMessage) });
  });
  app.post('/api/chats/:id/reset', json, (request, response) => {
    const { id } = chatOr404(request.params.id);
    const { clearHistory } = bodyObject(request.body ?? {});
    if (clearHistory !== undefined && typeof clearHistory !== 'boolean') {
      throw new GatewayError(400, 'clearHistory 必须是布尔值');
    }
    requireIdle(id);
    store.resetChat(id, clearHistory === true);
    response.json({ ok: true });
  });
  app.post('/api/chats/:id/push-file', json, async (request, response) => {
    const { id } = chatOr404(request.params.id);
    const body = bodyObject(request.body ?? {});
    const source = optionalString(body.source, 'source', 2048)
      ?? optionalString(body.localPath, 'localPath', 2048)
      ?? optionalString(body.url, 'url', 2048);
    if (!source) throw new GatewayError(400, '请提供本地路径 localPath 或远程链接 url');
    const filename = optionalString(body.filename, 'filename', 255);
    const text = optionalString(body.text, 'text', 2000);
    const messages = await socket.pushAssistantFile(id, { source, filename, text });
    response.json({ ok: true, chatId: id, messages });
  });

  app.use(['/api', '/ws'], (_request, _response) => {
    throw new GatewayError(404, '资源不存在');
  });
  const staticDir = path.resolve(webDist ?? path.join(GATEWAY_DIR, 'web'));
  const indexPage = path.join(staticDir, 'index.html');
  if (statSync(indexPage, { throwIfNoEntry: false })?.isFile()) {
    app.use(express.static(staticDir));
    app.use((request, response, next) => {
      if ((request.method === 'GET' || request.method === 'HEAD') && request.accepts('html')) {
        response.sendFile(indexPage, { dotfiles: 'allow' });
      } else {
        next();
      }
    });
  }
  app.use((_request, _response) => { throw new GatewayError(404, '资源不存在'); });
  app.use(handleError);

  let closing: Promise<void> | undefined;
  function close(): Promise<void> {
    if (closing) return closing;
    stopPersonaWatch();
    clearInterval(authSweep);
    socket.stop();
    const httpClosed = new Promise<void>((resolve, reject) => {
      server.close((error) => {
        if (error && (error as NodeJS.ErrnoException).code !== 'ERR_SERVER_NOT_RUNNING') reject(error);
        else resolve();
      });
      server.closeAllConnections();
    });
    closing = Promise.allSettled([httpClosed, bridge.dispose()]).then(async (results) => {
      await socket.drain();
      const failed = results.find((result) => result.status === 'rejected');
      if (failed) throw failed.reason;
    });
    return closing;
  }

  return { app, server, close };
}
