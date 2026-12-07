import { execFile, spawn } from 'node:child_process';
import { existsSync, mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { readFile } from 'node:fs/promises';
import { createServer } from 'node:http';
import { homedir } from 'node:os';
import path from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { promisify } from 'node:util';

const execFileAsync = promisify(execFile);
const SIDECAR_DIR = path.dirname(fileURLToPath(import.meta.url));
const PLUGIN_ROOT = path.resolve(SIDECAR_DIR, '..', '..');
const GATEWAY_DIR = path.join(PLUGIN_ROOT, 'gateway');
const GATEWAY_ENTRY = path.join(GATEWAY_DIR, 'dist', 'index.js');
const ENSURE_SCRIPT = path.join(PLUGIN_ROOT, 'scripts', 'ensure-gateway.ps1');
const START_VBS = path.join(PLUGIN_ROOT, 'scripts', 'start-gateway-silent.vbs');
const DATA_DIR = path.join(homedir(), '.gemini', 'config', 'floatneko');
const PID_FILE = path.join(DATA_DIR, 'gateway.pid');
const SIDECAR_ERROR_LOG = path.join(DATA_DIR, 'sidecar-error.log');

function logSidecarError(err) {
  try {
    mkdirSync(DATA_DIR, { recursive: true });
    const text = `[${new Date().toISOString()}] ${err?.stack || String(err)}\n`;
    writeFileSync(SIDECAR_ERROR_LOG, text, { flag: 'a', encoding: 'utf8' });
  } catch {}
}

process.on('uncaughtException', (err) => {
  logSidecarError(err);
  console.error(err);
  process.exit(1);
});
process.on('unhandledRejection', (err) => {
  logSidecarError(err);
  console.error(err);
  process.exit(1);
});

const FALLBACK_PRELOAD_JS = `(function(){
  const injected = typeof window.__ANTIGRAVITY_SIDECAR_CONFIG__ === 'object' && window.__ANTIGRAVITY_SIDECAR_CONFIG__ ? window.__ANTIGRAVITY_SIDECAR_CONFIG__ : null;
  const rawSearch = typeof window.__ANTIGRAVITY_SIDECAR_SEARCH__ === 'string' && window.__ANTIGRAVITY_SIDECAR_SEARCH__ ? window.__ANTIGRAVITY_SIDECAR_SEARCH__ : (window.location.search || '');
  const search = rawSearch && !rawSearch.startsWith('?') ? '?' + rawSearch : rawSearch;
  const params = new URLSearchParams(search);
  const token = (injected && typeof injected.token === 'string' ? injected.token : null) ?? params.get('token');
  window.addEventListener('message', (event) => {
    if (event.data && event.data.type === 'theme-change' && event.data.payload && event.data.payload.cssVariables) {
      for (const [k, v] of Object.entries(event.data.payload.cssVariables)) {
        document.documentElement.style.setProperty(k, v);
      }
    }
  });
  window.sidecar = {
    fetch(url, options) {
      const opts = Object.assign({}, options || {});
      const headers = new Headers(opts.headers || {});
      if (token) headers.set('X-Sidecar-Token', token);
      opts.headers = headers;
      return window.fetch(url, opts);
    }
  };
})();`;

class FallbackSidecarResponse {
  constructor(body, { contentType = 'text/plain; charset=utf-8', status = 200, headers } = {}) {
    Object.assign(this, { body, contentType, status, headers });
  }
}

class FallbackSidecarApp {
  #token;
  #port;
  #pages = new Map();
  #apis = new Map();

  constructor() {
    const portStr = process.env.ANTIGRAVITY_SIDECAR_WEB_PORT;
    if (!portStr) {
      throw new Error('Missing ANTIGRAVITY_SIDECAR_WEB_PORT environment variable.');
    }
    this.#token = process.env.ANTIGRAVITY_SIDECAR_UI_TOKEN || '';
    this.#port = Number.parseInt(portStr, 10);
  }

  page(route, handler) { this.#pages.set(route, handler); }

  api(route, handler, method = 'POST') {
    if (!this.#apis.has(route)) this.#apis.set(route, new Map());
    this.#apis.get(route).set(method.toUpperCase(), handler);
  }

  #validateToken(req, url) {
    if (url.pathname === '/preload.js') return true;
    if (!this.#token) return true;
    const provided = req.headers['x-sidecar-token'] || url.searchParams.get('token');
    return provided === this.#token;
  }

  run() {
    this.#pages.set('/preload.js', () => new FallbackSidecarResponse(FALLBACK_PRELOAD_JS, {
      contentType: 'application/javascript; charset=utf-8', headers: { 'Cache-Control': 'no-store' },
    }));
    const server = createServer(async (req, res) => {
      const url = new URL(req.url || '/', `http://127.0.0.1:${this.#port}`);
      if (req.method !== 'GET' && !this.#validateToken(req, url)) {
        res.writeHead(401, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify({ error: 'unauthorized' }));
        return;
      }
      if (req.method === 'GET' && this.#pages.has(url.pathname)) {
        try {
          const content = await this.#pages.get(url.pathname)();
          if (content?.body !== undefined && content.contentType) {
            res.writeHead(content.status ?? 200, { 'Content-Type': content.contentType, ...content.headers });
            res.end(content.body);
            return;
          }
          const isJS = url.pathname.endsWith('.js');
          res.writeHead(200, {
            'Content-Type': isJS ? 'application/javascript; charset=utf-8' : 'text/html; charset=utf-8',
            'Cache-Control': 'no-store',
          });
          res.end(content);
        } catch (err) {
          res.writeHead(500, { 'Content-Type': 'text/plain; charset=utf-8' });
          res.end(err?.message || 'Internal Error');
        }
        return;
      }
      if (this.#apis.has(url.pathname)) {
        const methodMap = this.#apis.get(url.pathname);
        const handler = methodMap.get(req.method || 'GET');
        if (!handler) {
          res.writeHead(405, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify({ error: 'Method Not Allowed' }));
          return;
        }
        let body = '';
        req.on('data', (chunk) => { body += chunk; });
        req.on('end', async () => {
          try {
            const data = {};
            for (const [k, v] of url.searchParams.entries()) {
              if (k.toLowerCase() !== 'token') data[k] = v;
            }
            if (body) Object.assign(data, JSON.parse(body));
            const result = await handler(data);
            res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
            res.end(JSON.stringify(result));
          } catch (err) {
            res.writeHead(500, { 'Content-Type': 'application/json; charset=utf-8' });
            res.end(JSON.stringify({ error: err?.message || String(err) }));
          }
        });
        return;
      }
      res.writeHead(404);
      res.end('Not found');
    });
    return new Promise((resolve, reject) => {
      server.once('error', reject);
      server.listen(this.#port, '127.0.0.1', () => {
        console.log(`[sidecar] listening on 127.0.0.1:${server.address().port} (fallback)`);
        resolve(server);
      });
    });
  }
}

async function resolveSidecarSdk() {
  if (process.env.FLOATNEKO_FORCE_FALLBACK_SIDECAR !== '1') {
    const candidates = [
      'sidecar_sdk',
      path.join(homedir(), '.gemini', 'antigravity', 'lib', 'node_modules', 'sidecar_sdk', 'index.mjs'),
      path.join(homedir(), '.gemini', 'config', 'node_modules', 'sidecar_sdk', 'index.mjs'),
    ];
    for (const candidate of candidates) {
      try {
        if (candidate !== 'sidecar_sdk' && !existsSync(candidate)) continue;
        const spec = candidate === 'sidecar_sdk' ? candidate : pathToFileURL(candidate).href;
        const mod = await import(spec);
        if (typeof mod.SidecarApp === 'function' && typeof mod.Response === 'function') {
          return { SidecarApp: mod.SidecarApp, SidecarResponse: mod.Response };
        }
      } catch {}
    }
  }
  return { SidecarApp: FallbackSidecarApp, SidecarResponse: FallbackSidecarResponse };
}

function readConfiguredPort() {
  try {
    const cfgPath = path.join(DATA_DIR, 'config.json');
    if (existsSync(cfgPath)) {
      const parsed = JSON.parse(readFileSync(cfgPath, 'utf8'));
      if (Number.isInteger(parsed.port) && parsed.port > 0 && parsed.port <= 65535) {
        return parsed.port;
      }
    }
  } catch {}
  return 8787;
}

function gatewayBase() {
  return `http://127.0.0.1:${readConfiguredPort()}`;
}

function getStartupVbsPath() {
  const appData = process.env.APPDATA || path.join(process.env.USERPROFILE || '', 'AppData', 'Roaming');
  return path.join(appData, 'Microsoft', 'Windows', 'Start Menu', 'Programs', 'Startup', 'FloatNekoGateway.vbs');
}

function isAutoStartEnabled() {
  return process.platform === 'win32' && existsSync(getStartupVbsPath());
}

function setAutoStartEnabled(enabled) {
  if (process.platform !== 'win32') return false;
  const vbsPath = getStartupVbsPath();
  if (enabled) {
    mkdirSync(path.dirname(vbsPath), { recursive: true });
    const content = [
      'Set WshShell = CreateObject("WScript.Shell")',
      `WshShell.Run "wscript.exe """ & "${START_VBS.replace(/"/g, '""')}" & """", 0, False`,
      '',
    ].join('\r\n');
    // UTF-16LE with BOM so Windows Script Host handles non-ASCII (e.g. Chinese) user profile paths cleanly
    const utf16Bom = Buffer.concat([Buffer.from([0xFF, 0xFE]), Buffer.from(content, 'utf16le')]);
    writeFileSync(vbsPath, utf16Bom);
    return true;
  }
  if (existsSync(vbsPath)) rmSync(vbsPath, { force: true });
  return false;
}

async function showWindowsPicker(dialog, settings, selection, env = process.env) {
  if (process.platform !== 'win32') return null;
  const script = [
    '[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)',
    'Add-Type -AssemblyName System.Windows.Forms',
    `$dlg = New-Object System.Windows.Forms.${dialog}`,
    ...settings,
    '$owner = New-Object System.Windows.Forms.Form; $owner.TopMost = $true',
    `if ($dlg.ShowDialog($owner) -eq [System.Windows.Forms.DialogResult]::OK) { Write-Output $dlg.${selection} }`,
  ].join('; ');
  const { stdout } = await execFileAsync('powershell.exe', [
    '-NoProfile', '-STA', '-EncodedCommand', Buffer.from(script, 'utf16le').toString('base64'),
  ], { windowsHide: true, timeout: 120_000, env });
  return stdout.trim() || null;
}

function pickFolderWin(initialPath = '', lang) {
  return showWindowsPicker('FolderBrowserDialog', [
    `$dlg.Description = '${lang === 'en' ? 'Choose a FloatNeko folder' : '选择 FloatNeko 文件夹'}'`,
    '$init = $env:FLOATNEKO_INIT_DIR',
    'if ($init -and (Test-Path -LiteralPath $init -PathType Container)) { $dlg.SelectedPath = $init }',
  ], 'SelectedPath', { ...process.env, FLOATNEKO_INIT_DIR: String(initialPath || '') });
}

function pickImageFileWin(lang) {
  return showWindowsPicker('OpenFileDialog', [
    `$dlg.Title = '${lang === 'en' ? 'Choose an avatar image' : '选择助手头像图片'}'`,
    `$dlg.Filter = '${lang === 'en' ? 'Images' : '图片'} (*.png;*.jpg;*.jpeg;*.webp;*.gif)|*.png;*.jpg;*.jpeg;*.webp;*.gif'`,
  ], 'FileName');
}

function pickAnyFileWin(lang) {
  return showWindowsPicker('OpenFileDialog', [
    `$dlg.Title = '${lang === 'en' ? 'Choose a file to push' : '选择要推送的文件'}'`,
    "$dlg.Filter = 'All files (*.*)|*.*'",
  ], 'FileName');
}

async function fetchGatewayStatus() {
  const port = readConfiguredPort();
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 3000);
  try {
    const res = await fetch(`${gatewayBase()}/api/desktop/status`, { signal: controller.signal });
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    const data = await res.json();
    return { running: true, platform: process.platform, ...data };
  } catch {
    return {
      running: false,
      platform: process.platform,
      botName: 'FloatNeko',
      configuredBotName: 'FloatNeko',
      defaultCwd: homedir(),
      proxyUrl: '',
      port,
      tailscaleIp: null,
      lanIp: null,
      lanPairUrl: null,
      lanApkUrl: null,
      lanPairQrSvg: null,
      lanApkQrSvg: null,
      connectedClients: 0,
      autoStart: isAutoStartEnabled(),
      chats: [],
      avatarVersion: '',
      defaultModel: null,
      defaultThinkingLevel: null,
      defaultMode: null,
      models: [],
      thinkingLevels: [],
      modes: [],
      desktopEvents: [],
      unreadDesktopEventCount: 0,
      todos: [],
      allowOutboundFiles: true,
      allowLanAccess: false,
      personaExtension: {
        provider: null,
        enabled: false,
        raw: null,
        personaFile: path.join(DATA_DIR, 'persona.json'),
        hasSystemPrompt: false,
        stickerCount: 0,
      },
      apk: { exists: false, variant: null, sizeBytes: 0, updatedAt: null },
    };
  } finally {
    clearTimeout(timer);
  }
}

function resolveStandaloneNodeExec() {
  return /^node(\.exe)?$/i.test(path.basename(process.execPath)) ? process.execPath : null;
}

async function startGateway() {
  if (!existsSync(GATEWAY_ENTRY)) {
    throw Object.assign(
      new Error('缺少网关构建产物 gateway/dist/index.js，请先在插件 gateway 目录执行 npm install && npm run build'),
      { code: 'gateway_build_missing' },
    );
  }
  const logFile = path.join(DATA_DIR, 'gateway.log');
  const standaloneNode = resolveStandaloneNodeExec();
  if (process.platform === 'win32') {
    const childEnv = { ...process.env };
    if (standaloneNode) childEnv.FLOATNEKO_NODE_EXE = standaloneNode;
    else delete childEnv.FLOATNEKO_NODE_EXE;
    await execFileAsync(
      'powershell.exe',
      ['-NoProfile', '-WindowStyle', 'Hidden', '-ExecutionPolicy', 'Bypass', '-File', ENSURE_SCRIPT],
      {
        windowsHide: true,
        timeout: 20000,
        env: childEnv,
      },
    );
  } else {
    mkdirSync(DATA_DIR, { recursive: true });
    const child = spawn(standaloneNode || 'node', [GATEWAY_ENTRY], {
      cwd: GATEWAY_DIR,
      detached: true,
      stdio: 'ignore',
    });
    child.unref();
    if (child.pid) writeFileSync(PID_FILE, String(child.pid), 'utf8');
  }

  for (let i = 0; i < 20; i++) {
    const status = await fetchGatewayStatus();
    if (status.running) return status;
    await sleep(250);
  }
  let tail = '';
  try {
    if (existsSync(logFile)) {
      tail = readFileSync(logFile, 'utf8').trim().split(/\r?\n/).slice(-4).join(' | ');
    }
  } catch {}
  throw Object.assign(
    new Error(tail ? `网关启动失败：${tail}` : '网关启动超时，请检查 Node.js 版本（需要 Node 22.13+）及端口是否被占用'),
    { code: tail ? 'gateway_start_failed' : 'gateway_start_timeout' },
  );
}

async function stopGateway() {
  const port = readConfiguredPort();
  if (process.platform === 'win32') {
    const ps = [
      '$entry = [regex]::Escape($env:FLOATNEKO_GATEWAY_ENTRY)',
      `$conns = Get-NetTCPConnection -LocalPort ${port} -State Listen -ErrorAction SilentlyContinue`,
      'foreach ($c in $conns) {',
      '  $p = Get-CimInstance Win32_Process -Filter "ProcessId=$($c.OwningProcess)" -ErrorAction SilentlyContinue',
      '  if ($p -and $p.Name -match "^node(\\.exe)?$" -and $p.CommandLine -and ($p.CommandLine -match $entry -or $p.CommandLine -match "floatneko[\\\\/].*dist[\\\\/]index\\.js")) {',
      '    Stop-Process -Id $c.OwningProcess -Force -ErrorAction SilentlyContinue',
      '  }',
      '}',
    ].join('; ');
    await execFileAsync('powershell.exe', ['-NoProfile', '-NonInteractive', '-Command', ps], {
      windowsHide: true,
      timeout: 8000,
      env: { ...process.env, FLOATNEKO_GATEWAY_ENTRY: GATEWAY_ENTRY },
    });
  } else {
    if (existsSync(PID_FILE)) {
      const pid = Number(readFileSync(PID_FILE, 'utf8').trim());
      if (Number.isInteger(pid) && pid > 0) {
        try { process.kill(pid, 'SIGTERM'); } catch {}
      }
      rmSync(PID_FILE, { force: true });
    }
  }
  await sleep(350);
  return fetchGatewayStatus();
}

async function gatewayJson(route, method = 'GET', payload) {
  const res = await fetch(`${gatewayBase()}${route}`, {
    method,
    headers: payload !== undefined ? { 'Content-Type': 'application/json' } : undefined,
    body: payload !== undefined ? JSON.stringify(payload) : undefined,
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    const errorCodes = new Map([
      ['文件不存在', 'file_missing'],
      ['指定的头像文件不存在', 'avatar_missing'],
      ['指定的表情目录不存在', 'stickers_missing'],
      ['桌面通知不存在', 'event_missing'],
      ['待办事项不存在', 'todo_missing'],
      ['工作目录不存在', 'workspace_missing'],
      ['对话不存在', 'chat_missing'],
      ['此对话正在生成回复，请稍后再试', 'chat_busy'],
      ['至少需要保留一个对话', 'chat_required'],
    ]);
    throw Object.assign(new Error(data.error || `HTTP ${res.status}`), {
      code: typeof data.error === 'string' && data.error.startsWith('找不到本地文件：')
        ? 'file_missing' : errorCodes.get(data.error),
    });
  }
  return data;
}

const { SidecarApp, SidecarResponse } = await resolveSidecarSdk();
const app = new SidecarApp();
const logoPath = path.join(PLUGIN_ROOT, 'assets', 'logo.png');
const pageResponse = (body, contentType) => new SidecarResponse(body, {
  contentType, headers: { 'Cache-Control': 'no-store' },
});
const textPage = (name, contentType) => async () => pageResponse(
  await readFile(new URL(name, import.meta.url), 'utf8'), `${contentType}; charset=utf-8`,
);
const logo = async () => pageResponse(await readFile(logoPath), 'image/png');

app.page('/', textPage('./panel.html', 'text/html'));
app.page('/panel.js', textPage('./panel.js', 'application/javascript'));
app.page('/logo.png', logo);
app.page('/avatar', async () => {
  try {
    const res = await fetch(`${gatewayBase()}/api/avatar`, { signal: AbortSignal.timeout(2000), redirect: 'error' });
    if (res.ok) return pageResponse(
      Buffer.from(await res.arrayBuffer()), res.headers.get('content-type') || 'application/octet-stream',
    );
  } catch {}
  return logo();
});

app.api('/api/status', fetchGatewayStatus);

function statusAction(route, handler) {
  app.api(`/api/${route}`, async (payload = {}) => {
    try {
      const feedback = await handler(payload);
      return { ...await fetchGatewayStatus(), ...feedback };
    } catch (error) {
      return { ...await fetchGatewayStatus(), actionError: error.message, actionErrorCode: error.code };
    }
  });
}

statusAction('start', async () => {
  await startGateway();
  return { noticeCode: 'started' };
});
statusAction('stop', async () => {
  await stopGateway();
  return { noticeCode: 'stopped' };
});
statusAction('restart', async () => {
  await stopGateway();
  await startGateway();
  return { noticeCode: 'restarted' };
});

statusAction('autostart', ({ enabled }) => {
  const autoStart = setAutoStartEnabled(Boolean(enabled));
  return { autoStart, noticeCode: autoStart ? 'autostart_enabled' : 'autostart_disabled' };
});

function registerPicker(route, picker) {
  app.api(`/api/${route}`, async (payload = {}) => {
    try {
      return { ok: true, path: await picker(payload) };
    } catch (error) {
      return { ok: false, error: error.message };
    }
  });
}

registerPicker('pick-folder', ({ initialPath, lang }) => pickFolderWin(initialPath, lang));
registerPicker('pick-image', ({ lang }) => pickImageFileWin(lang));
registerPicker('pick-file', ({ lang }) => pickAnyFileWin(lang));

app.api('/api/open-desktop', async () => {
  const url = `${gatewayBase()}/desktop`;
  if (process.platform === 'win32') {
    await execFileAsync('cmd.exe', ['/c', 'start', '""', url], { windowsHide: true, windowsVerbatimArguments: true });
  } else {
    await execFileAsync(process.platform === 'darwin' ? 'open' : 'xdg-open', [url]);
  }
  return { ok: true, url };
});

statusAction('config', async (payload) => {
  const data = await gatewayJson('/api/desktop/config', 'POST', payload);
  if (data.restartRecommended) {
    await stopGateway();
    await startGateway();
  }
  const noticeCode = payload.rotateToken === true
    ? (data.restartRecommended ? 'token_rotated' : 'token_rotated_live')
    : typeof payload.allowOutboundFiles === 'boolean'
      ? (data.allowOutboundFiles ? 'outbound_enabled' : 'outbound_disabled')
      : typeof payload.allowLanAccess === 'boolean'
        ? (data.allowLanAccess ? 'lan_enabled' : 'lan_disabled')
        : 'config_saved';
  return { noticeCode };
});

statusAction('persona', async (payload) => {
  await gatewayJson('/api/extensions/persona', 'POST', payload);
  return { noticeCode: payload.enabled === false ? 'persona_paused'
    : payload.enabled === true ? 'persona_saved' : 'persona_updated' };
});

statusAction('clear-persona', async () => {
  await gatewayJson('/api/extensions/persona', 'DELETE');
  return { noticeCode: 'persona_cleared' };
});

statusAction('chat-action', async ({ op, chatId, title, cwd, model, thinkingLevel, mode, clearHistory }) => {
  const chats = '/api/desktop/chats';
  if (op === 'create') {
    await gatewayJson(chats, 'POST', { title, cwd });
    return { noticeCode: 'chat_created' };
  }
  if (!chatId) throw new Error('Missing chat ID');
  const chat = `${chats}/${encodeURIComponent(chatId)}`;
  if (op === 'update') {
    await gatewayJson(chat, 'PATCH', { title, cwd, model, thinkingLevel, mode });
    if (cwd !== undefined) return { noticeCode: 'chat_workspace_changed', noticeParams: { cwd } };
    if (title !== undefined) return { noticeCode: 'chat_renamed' };
    if (mode !== undefined) return { noticeCode: 'chat_mode_changed' };
    if (model !== undefined || thinkingLevel !== undefined) return { noticeCode: 'chat_model_changed' };
    return { noticeCode: 'chat_updated' };
  }
  if (op === 'reset') {
    await gatewayJson(`${chat}/reset`, 'POST', { clearHistory: Boolean(clearHistory) });
    return { noticeCode: clearHistory ? 'chat_history_cleared' : 'chat_context_reset' };
  }
  if (op === 'delete') {
    await gatewayJson(chat, 'DELETE');
    return { noticeCode: 'chat_deleted' };
  }
  throw new Error('Invalid chat operation');
});

statusAction('push-file', async ({ chatId, localPath, text }) => {
  await gatewayJson('/api/desktop/push-file', 'POST', { chatId, localPath, text });
  return { noticeCode: 'file_pushed' };
});

statusAction('event-action', async ({ op, lang, id }) => {
  const events = '/api/desktop/events';
  switch (op) {
    case 'test':
      await gatewayJson(events, 'POST', {
        projectName: 'FloatNeko',
        title: lang === 'en' ? 'Test completion alert' : '测试完工提醒',
        summary: lang === 'en' ? 'Desktop-to-phone completion notification is working.' : '桌面端完工提醒链路正常，手机应已收到通知。',
        status: 'done',
      });
      return { noticeCode: 'test_alert_sent' };
    case 'read-all':
      await gatewayJson(`${events}/read-all`, 'POST');
      return { noticeCode: 'events_marked_read' };
    case 'delete':
      if (!id) throw new Error('Missing event ID');
      await gatewayJson(`${events}/${encodeURIComponent(id)}`, 'DELETE');
      return { noticeCode: 'event_deleted' };
    case 'clear':
      await gatewayJson(events, 'DELETE');
      return { noticeCode: 'events_cleared' };
    default:
      throw new Error('Invalid event operation');
  }
});

statusAction('todo-action', async ({ op, id, text, sourceEventId, done }) => {
  const todos = '/api/desktop/todos';
  if (op === 'add') {
    await gatewayJson(todos, 'POST', { text, sourceEventId });
    return { noticeCode: 'todo_added' };
  }
  if (!id) throw new Error('Missing To-Do ID');
  const todo = `${todos}/${encodeURIComponent(id)}`;
  if (op === 'toggle') {
    await gatewayJson(todo, 'PATCH', { done: Boolean(done) });
    return { noticeCode: 'todo_updated' };
  }
  if (op === 'delete') {
    await gatewayJson(todo, 'DELETE');
    return { noticeCode: 'todo_deleted' };
  }
  throw new Error('Invalid To-Do operation');
});

await app.run();
