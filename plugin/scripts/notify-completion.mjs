import { promises as fs } from 'node:fs';
import { request } from 'node:http';
import { homedir } from 'node:os';
import { join, posix } from 'node:path';

function cleanText(value, limit) {
  return value
    .replace(/(`{3,}|~{3,})[\s\S]*?(?:\1|$)/g, '[code]')
    .replace(/\[([^\]]+)\]\((?:file:\/\/\/|https?:\/\/)[^\r\n]*?\)/gi, '$1')
    .replace(/^\s{0,3}#{1,6}[ \t]+/gm, '')
    .replace(/[*`]|\[表情:[^\]]*\]/g, '')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, limit);
}

async function readSummary(transcriptPath) {
  if (!transcriptPath) return '';
  try {
    const file = await fs.open(transcriptPath, 'r');
    try {
      const stats = await file.stat();
      if (!stats.isFile() || stats.size === 0) return '';
      const { size } = stats;
      const tail = Buffer.alloc(Math.min(size, 65536));
      const { bytesRead } = await file.read(tail, 0, tail.length, size - tail.length);
      const lines = tail.toString('utf8', 0, bytesRead).split(/\r?\n/);
      for (const line of lines.reverse()) {
        try {
          const record = JSON.parse(line);
          if (record?.type === 'PLANNER_RESPONSE' && typeof record.content === 'string' && record.content.trim()) {
            return cleanText(record.content, 220);
          }
        } catch {
          // The bounded tail may begin inside a record, and the final record may still be in progress.
        }
      }
    } finally {
      await file.close();
    }
  } catch {
    // An unavailable transcript leaves the Stop payload as the source of the summary.
  }
  return '';
}

async function readConfig() {
  const { FLOATNEKO_CONFIG_PATH, FLOATNEKO_DATA_DIR } = process.env;
  const candidates = [
    FLOATNEKO_CONFIG_PATH,
    FLOATNEKO_DATA_DIR && join(FLOATNEKO_DATA_DIR, 'config.json'),
    join(homedir(), '.gemini', 'config', 'floatneko', 'config.json'),
  ];
  for (const candidate of candidates) {
    if (!candidate) continue;
    try {
      return JSON.parse(await fs.readFile(candidate, 'utf8'));
    } catch (error) {
      if (error.code !== 'ENOENT' && error.code !== 'ENOTDIR') return null;
    }
  }
  return null;
}

async function main() {
  process.stdin.setEncoding('utf8');
  let input = '';
  for await (const chunk of process.stdin) input += chunk;
  const payload = JSON.parse(input);
  const transcriptPath = typeof payload.transcriptPath === 'string' ? payload.transcriptPath : '';
  const normalizedTranscript = transcriptPath.replace(/\\/g, '/').toLowerCase();
  const errorText = typeof payload.error === 'string' ? payload.error.trim() : '';
  const hasError = payload.terminationReason === 'ERROR' || (typeof payload.error === 'string'
    ? Boolean(errorText)
    : Boolean(payload.error));
  if (`/${normalizedTranscript}`.includes('/antigravity-cli/') || payload.continuationActive === true ||
      payload.terminationReason === 'USER_CANCELED' || (payload.fullyIdle === false && !hasError)) return;

  const config = await readConfig();
  if (typeof config?.token !== 'string' || !config.token.trim()) return;
  const port = Number(config.port ?? 8787);
  if (!Number.isInteger(port) || port < 1 || port > 65535) return;

  const workspace = Array.isArray(payload.workspacePaths)
    ? payload.workspacePaths.find((value) => typeof value === 'string' && value.trim())
    : undefined;
  const cwd = typeof payload.cwd === 'string' ? payload.cwd : '';
  const projectName = posix.basename((workspace || cwd).trim().replace(/\\/g, '/')) || 'Antigravity';
  const lastUserInput = typeof payload.lastUserInput === 'string' ? payload.lastUserInput : '';
  const errorMessage = typeof payload.error?.message === 'string' ? payload.error.message : errorText;
  const summary = await readSummary(transcriptPath) || cleanText(errorMessage, 220) ||
    cleanText(lastUserInput, 220) || 'Desktop task finished';
  const body = JSON.stringify({
    conversationId: typeof payload.conversationId === 'string' ? payload.conversationId : null,
    projectName,
    title: cleanText(lastUserInput, 80),
    summary,
    status: hasError ? 'error' : 'done',
  });
  await new Promise((resolve) => {
    const req = request({
      hostname: '127.0.0.1',
      port,
      path: '/api/desktop-events',
      method: 'POST',
      agent: false,
      timeout: 2000,
      signal: AbortSignal.timeout(2000),
      headers: {
        Authorization: `Bearer ${config.token}`,
        'Content-Type': 'application/json',
        'Content-Length': Buffer.byteLength(body),
      },
    }, (response) => {
      response.destroy();
      resolve();
    });
    req.on('error', resolve);
    req.on('timeout', () => req.destroy());
    req.on('close', resolve);
    req.end(body);
  });
}

function finish() {
  if (finished) return;
  finished = true;
  clearTimeout(deadline);
  process.stdout.once('error', () => process.exit(0));
  process.stdout.write('{}\n', () => process.exit(0));
}

let finished = false;
const deadline = setTimeout(finish, 3500);
void main().then(finish, finish);
