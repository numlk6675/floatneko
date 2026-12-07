import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';
import test from 'node:test';
import { AcpAgentBridge } from '../src/acpBridge.js';
import { resolveAgyPath } from '../src/config.js';

test('agy ACP warms up and streams a reply', { timeout: 120_000 }, async (t) => {
  if (process.env.SKIP_ACP_INTEGRATION === '1') return t.skip('SKIP_ACP_INTEGRATION=1');
  const agyPath = resolveAgyPath('');
  if (!agyPath) return t.skip('agy CLI was not found');

  const bridge = new AcpAgentBridge({
    agyPath, proxyUrl: '', autoApproveSafe: false, autoApproveAll: false, allowOutboundFiles: false,
  });
  t.after(() => bridge.dispose());
  await bridge.warmup(process.cwd());
  assert.equal(bridge.isReady(), true);

  let reply = '';
  await bridge.sendPrompt({
    chatId: randomUUID(), cwd: process.cwd(), text: 'Reply with exactly: OK',
    callbacks: {
      onSessionId() {},
      onStatus() {},
      onDelta(delta) { reply += delta; },
      onPermissionRequest(request) {
        const reject = request.options.find(({ kind }) => kind === 'reject_once' || kind === 'reject_always');
        if (reject) bridge.respondPermission(request.requestId, reject.optionId);
        else throw new Error('Unexpected permission request during ACP reply');
      },
    },
  });
  assert.ok(reply.trim().length > 0, 'agy should stream a non-empty reply');
});
