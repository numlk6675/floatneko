import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { on, once } from 'node:events';
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { createServer, request as httpRequest } from 'node:http';
import { syncBuiltinESMExports } from 'node:module';
import os, { tmpdir, type NetworkInterfaceInfoIPv4 } from 'node:os';
import path from 'node:path';
import { DatabaseSync } from 'node:sqlite';
import test, { type TestContext } from 'node:test';
import { fileURLToPath } from 'node:url';
import { agent, client, methods, type SessionConfigOption } from '@agentclientprotocol/sdk';
import { WebSocket } from 'ws';
import { AcpAgentBridge, SAFE_AUTO_APPROVE_TOOLS, type IAgentBridge, type PermissionRequest, type PromptRequest } from '../src/acpBridge.js';
import { createApp } from '../src/app.js';
import { extractFileTags, findLiveSplitPoint, splitCasualSegments, splitStickerTailForStream, stripTrailingPeriod } from '../src/chatFormatter.js';
import { detectLanIp, isAllowedClientAddress, type GatewayConfig } from '../src/config.js';
import { GatewayError } from '../src/gatewaySupport.js';
import { StickerCatalog } from '../src/stickers.js';
import { ChatStore, type ChatMessage } from '../src/store.js';
import { UploadStore } from '../src/uploads.js';

function makeTempDir(): string {
  // Include a leading dot segment to ensure Express sendFile works inside ~/.gemini/
  const parent = mkdtempSync(path.join(tmpdir(), 'floatneko-test-'));
  const dotted = path.join(parent, '.gemini-sim');
  mkdirSync(dotted, { recursive: true });
  return dotted;
}

const PNG_1PX = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+a+X8AAAAASUVORK5CYII=',
  'base64',
);

class MockBridge implements IAgentBridge {
  public lastPrompt?: PromptRequest;
  async sendPrompt(req: PromptRequest) {
    this.lastPrompt = req;
    req.callbacks.onSessionId('mock-session');
    req.callbacks.onStatus('streaming');
    req.callbacks.onDelta(`Echo: ${req.text}`);
  }
  respondPermission() { return false; }
  async cancel() {}
  async dispose() {}
  async ensureConnected() {}
  isReady() { return true; }
  getDiscoveredModels(): ReturnType<IAgentBridge['getDiscoveredModels']> { return []; }
  getDiscoveredThinkingLevels(): ReturnType<IAgentBridge['getDiscoveredThinkingLevels']> { return []; }
}

async function startGateway(t: TestContext, bridge: IAgentBridge = new MockBridge(), authRateLimitMax?: number) {
  const dir = makeTempDir();
  const avatarPath = path.join(dir, 'default-logo.png');
  writeFileSync(avatarPath, PNG_1PX);
  const config: GatewayConfig = {
    token: 'a'.repeat(64), botName: 'FloatNeko', host: '127.0.0.1', port: 0,
    defaultCwd: dir, dataDir: dir, stickersDir: '', avatarPath, tailscaleIp: null,
    agyPath: '', agyInstalled: false, proxyUrl: '', autoApproveSafe: true,
    autoApproveAll: false, segmentedChat: false, allowOutboundFiles: true, allowLanAccess: false,
  };
  const store = new ChatStore(config);
  const { server, close } = createApp({
    config, store, bridge, stickers: new StickerCatalog(''), uploads: new UploadStore(dir), authRateLimitMax,
  });
  t.after(async () => {
    try { await close(); } finally {
      store.close();
      rmSync(path.dirname(dir), { recursive: true, force: true, maxRetries: 5 });
    }
  });
  server.listen(0, config.host);
  await once(server, 'listening');
  const addr = server.address();
  assert.ok(addr && typeof addr === 'object');
  config.port = addr.port;
  const base = `http://${config.host}:${addr.port}`;
  const auth = { Authorization: `Bearer ${config.token}` };
  return { base, auth, token: config.token, dir, store, port: addr.port };
}

function openSocket(t: TestContext, base: string, token: string, origin?: string): WebSocket {
  const ws = new WebSocket(`${base.replace('http:', 'ws:')}/ws?token=${encodeURIComponent(token)}`, {
    handshakeTimeout: 3000, origin,
  });
  t.after(() => ws.terminate());
  return ws;
}

async function expectSocketRejection(ws: WebSocket, status: number) {
  await assert.rejects(once(ws, 'open'), { message: `Unexpected server response: ${status}` });
}

async function nextSocketEvent(ws: WebSocket, type: string): Promise<Record<string, unknown>> {
  for await (const [raw] of on(ws, 'message', { signal: AbortSignal.timeout(3000) })) {
    const event = JSON.parse(raw.toString()) as Record<string, unknown>;
    if (event.type === type) return event;
  }
  throw new Error(`WebSocket closed before receiving ${type}`);
}

function ipv4(address: string, internal = false): NetworkInterfaceInfoIPv4 {
  return { address, internal, family: 'IPv4', netmask: '255.255.255.0', mac: '00:00:00:00:00:00', cidr: `${address}/24` };
}

test('LAN detection prefers physical WLAN over other adapters and address ranges', () => {
  assert.equal(detectLanIp({
    'VMware Network Adapter VMnet1': [ipv4('192.168.137.1')],
    'vEthernet (WSL)': [ipv4('172.25.80.1')],
    Tailscale: [ipv4('100.106.28.79')],
    'Ethernet 2': [ipv4('169.254.201.56'), ipv4('8.8.8.8')],
    'Network 3': [ipv4('192.168.1.25')],
    WLAN: [ipv4('10.202.202.165')],
  }), '10.202.202.165');
  assert.equal(detectLanIp({ 'Network 3': [ipv4('172.31.10.12')] }), '172.31.10.12');
});

test('LAN detection returns null for virtual, loopback and other non-LAN addresses', () => {
  assert.equal(detectLanIp({
    'VMware Network Adapter VMnet8': [ipv4('192.168.137.1')],
    'vEthernet (WSL)': [ipv4('172.25.80.1')],
    Tailscale: [ipv4('100.106.28.79')],
    Loopback: [ipv4('127.0.0.1', true)],
    Ethernet: [ipv4('127.0.0.2'), ipv4('100.106.28.79'), ipv4('169.254.201.56'), ipv4('172.32.0.1')],
  }), null);
});

test('Desktop status and mobile metadata expose current LAN pairing details', async (t) => {
  let interfaces: ReturnType<typeof os.networkInterfaces> = { WLAN: [ipv4('10.202.202.165')] };
  const networkMock = t.mock.method(os, 'networkInterfaces', () => interfaces);
  syncBuiltinESMExports();
  t.after(() => {
    networkMock.mock.restore();
    syncBuiltinESMExports();
  });
  const { base, auth, port, token } = await startGateway(t);
  const readStatus = async () => {
    const response = await fetch(`${base}/api/desktop/status`);
    assert.equal(response.status, 200);
    return response.json();
  };
  const readMeta = async () => {
    const response = await fetch(`${base}/api/meta`, { headers: auth });
    assert.equal(response.status, 200);
    return response.json();
  };

  const status = await readStatus();
  assert.equal(status.lanIp, '10.202.202.165');
  assert.equal(status.lanPairUrl, `http://10.202.202.165:${port}/?token=${token}`);
  assert.equal(status.lanApkUrl, `http://10.202.202.165:${port}/api/apk?token=${token}`);
  assert.match(status.lanPairQrSvg, /<svg\b/);
  assert.match(status.lanApkQrSvg, /<svg\b/);
  const meta = await readMeta();
  assert.equal(meta.lanIp, status.lanIp);
  assert.equal(meta.allowLanAccess, false);

  const enable = await fetch(`${base}/api/desktop/config`, {
    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ allowLanAccess: true }),
  });
  assert.equal(enable.status, 200);
  assert.equal((await readMeta()).allowLanAccess, true);

  interfaces = { 'VMware Network Adapter VMnet1': [ipv4('192.168.137.1')] };
  const unavailable = await readStatus();
  for (const key of ['lanIp', 'lanPairUrl', 'lanApkUrl', 'lanPairQrSvg', 'lanApkQrSvg']) {
    assert.equal(unavailable[key], null, key);
  }
  assert.equal((await readMeta()).lanIp, null);
});

test('Local desktop status exposes ACP capabilities and live workbench data', async (t) => {
  class DesktopBridge extends MockBridge {
    override getDiscoveredModels(): { id: string; name: string }[] {
      return [{ id: 'sample', name: 'Sample model' }];
    }
    override getDiscoveredThinkingLevels(): string[] { return ['high']; }
    getDiscoveredModes() { return [{ id: 'plan', name: 'Plan' }]; }
    getDefaultModel() { return 'sample'; }
    getDefaultThinkingLevel() { return 'high'; }
    getDefaultMode() { return 'plan'; }
  }
  const { base, store } = await startGateway(t, new DesktopBridge());
  const event = store.addDesktopEvent({ title: 'Build complete', summary: 'Ready to review' });
  const todo = store.addTodo({ text: 'Review the build', sourceEventId: event.id });
  const response = await fetch(`${base}/api/desktop/status`);
  assert.equal(response.status, 200);
  const status = await response.json();
  assert.equal(typeof status.avatarVersion, 'string');
  assert.equal(status.defaultModel, 'sample');
  assert.equal(status.defaultThinkingLevel, 'high');
  assert.equal(status.defaultMode, 'plan');
  assert.deepEqual(status.models, [{ id: 'sample', name: 'Sample model' }]);
  assert.deepEqual(status.thinkingLevels, ['high']);
  assert.deepEqual(status.modes, [{ id: 'plan', name: 'Plan' }]);
  assert.deepEqual(status.desktopEvents, [event]);
  assert.equal(status.unreadDesktopEventCount, 1);
  assert.deepEqual(status.todos, [todo]);
});

test('Local desktop event and To-Do mutations persist and broadcast without a token', async (t) => {
  const { base, store, token } = await startGateway(t);
  const ws = openSocket(t, base, token);
  await once(ws, 'open');
  async function mutate(
    method: string, route: string, expectedStatus: number, messageType: string, body?: object,
  ) {
    const message = nextSocketEvent(ws, messageType);
    const [response, broadcast] = await Promise.all([
      fetch(`${base}/api/desktop/${route}`, {
        method, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body),
      }),
      message,
    ]);
    assert.equal(response.status, expectedStatus);
    const data = await response.json();
    assert.equal(data.ok, true);
    return { data, broadcast };
  }

  const created = await mutate('POST', 'events', 201, 'desktop_event', { title: 'Desktop build' });
  const { event } = created.data;
  assert.equal(event.summary, 'Desktop build');
  assert.deepEqual(created.broadcast, { type: 'desktop_event', event });
  await mutate('POST', 'events/read-all', 200, 'desktop_events_read');
  assert.equal(store.getUnreadDesktopEventCount(), 0);
  assert.equal(store.listDesktopEvents(30)[0]?.read, true);

  const added = await mutate('POST', 'todos', 201, 'todos_updated', { text: 'Review', sourceEventId: event.id });
  const { todo } = added.data;
  assert.equal(todo.sourceEventId, event.id);
  assert.equal(todo.done, false);
  assert.deepEqual(added.broadcast, { type: 'todos_updated', todos: [todo] });
  const updated = await mutate('PATCH', `todos/${todo.id}`, 200, 'todos_updated', { text: 'Reviewed', done: true });
  assert.deepEqual(updated.data.todos, [updated.data.todo]);
  assert.equal(updated.data.todo.text, 'Reviewed');
  assert.equal(updated.data.todo.done, true);
  assert.deepEqual(updated.broadcast, { type: 'todos_updated', todos: updated.data.todos });
  const removed = await mutate('DELETE', `todos/${todo.id}`, 200, 'todos_updated');
  assert.deepEqual(removed.data.todos, []);
  assert.deepEqual(removed.broadcast, { type: 'todos_updated', todos: [] });

  const deleted = await mutate('DELETE', `events/${event.id}`, 200, 'desktop_events_deleted');
  assert.deepEqual(deleted.broadcast, { type: 'desktop_events_deleted', id: event.id });
  assert.deepEqual(store.listDesktopEvents(30), []);
  store.addDesktopEvent({ title: 'Second event', summary: 'Clear this event' });
  await mutate('DELETE', 'events', 200, 'desktop_events_cleared');
  assert.deepEqual(store.listDesktopEvents(30), []);
});

test('Local workbench routes reject non-loopback hosts and cross-site requests', async (t) => {
  const { base } = await startGateway(t);
  for (const [method, route] of [
    ['POST', 'events'], ['POST', 'events/read-all'], ['DELETE', 'events/unknown'], ['DELETE', 'events'],
    ['POST', 'todos'], ['PATCH', 'todos/unknown'], ['DELETE', 'todos/unknown'],
  ]) {
    for (const headers of [{ Host: 'remote.example' }, { 'Sec-Fetch-Site': 'cross-site' }]) {
      const status = await new Promise<number | undefined>((resolve, reject) => {
        const request = httpRequest(`${base}/api/desktop/${route}`, { method, headers }, (response) => {
          response.resume();
          resolve(response.statusCode);
        });
        request.once('error', reject);
        request.end();
      });
      assert.equal(status, 403, `${method} ${route} (${Object.keys(headers)})`);
    }
  }
  for (const route of ['desktop-events', 'todos']) {
    for (const method of ['GET', 'POST', 'DELETE']) {
      assert.equal((await fetch(`${base}/api/${route}`, { method })).status, 401);
    }
  }
});

test('Desktop events are validated, persisted, and broadcast as their state changes', async (t) => {
  const { base, auth, token } = await startGateway(t);
  const url = `${base}/api/desktop-events`;
  const headers = { ...auth, 'Content-Type': 'application/json' };
  const post = (body: object) => fetch(url, { method: 'POST', headers, body: JSON.stringify(body) });

  assert.equal((await fetch(url)).status, 401);
  assert.equal((await fetch(`${url}?token=${encodeURIComponent(token)}`)).status, 401);
  for (const bad of [{}, { summary: false }, { summary: 'x'.repeat(501) },
    { summary: 'Finished', status: 'idle' }, { summary: 'Finished', projectName: 1 }]) {
    assert.equal((await post(bad)).status, 400);
  }

  const ws = openSocket(t, base, token);
  await once(ws, 'open');
  const created = nextSocketEvent(ws, 'desktop_event');
  const response = await post({
    conversationId: 'desktop-session', projectName: 'P'.repeat(90), title: 'T'.repeat(130),
    summary: 'S'.repeat(500), status: 'error',
  });
  assert.equal(response.status, 201);
  const { event } = await response.json();
  assert.match(event.id, /^de_[a-f0-9]{16}$/);
  assert.deepEqual(event, {
    id: event.id, conversationId: 'desktop-session', projectName: 'P'.repeat(80), title: 'T'.repeat(120),
    summary: 'S'.repeat(500), status: 'error', read: false, createdAt: event.createdAt,
  });
  assert.ok(Number.isInteger(event.createdAt));
  assert.deepEqual(await created, { type: 'desktop_event', event });

  const fallback = await post({ title: '  Finished  ', summary: ' ' });
  assert.equal(fallback.status, 201);
  const { event: second } = await fallback.json();
  assert.equal(second.summary, 'Finished');
  assert.equal(second.projectName, 'Antigravity');
  assert.equal(second.status, 'done');
  assert.deepEqual(await (await fetch(url, { headers: auth })).json(), { events: [second, event], unreadCount: 2 });

  const read = nextSocketEvent(ws, 'desktop_events_read');
  assert.deepEqual(await (await fetch(`${url}/read-all`, { method: 'POST', headers: auth })).json(), { ok: true });
  assert.deepEqual(await read, { type: 'desktop_events_read' });
  assert.deepEqual(await (await fetch(url, { headers: auth })).json(), {
    events: [{ ...second, read: true }, { ...event, read: true }], unreadCount: 0,
  });

  const deleted = nextSocketEvent(ws, 'desktop_events_deleted');
  const eventUrl = `${url}/${event.id}`;
  assert.deepEqual(await (await fetch(eventUrl, { method: 'DELETE', headers: auth })).json(), { ok: true });
  assert.deepEqual(await deleted, { type: 'desktop_events_deleted', id: event.id });
  assert.equal((await fetch(eventUrl, { method: 'DELETE', headers: auth })).status, 404);
  assert.deepEqual(await (await fetch(url, { headers: auth })).json(), {
    events: [{ ...second, read: true }], unreadCount: 0,
  });

  const cleared = nextSocketEvent(ws, 'desktop_events_cleared');
  assert.deepEqual(await (await fetch(url, { method: 'DELETE', headers: auth })).json(), { ok: true });
  assert.deepEqual(await cleared, { type: 'desktop_events_cleared' });
  assert.deepEqual(await (await fetch(url, { headers: auth })).json(), { events: [], unreadCount: 0 });
});

test('Desktop event storage clamps summaries and keeps the newest 100 events', (t) => {
  const dir = makeTempDir();
  const store = new ChatStore({ dataDir: dir, defaultCwd: dir });
  t.after(() => {
    store.close();
    rmSync(path.dirname(dir), { recursive: true, force: true, maxRetries: 5 });
  });
  const oldest = store.addDesktopEvent({ summary: 'x'.repeat(501) });
  assert.equal(oldest.summary.length, 500);
  const newest = Array.from({ length: 100 }, (_, index) => store.addDesktopEvent({ summary: String(index) }).id).reverse();
  assert.deepEqual(store.listDesktopEvents(101).map(({ id }) => id), newest);
  assert.equal(store.getUnreadDesktopEventCount(), 100);
});

test('To-do notes validate, persist, sort undone first, and broadcast every change', async (t) => {
  const { base, auth, token, store } = await startGateway(t);
  const url = `${base}/api/todos`;
  const headers = { ...auth, 'Content-Type': 'application/json' };
  const requestTodo = (method: string, body: object, id?: string) => fetch(id ? `${url}/${id}` : url, {
    method, headers, body: JSON.stringify(body),
  });
  const source = store.addDesktopEvent({ summary: 'Desktop task' });
  assert.equal((await fetch(url)).status, 401);
  for (const bad of [{}, { text: ' ' }, { text: 'x'.repeat(501) }, { text: 'Valid', sourceEventId: false }]) {
    assert.equal((await requestTodo('POST', bad)).status, 400);
  }

  const ws = openSocket(t, base, token);
  await once(ws, 'open');
  const firstUpdate = nextSocketEvent(ws, 'todos_updated');
  const response = await requestTodo('POST', { text: '  Follow up  ', sourceEventId: source.id });
  assert.equal(response.status, 201);
  const { todo: first, todos: initial } = await response.json();
  assert.match(first.id, /^todo_[a-f0-9]{16}$/);
  assert.equal(first.text, 'Follow up');
  assert.equal(first.sourceEventId, source.id);
  assert.equal(first.done, false);
  assert.equal(first.createdAt, first.updatedAt);
  assert.deepEqual(initial, [first]);
  assert.deepEqual(await firstUpdate, { type: 'todos_updated', todos: initial });

  const secondUpdate = nextSocketEvent(ws, 'todos_updated');
  const secondResponse = await requestTodo('POST', { text: 'Another task' });
  assert.equal(secondResponse.status, 201);
  const { todo: second, todos: both } = await secondResponse.json();
  assert.deepEqual(both, [second, first]);
  assert.deepEqual(await secondUpdate, { type: 'todos_updated', todos: both });
  for (const bad of [{ text: '' }, { text: 'x'.repeat(501) }, { done: 'true' }]) {
    assert.equal((await requestTodo('PATCH', bad, second.id)).status, 400);
  }
  assert.equal((await requestTodo('PATCH', { done: true }, 'missing')).status, 404);

  const finishedUpdate = nextSocketEvent(ws, 'todos_updated');
  const patchResponse = await requestTodo('PATCH', { text: '  Edited  ', done: true }, second.id);
  assert.equal(patchResponse.status, 200);
  const { todo: finished, todos: sorted } = await patchResponse.json();
  assert.deepEqual(finished, { ...second, text: 'Edited', done: true, updatedAt: finished.updatedAt });
  assert.ok(finished.updatedAt > second.updatedAt);
  assert.deepEqual(sorted, [first, finished]);
  assert.deepEqual(await finishedUpdate, { type: 'todos_updated', todos: sorted });
  assert.deepEqual(await (await fetch(url, { headers: auth })).json(), { todos: sorted });

  const removedUpdate = nextSocketEvent(ws, 'todos_updated');
  const todoUrl = `${url}/${first.id}`;
  assert.deepEqual(await (await fetch(todoUrl, { method: 'DELETE', headers: auth })).json(), { ok: true, todos: [finished] });
  assert.deepEqual(await removedUpdate, { type: 'todos_updated', todos: [finished] });
  assert.equal((await fetch(todoUrl, { method: 'DELETE', headers: auth })).status, 404);
  assert.deepEqual(await (await fetch(url, { headers: auth })).json(), { todos: [finished] });
});

test('Antigravity Stop hook posts a clean desktop event and skips ACP transcripts', async (t) => {
  const { base, auth, dir, token, port } = await startGateway(t);
  const configPath = path.join(dir, 'config.json');
  writeFileSync(configPath, JSON.stringify({ token, port }));
  const transcriptPath = path.join(dir, 'transcript.jsonl');
  const transcript = [
    JSON.stringify({ type: 'PLANNER_RESPONSE', content: 'Old result' }),
    JSON.stringify({ type: 'TOOL_RESULT', content: 'x'.repeat(65536) }),
    JSON.stringify({ type: 'PLANNER_RESPONSE', content: '### **Fixed** [notes](file:///C:/notes.md)\n```js\ninternal code\n```\n[Docs](https://example.com) *successfully* [表情: 开心]' }),
    JSON.stringify({ type: 'PLANNER_RESPONSE', content: '  ' }),
    '{',
  ].join('\n');
  writeFileSync(transcriptPath, transcript);
  const acpDir = path.join(dir, 'Antigravity-CLI');
  mkdirSync(acpDir);
  const acpTranscript = path.join(acpDir, 'transcript.jsonl');
  writeFileSync(acpTranscript, transcript);

  const script = fileURLToPath(new URL('../../scripts/notify-completion.mjs', import.meta.url));
  const payload = {
    conversationId: 'desktop-123', workspacePaths: ['', 'C:\\projects\\Example\\'], cwd: dir,
    lastUserInput: '  **Fix**\nnotes  ', terminationReason: 'COMPLETED', fullyIdle: true, continuationActive: false,
  };
  async function runHook(overrides: object) {
    const child = spawn(process.execPath, [script], {
      env: { ...process.env, FLOATNEKO_CONFIG_PATH: configPath }, windowsHide: true,
    });
    let stdout = '';
    let stderr = '';
    child.stdout.setEncoding('utf8').on('data', (chunk: string) => { stdout += chunk; });
    child.stderr.setEncoding('utf8').on('data', (chunk: string) => { stderr += chunk; });
    child.stdin.end(JSON.stringify({ ...payload, transcriptPath, ...overrides }));
    const [code] = await once(child, 'close');
    assert.equal(code, 0);
    assert.ok(stdout.trim() === '{}', 'Hook stdout should contain only an empty JSON object');
    assert.ok(stderr === '', 'Hook stderr should be empty');
  }

  await runHook({});
  const eventsUrl = `${base}/api/desktop-events`;
  const posted = await (await fetch(eventsUrl, { headers: auth })).json();
  assert.equal(posted.unreadCount, 1);
  assert.equal(posted.events.length, 1);
  const [event] = posted.events;
  assert.deepEqual(event, {
    id: event.id, conversationId: 'desktop-123', projectName: 'Example', title: 'Fix notes',
    summary: 'Fixed notes [code] Docs successfully', status: 'done', read: false, createdAt: event.createdAt,
  });

  for (const overrides of [{ transcriptPath: acpTranscript }, { continuationActive: true },
    { terminationReason: 'USER_CANCELED' }, { fullyIdle: false }]) {
    await runHook(overrides);
  }
  assert.deepEqual(await (await fetch(eventsUrl, { headers: auth })).json(), posted);

  await runHook({ transcriptPath: path.join(dir, 'missing.jsonl'), fullyIdle: false,
    terminationReason: 'ERROR', error: { message: '**Unable** to finish' } });
  const failed = await (await fetch(eventsUrl, { headers: auth })).json();
  assert.equal(failed.unreadCount, 2);
  assert.equal(failed.events[0].status, 'error');
  assert.equal(failed.events[0].summary, 'Unable to finish');
});

test('Persona Extension API injects botName, avatar, stickers, systemPrompt and broadcasts live updates', async (t) => {
  const bridge = new MockBridge();
  const { base, auth, token, dir } = await startGateway(t, bridge);
  const stickersDir = path.join(dir, 'custom-stickers');
  mkdirSync(stickersDir);
  writeFileSync(path.join(stickersDir, '01-happy.png'), PNG_1PX);

  const ws = new WebSocket(`${base.replace('http:', 'ws:')}/ws?token=${token}`);
  t.after(() => ws.terminate());
  await once(ws, 'open');

  const personaEvent = new Promise<{ type: string; botName: string; provider: string | null; hasStickers: boolean }>((resolve) => {
    ws.on('message', (raw) => {
      const ev = JSON.parse(raw.toString()) as { type: string; botName: string; provider: string | null; hasStickers: boolean };
      if (ev.type === 'persona_updated') resolve(ev);
    });
  });

  // External plugin registers persona + base64 avatar + stickers
  const reg = await fetch(`${base}/api/extensions/persona`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      provider: 'sample-soul-plugin',
      botName: 'StarCat',
      avatarBase64: PNG_1PX.toString('base64'),
      avatarMime: 'image/png',
      stickersDir,
      systemPrompt: 'Speak concisely as StarCat.',
    }),
  });
  assert.equal(reg.status, 200);
  const broadcast = await personaEvent;
  assert.equal(broadcast.botName, 'StarCat');
  assert.equal(broadcast.provider, 'sample-soul-plugin');
  assert.equal(broadcast.hasStickers, true);

  const meta = await (await fetch(`${base}/api/meta`, { headers: auth })).json() as {
    botName: string; personaProvider: string; avatarVersion: string;
  };
  assert.equal(meta.botName, 'StarCat');
  assert.equal(meta.personaProvider, 'sample-soul-plugin');
  assert.ok(meta.avatarVersion.length > 0);

  const stickers = await (await fetch(`${base}/api/stickers`)).json() as { stickers: Array<{ name: string }> };
  assert.deepEqual(stickers.stickers.map((s) => s.name), ['happy']);

  // Verify injected systemPrompt reaches bridge
  const idle = new Promise<void>((resolve) => {
    ws.on('message', (raw) => {
      const ev = JSON.parse(raw.toString()) as { type: string; state?: string };
      if (ev.type === 'status' && ev.state === 'idle') resolve();
    });
  });
  ws.send(JSON.stringify({ type: 'send', chatId: 'default', text: 'hi', clientMsgId: 'm1' }));
  await idle;
  assert.equal(bridge.lastPrompt?.systemPrompt, 'Speak concisely as StarCat.');

  // Pause persona without deleting saved config -> falls back to native FloatNeko
  const paused = await fetch(`${base}/api/extensions/persona`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ enabled: false }),
  });
  assert.equal(paused.status, 200);
  const metaPaused = await (await fetch(`${base}/api/meta`, { headers: auth })).json() as {
    botName: string; personaProvider: string | null;
  };
  assert.equal(metaPaused.botName, 'FloatNeko');
  assert.equal(metaPaused.personaProvider, null);

  // Re-enable persona -> immediately restores StarCat
  const resumed = await fetch(`${base}/api/extensions/persona`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ enabled: true }),
  });
  assert.equal(resumed.status, 200);
  const metaResumed = await (await fetch(`${base}/api/meta`, { headers: auth })).json() as {
    botName: string; personaProvider: string | null;
  };
  assert.equal(metaResumed.botName, 'StarCat');
  assert.equal(metaResumed.personaProvider, 'sample-soul-plugin');

  // Desktop chat management: switch cwd to another directory and verify persistence
  const altDir = path.join(dir, 'alt-workspace');
  mkdirSync(altDir);
  const patchChat = await fetch(`${base}/api/desktop/chats/default`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ cwd: altDir }),
  });
  assert.equal(patchChat.status, 200);
  const patched = await patchChat.json() as { chat: { cwd: string } };
  assert.equal(patched.chat.cwd, altDir);

  // Clear persona restores FloatNeko default
  const cleared = await fetch(`${base}/api/extensions/persona`, { method: 'DELETE' });
  assert.equal(cleared.status, 200);
  const metaAfter = await (await fetch(`${base}/api/meta`, { headers: auth })).json() as {
    botName: string; personaProvider: string | null;
  };
  assert.equal(metaAfter.botName, 'FloatNeko');
  assert.equal(metaAfter.personaProvider, null);
});

test('Uploads (GIF + raw file), push-file, and casual formatter work end-to-end', async (t) => {
  const { base, auth, dir } = await startGateway(t);
  const gifBytes = Buffer.from('R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7', 'base64');
  const gifRes = await fetch(`${base}/api/upload-raw`, {
    method: 'POST',
    headers: { ...auth, 'Content-Type': 'application/octet-stream', 'X-File-Name': encodeURIComponent('cat.gif') },
    body: gifBytes,
  });
  assert.equal(gifRes.status, 200);
  const gifMeta = await gifRes.json() as { mimeType: string; isImage: boolean };
  assert.equal(gifMeta.mimeType, 'image/gif');
  assert.equal(gifMeta.isImage, true);

  const sample = path.join(dir, 'demo.txt');
  writeFileSync(sample, 'hello floatneko', 'utf8');
  const push = await fetch(`${base}/api/desktop/push-file`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ localPath: sample, text: 'Sent from PC' }),
  });
  assert.equal(push.status, 200);
  const pushed = await push.json() as { ok: boolean; messages: ChatMessage[] };
  assert.equal(pushed.messages.length, 1);
  assert.equal(pushed.messages[0].text, 'Sent from PC');
  assert.equal(pushed.messages[0].attachmentName, 'demo.txt');

  assert.equal(stripTrailingPeriod('你好。'), '你好');
  assert.deepEqual(splitCasualSegments('第一句。第二句！'), ['第一句', '第二句！']);
  assert.ok(findLiveSplitPoint('第一句已经够长了。第二句'));
  assert.deepEqual(splitStickerTailForStream('晚安\n[表情: 开心]'), { visible: '晚安', sticker: '[表情: 开心]', filePaths: [] });
  assert.deepEqual(extractFileTags('完成\n[文件: /tmp/a.pdf]\n```\n[文件: /ignored]\n```'), {
    cleanText: '完成\n\n```\n[文件: /ignored]\n```',
    filePaths: ['/tmp/a.pdf'],
  });
});

test('An outbound non-image file attaches to the assistant reply', async (t) => {
  for (const segmented of [false, true]) {
    await t.test(`segmented=${segmented}`, async (t) => {
      let reply: string;
      const bridge = new MockBridge();
      bridge.sendPrompt = async (req) => { req.callbacks.onDelta(reply); };
      const { base, token, dir, store } = await startGateway(t, bridge);
      const reportPath = path.join(dir, 'report.txt');
      writeFileSync(reportPath, 'Report contents', 'utf8');
      reply = `这里是报告\n[文件: ${reportPath}]`;
      const ws = openSocket(t, base, token);
      await once(ws, 'open');
      const completed: ChatMessage[] = [];
      ws.on('message', (raw) => {
        const event = JSON.parse(raw.toString()) as { type: string; message: ChatMessage };
        if (event.type === 'assistant_done') completed.push(event.message);
      });
      ws.send(JSON.stringify({
        type: 'send', chatId: 'default', text: 'Send the report', clientMsgId: 'report', segmented,
      }));
      for await (const [raw] of on(ws, 'message', { signal: AbortSignal.timeout(3000) })) {
        const event = JSON.parse(raw.toString()) as { type: string; state?: string };
        if (event.type === 'status' && event.state === 'idle') break;
      }

      const replies = store.listMessages('default').filter((message) => message.role === 'assistant');
      assert.equal(replies.length, 1);
      assert.equal(replies[0].text, '这里是报告');
      assert.equal(replies[0].attachmentName, 'report.txt');
      assert.equal(completed.length, 2);
      assert.equal(completed[0].id, replies[0].id);
      assert.equal(completed[1].id, replies[0].id);
      assert.equal(completed[1].attachmentName, 'report.txt');
    });
  }
});

test('Security hardening blocks cross-origin desktop access, SSRF, sensitive file exfil, and non-image avatars', async (t) => {
  const { base, auth, dir, port } = await startGateway(t);

  // 1. Cross-origin browser request must NOT receive ACAO and must be blocked on /api/desktop/*
  const evilStatus = await fetch(`${base}/api/desktop/status`, {
    headers: { Origin: 'https://evil.example' },
  });
  assert.equal(evilStatus.status, 403);
  assert.equal(evilStatus.headers.get('access-control-allow-origin'), null);

  const crossSite = await fetch(`${base}/api/desktop/status`, {
    headers: { 'Sec-Fetch-Site': 'cross-site' },
  });
  assert.equal(crossSite.status, 403);

  const health = await fetch(`${base}/api/health`);
  assert.equal(health.status, 200);
  assert.deepEqual(await health.json(), { ok: true, service: 'floatneko', port });

  // 3. SSRF to loopback and Tailscale CGNAT must be rejected
  const ssrfLoopback = await fetch(`${base}/api/chats/default/push-file`, {
    method: 'POST',
    headers: { ...auth, 'Content-Type': 'application/json' },
    body: JSON.stringify({ url: `${base}/api/desktop/status` }),
  });
  assert.equal(ssrfLoopback.status, 403);

  const ssrfTailscale = await fetch(`${base}/api/chats/default/push-file`, {
    method: 'POST',
    headers: { ...auth, 'Content-Type': 'application/json' },
    body: JSON.stringify({ url: 'http://100.64.0.1:8787/api/health' }),
  });
  assert.equal(ssrfTailscale.status, 403);

  // 4. Gateway own config.json must be blocked from outbound file push
  const secretConfig = path.join(dir, 'config.json');
  writeFileSync(secretConfig, JSON.stringify({ token: 'secret' }), 'utf8');
  const exfilConfig = await fetch(`${base}/api/chats/default/push-file`, {
    method: 'POST',
    headers: { ...auth, 'Content-Type': 'application/json' },
    body: JSON.stringify({ localPath: secretConfig }),
  });
  assert.equal(exfilConfig.status, 403);

  // 5. Non-image file passed as persona avatarPath must be rejected with 415
  const fakeImg = path.join(dir, 'not-an-image.txt');
  writeFileSync(fakeImg, 'plain text secret', 'utf8');
  const badAvatar = await fetch(`${base}/api/extensions/persona`, {
    method: 'POST',
    headers: { ...auth, 'Content-Type': 'application/json' },
    body: JSON.stringify({ avatarPath: fakeImg }),
  });
  assert.equal(badAvatar.status, 415);
});

test('Client addresses distinguish loopback, Tailscale, private LAN, and public networks', () => {
  for (const address of ['127.0.0.1', '::1', '::ffff:127.0.0.1', '100.64.0.1', '100.127.255.254', 'fd7a:115c:a1e0::1']) {
    assert.equal(isAllowedClientAddress(address, false), true, address);
    assert.equal(isAllowedClientAddress(address, true), true, address);
  }
  for (const address of ['192.168.1.20', '10.0.0.5', '172.16.0.5']) {
    assert.equal(isAllowedClientAddress(address, false), false, address);
    assert.equal(isAllowedClientAddress(address, true), true, address);
  }
  assert.equal(isAllowedClientAddress('8.8.8.8', false), false);
  assert.equal(isAllowedClientAddress('8.8.8.8', true), false);
});

test('Desktop token rotation closes active WebSockets and immediately accepts only the new token', async (t) => {
  const { base, token } = await startGateway(t);
  const ws = openSocket(t, base, token);
  await once(ws, 'open');
  const closed = once(ws, 'close', { signal: AbortSignal.timeout(3000) });
  const rotated = await fetch(`${base}/api/desktop/config`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ rotateToken: true }),
  });
  const [code] = await closed;
  assert.equal(rotated.status, 200);
  assert.equal(code, 4001);

  const status = await fetch(`${base}/api/desktop/status`);
  assert.equal(status.status, 200);
  const { token: newToken } = await status.json() as { token: string };
  assert.match(newToken, /^[0-9a-f]{64}$/);
  assert.notEqual(newToken, token);
  await expectSocketRejection(openSocket(t, base, token), 401);
  await once(openSocket(t, base, newToken), 'open');
});

test('WebSocket rejects disallowed origins and accepts native clients', async (t) => {
  const { base, token } = await startGateway(t);
  await expectSocketRejection(openSocket(t, base, token, 'https://evil.example'), 403);
  await once(openSocket(t, base, token), 'open');
});

test('HTTP and WebSocket share an auth failure limit and successful auth resets the count', async (t) => {
  const { base, auth, token } = await startGateway(t, new MockBridge(), 2);
  const metaStatus = async (headers?: HeadersInit) => {
    const response = await fetch(`${base}/api/meta`, { headers });
    await response.arrayBuffer();
    return response.status;
  };
  const badSocket = () => openSocket(t, base, 'wrong');

  assert.equal(await metaStatus(), 401);
  assert.equal(await metaStatus(auth), 200);
  await expectSocketRejection(badSocket(), 401);
  await once(openSocket(t, base, token), 'open');

  assert.equal(await metaStatus(), 401);
  await expectSocketRejection(badSocket(), 401);
  assert.equal(await metaStatus(), 429);
  await expectSocketRejection(badSocket(), 429);
});

test('Remote uploads abort oversized chunked responses and release their concurrency slot', { timeout: 5000 }, async (t) => {
  const dir = makeTempDir();
  const uploads = new UploadStore(dir, {
    maxRemoteBytes: 8, maxConcurrentRemote: 1, allowPrivateRemoteForTest: true,
  });
  const server = createServer((request, response) => {
    if (request.url === '/small.txt') response.end('ok');
    else server.emit('chunkedResponse', response);
  });
  t.after(async () => {
    server.closeAllConnections();
    await new Promise<void>((resolve) => server.close(() => resolve()));
    rmSync(path.dirname(dir), { recursive: true, force: true });
  });
  server.listen(0, '127.0.0.1');
  await once(server, 'listening');
  const address = server.address();
  assert.ok(address && typeof address === 'object');
  const base = `http://127.0.0.1:${address.port}`;

  const chunkedResponse = once(server, 'chunkedResponse', { signal: AbortSignal.timeout(3000) });
  const oversized = uploads.importFromUrl(`${base}/large.txt`);
  const overflow = assert.rejects(oversized, (error) => error instanceof GatewayError && error.status === 413);
  const [response] = await chunkedResponse;
  const disconnected = once(response, 'close', { signal: AbortSignal.timeout(3000) });
  response.setHeader('Transfer-Encoding', 'chunked');
  response.write('12345');
  assert.equal(response.hasHeader('Content-Length'), false);
  await assert.rejects(uploads.importFromUrl(`${base}/small.txt`),
    (error) => error instanceof GatewayError && error.status === 429);
  response.write('67890');
  // Leave the response open to prove the client aborts without waiting for the remaining body.
  await Promise.all([overflow, disconnected]);
  assert.equal(response.writableEnded, false);
  assert.equal((await uploads.importFromUrl(`${base}/small.txt`)).sizeBytes, 2);
});

test('Remote uploads pin addresses per redirect, preserve Host, and reject mixed DNS results', { timeout: 5000 }, async (t) => {
  const dir = makeTempDir();
  const hosts: Array<string | undefined> = [];
  const server = createServer((request, response) => {
    hosts.push(request.headers.host);
    if (request.url === '/start') response.writeHead(302, { Location: `http://second.example:${port}/file.txt` }).end();
    else response.end('ok');
  });
  t.after(async () => {
    server.closeAllConnections();
    await new Promise<void>((resolve) => server.close(() => resolve()));
    rmSync(path.dirname(dir), { recursive: true, force: true });
  });
  server.listen(0, '127.0.0.1');
  await once(server, 'listening');
  const address = server.address();
  assert.ok(address && typeof address === 'object');
  const { port } = address;

  const lookups: string[] = [];
  const pinned = new UploadStore(dir, {
    allowPrivateRemoteForTest: true,
    remoteLookup: async (host, options) => {
      assert.equal(options.all, true);
      lookups.push(host);
      return [{ address: '127.0.0.1', family: 4 }];
    },
  });
  assert.equal((await pinned.importFromUrl(`http://first.example:${port}/start`)).sizeBytes, 2);
  assert.deepEqual(lookups, ['first.example', 'second.example']);
  assert.deepEqual(hosts, [`first.example:${port}`, `second.example:${port}`]);

  const mixed = new UploadStore(dir, {
    remoteLookup: async () => [{ address: '8.8.8.8', family: 4 }, { address: '127.0.0.1', family: 4 }],
  });
  await assert.rejects(mixed.importFromUrl(`http://first.example:${port}/start`),
    (error) => error instanceof GatewayError && error.status === 403);
  assert.equal(hosts.length, 2);
});

test('An external persona.json write broadcasts persona_updated', async (t) => {
  const { base, token, dir } = await startGateway(t);
  const ws = openSocket(t, base, token);
  await once(ws, 'open');
  const updated = nextSocketEvent(ws, 'persona_updated');
  writeFileSync(path.join(dir, 'persona.json'), JSON.stringify({ provider: 'external-editor', botName: 'MoonCat' }));
  const event = await updated;
  assert.equal(event.provider, 'external-editor');
  assert.equal(event.botName, 'MoonCat');
});

const permissionModes = [
  { id: 'ask', name: 'Ask', description: 'Ask before acting' },
  { id: 'plan', name: 'Plan', description: 'Plan without making changes' },
];

test('Opening a pre-mode chat database adds a nullable mode and preserves existing chats', (t) => {
  const dir = makeTempDir();
  t.after(() => rmSync(path.dirname(dir), { recursive: true, force: true }));
  const config = { dataDir: dir, defaultCwd: dir };
  const initialStore = new ChatStore(config);
  initialStore.setAcpSessionId('default', 'existing-session');
  initialStore.close();
  const db = new DatabaseSync(path.join(dir, 'chat.db'));
  try {
    db.exec('ALTER TABLE chats DROP COLUMN mode');
  } finally {
    db.close();
  }

  const migrated = new ChatStore(config);
  try {
    assert.equal(migrated.getChat('default')?.mode, null);
    assert.equal(migrated.getChat('default')?.acpSessionId, 'existing-session');
    assert.equal(migrated.createChat({ cwd: dir, mode: 'plan' }).mode, 'plan');
  } finally {
    migrated.close();
  }
});

test('Chat mode persists, preserves the ACP session, and is forwarded with the prompt', async (t) => {
  class ModeBridge extends MockBridge {
    getDefaultMode() { return 'ask'; }
    getDiscoveredModes() { return permissionModes; }
  }
  const bridge = new ModeBridge();
  const { base, auth, token, dir, store } = await startGateway(t, bridge);
  store.setAcpSessionId('default', 'saved-session');
  const meta = await (await fetch(`${base}/api/meta`, { headers: auth })).json();
  assert.equal(meta.defaultMode, 'ask');
  assert.deepEqual(meta.modes, permissionModes);

  const patchMode = (mode: string | null) => fetch(`${base}/api/chats/default`, {
    method: 'PATCH', headers: { ...auth, 'Content-Type': 'application/json' }, body: JSON.stringify({ mode }),
  });
  const updated = await patchMode('plan');
  assert.equal(updated.status, 200);
  const { chat } = await updated.json();
  assert.equal(chat.mode, 'plan');
  assert.equal(chat.acpSessionId, 'saved-session');
  const reopened = new ChatStore({ dataDir: dir, defaultCwd: dir });
  try {
    assert.equal(reopened.getChat('default')?.mode, 'plan');
  } finally {
    reopened.close();
  }

  const ws = openSocket(t, base, token);
  await once(ws, 'open');
  const done = nextSocketEvent(ws, 'assistant_done');
  ws.send(JSON.stringify({ type: 'send', chatId: 'default', text: 'Plan the change' }));
  await done;
  assert.equal(bridge.lastPrompt?.mode, 'plan');
  assert.equal(bridge.lastPrompt?.acpSessionId, 'saved-session');

  const cleared = await patchMode(null);
  assert.equal(cleared.status, 200);
  assert.equal((await cleared.json()).chat.mode, null);
  assert.equal(store.getChat('default')?.acpSessionId, 'mock-session');
});

for (const modeSource of ['config option', 'session modes']) {
  test(`ACP switches permission mode via ${modeSource} and sends clean tool details over WebSocket`, async (t) => {
    const bridge = new AcpAgentBridge({
      agyPath: 'mock-agy', proxyUrl: '', autoApproveSafe: false, autoApproveAll: false, allowOutboundFiles: false,
    });
    const sessionMethods = methods.agent.session;
    const clientMethods = methods.client.session;
    const toolInputs = [
      { name: ' \u001b[32mrun_command\u001b[0m ', rawInput: { Path: '/workspace', CommandLine: '  npm test  ' }, detail: 'npm test' },
      { name: 'write_file', rawInput: { Content: 'file contents', Path: '  /workspace/output.txt  ' }, detail: '/workspace/output.txt' },
      { name: 'edit_file', rawInput: { Content: 'a'.repeat(400) }, detail: '{"Content":"' + 'a'.repeat(288) },
    ];
    const modeOption = (currentValue: string): SessionConfigOption => ({
      type: 'select', id: 'M-o-d-e', name: 'Permission mode', currentValue,
      options: permissionModes.map(({ id: value, ...mode }) => ({ value, ...mode })),
    });
    const changes: Array<{ method: string; mode: string }> = [];
    const fakeAgent = agent()
      .onRequest(sessionMethods.new, () => ({
        sessionId: 'test-session',
        ...(modeSource === 'config option'
          ? { configOptions: [modeOption('ask')], modes: { currentModeId: 'other', availableModes: [] } }
          : { modes: { currentModeId: 'ask', availableModes: permissionModes } }),
      }))
      .onRequest(sessionMethods.setConfigOption, ({ method, params }) => {
        assert.equal(params.configId, 'M-o-d-e');
        changes.push({ method, mode: params.value });
        return { configOptions: [modeOption(params.value)] };
      })
      .onRequest(sessionMethods.setMode, ({ method, params }) => { changes.push({ method, mode: params.modeId }); })
      .onRequest(sessionMethods.prompt, async ({ client, params: { sessionId } }) => {
        if (changes.length === 1) {
          for (const [index, { name, rawInput }] of toolInputs.entries()) {
            const result = await client.request(clientMethods.requestPermission, {
              sessionId,
              toolCall: { toolCallId: `tool-${index}`, name, rawInput },
              options: [{ optionId: 'deny', name: 'Deny', kind: 'reject_once' }],
            });
            assert.deepEqual(result.outcome, { outcome: 'selected', optionId: 'deny' });
          }
        }
        await client.notify(clientMethods.update, {
          sessionId, update: { sessionUpdate: 'agent_message_chunk', content: { type: 'text', text: 'Done' } },
        });
        return { stopReason: 'end_turn' };
      });
    const connection = client()
      .onRequest(clientMethods.requestPermission, ({ params, signal }) => bridge['requestPermission'](state, params, signal))
      .onNotification(clientMethods.update, ({ params }) => bridge['handleUpdate'](state, params))
      .connect(fakeAgent);
    const state: NonNullable<(typeof bridge)['process']> = {
      connection, capabilities: {}, closed: connection.closed, stderr: '', sessions: new Map(), promptedSessions: new Map(),
    };
    bridge['process'] = state;

    const { base, auth, token, dir, store } = await startGateway(t, bridge);
    await bridge.warmup(dir);
    const meta = await (await fetch(`${base}/api/meta`, { headers: auth })).json();
    assert.deepEqual(meta.modes, permissionModes);
    assert.equal(meta.defaultMode, 'ask');

    store.updateChat('default', { mode: 'plan' });
    const ws = openSocket(t, base, token);
    await once(ws, 'open');
    const done = nextSocketEvent(ws, 'assistant_done');
    let requested = nextSocketEvent(ws, 'permission_request');
    ws.send(JSON.stringify({ type: 'send', chatId: 'default', text: 'Check permissions' }));
    for (const [index, { name, detail }] of toolInputs.entries()) {
      const event = await requested;
      assert.equal(event.toolName, index === 0 ? 'run_command' : name);
      assert.equal(event.detail, detail);
      if (index + 1 < toolInputs.length) requested = nextSocketEvent(ws, 'permission_request');
      ws.send(JSON.stringify({ type: 'permission_response', requestId: event.requestId, optionId: 'deny' }));
    }
    await done;
    const method = modeSource === 'config option' ? sessionMethods.setConfigOption : sessionMethods.setMode;
    assert.deepEqual(changes, [{ method, mode: 'plan' }]);

    store.updateChat('default', { mode: null });
    const resetDone = nextSocketEvent(ws, 'assistant_done');
    ws.send(JSON.stringify({ type: 'send', chatId: 'default', text: 'Use default permissions' }));
    await resetDone;
    assert.deepEqual(changes, [{ method, mode: 'plan' }, { method, mode: 'ask' }]);
  });
}

test('Fetch requires manual approval by default and permission details and resolution travel over WebSocket', async (t) => {
  assert.deepEqual([...SAFE_AUTO_APPROVE_TOOLS], ['read', 'search', 'think']);
  assert.equal(SAFE_AUTO_APPROVE_TOOLS.has('fetch'), false);
  const permission: PermissionRequest = {
    chatId: 'default', requestId: 'fetch-permission', title: 'Fetch URL', kind: 'fetch',
    detail: 'https://example.com/data', locations: ['file:///workspace/data.json'], timeoutMs: 120_000,
    options: [{ optionId: 'allow', name: 'Allow once', kind: 'allow_once' }],
  };
  class PermissionBridge extends MockBridge {
    private finish?: () => void;

    override async sendPrompt(req: PromptRequest) {
      await new Promise<void>((resolve) => {
        this.finish = resolve;
        req.callbacks.onPermissionRequest(permission);
      });
      req.callbacks.onPermissionResolved?.(permission.requestId);
      await super.sendPrompt(req);
    }

    override respondPermission(requestId?: string, optionId?: string) {
      if (!this.finish || requestId !== permission.requestId || optionId !== 'allow') return false;
      this.finish();
      this.finish = undefined;
      return true;
    }

    override async dispose() { this.finish?.(); }
  }

  const { base, token } = await startGateway(t, new PermissionBridge());
  const ws = openSocket(t, base, token);
  await once(ws, 'open');
  const requested = nextSocketEvent(ws, 'permission_request');
  ws.send(JSON.stringify({ type: 'send', chatId: 'default', text: 'Fetch data', clientMsgId: 'permission-test' }));
  assert.deepEqual(await requested, { type: 'permission_request', ...permission });

  const resolved = nextSocketEvent(ws, 'permission_resolved');
  ws.send(JSON.stringify({ type: 'permission_response', requestId: permission.requestId, optionId: 'allow' }));
  assert.deepEqual(await resolved, { type: 'permission_resolved', requestId: permission.requestId, chatId: 'default' });
});
