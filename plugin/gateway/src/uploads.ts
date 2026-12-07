import { randomUUID } from 'node:crypto';
import type { LookupAddress, LookupAllOptions } from 'node:dns';
import { lookup } from 'node:dns/promises';
import { lstatSync, mkdirSync, readdirSync, readFileSync, realpathSync, statSync } from 'node:fs';
import { readFile, rename, rm, writeFile } from 'node:fs/promises';
import { get as httpGet, type IncomingHttpHeaders } from 'node:http';
import { get as httpsGet } from 'node:https';
import { isIP } from 'node:net';
import path from 'node:path';
import { bodyObject, GatewayError, optionalString } from './gatewaySupport.js';

export const maxUploadBytes = 25 * 1024 * 1024;
export const maxOutboundLocalBytes = 50 * 1024 * 1024;
const maxBase64Length = Math.ceil(maxUploadBytes / 3) * 4;
export const uploadJsonLimit = maxBase64Length + 32 * 1024;
const remoteTimeoutMs = 30_000;
type RemoteLookup = (hostname: string, options: LookupAllOptions) => Promise<LookupAddress[]>;

const signature = (data: Buffer, hex: string) =>
  data.length >= hex.length / 2 && data.subarray(0, hex.length / 2).toString('hex') === hex;

const imageFormats = [
  { mime: 'image/png', ext: 'png', matches: (data: Buffer) => signature(data, '89504e470d0a1a0a') },
  { mime: 'image/jpeg', ext: 'jpg', matches: (data: Buffer) => signature(data, 'ffd8ff') },
  { mime: 'image/gif', ext: 'gif', matches: (data: Buffer) => data.length >= 6 && /^GIF8[79]a$/.test(data.toString('ascii', 0, 6)) },
  { mime: 'image/webp', ext: 'webp', matches: (data: Buffer) =>
    data.length >= 12 && data.toString('ascii', 0, 4) === 'RIFF' && data.toString('ascii', 8, 12) === 'WEBP' },
  { mime: 'image/bmp', ext: 'bmp', matches: (data: Buffer) => signature(data, '424d') },
  { mime: 'image/avif', ext: 'avif', matches: (data: Buffer) => data.length >= 12 && /^ftypavi[fs]$/.test(data.toString('ascii', 4, 12)) },
];

const extToMime: Record<string, string> = {
  png: 'image/png',
  jpg: 'image/jpeg',
  jpeg: 'image/jpeg',
  gif: 'image/gif',
  webp: 'image/webp',
  bmp: 'image/bmp',
  avif: 'image/avif',
  pdf: 'application/pdf',
  txt: 'text/plain; charset=utf-8',
  md: 'text/markdown; charset=utf-8',
  json: 'application/json; charset=utf-8',
  csv: 'text/csv; charset=utf-8',
  tsv: 'text/tab-separated-values; charset=utf-8',
  log: 'text/plain; charset=utf-8',
  xml: 'application/xml; charset=utf-8',
  yaml: 'application/yaml; charset=utf-8',
  yml: 'application/yaml; charset=utf-8',
  html: 'text/html; charset=utf-8',
  css: 'text/css; charset=utf-8',
  js: 'text/javascript; charset=utf-8',
  mjs: 'text/javascript; charset=utf-8',
  ts: 'text/typescript; charset=utf-8',
  tsx: 'text/typescript; charset=utf-8',
  py: 'text/x-python; charset=utf-8',
  kt: 'text/x-kotlin; charset=utf-8',
  java: 'text/x-java-source; charset=utf-8',
  zip: 'application/zip',
  gz: 'application/gzip',
  tar: 'application/x-tar',
  '7z': 'application/x-7z-compressed',
  rar: 'application/vnd.rar',
  doc: 'application/msword',
  docx: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
  xls: 'application/vnd.ms-excel',
  xlsx: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
  ppt: 'application/vnd.ms-powerpoint',
  pptx: 'application/vnd.openxmlformats-officedocument.presentationml.presentation',
  mp3: 'audio/mpeg',
  wav: 'audio/wav',
  ogg: 'audio/ogg',
  m4a: 'audio/mp4',
  flac: 'audio/flac',
  mp4: 'video/mp4',
  webm: 'video/webm',
  mov: 'video/quicktime',
  mkv: 'video/x-matroska',
};

const uuidPattern = '[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}';
const uploadIdRegex = new RegExp('^' + uuidPattern + '$');
const uploadNameRegex = new RegExp('^(' + uuidPattern + ')\\.([a-z0-9]{1,12})$');

interface UploadMeta {
  originalName: string;
  mimeType: string;
  sizeBytes: number;
  isImage: boolean;
}

export interface ResolvedUpload {
  id: string;
  originalName: string;
  mimeType: string;
  sizeBytes: number;
  isImage: boolean;
  absolutePath: string;
  url: string;
}

function sanitizeFilename(raw: string | undefined): string {
  const cleaned = (raw ?? 'file.bin')
    .replace(/[\x00-\x1f]/g, '')
    .replace(/^.*[\\/]/, '')
    .replace(/[:*?"<>|]/g, '_')
    .trim();
  if (!cleaned || cleaned === '.' || cleaned === '..') return 'file.bin';
  return cleaned.slice(0, 200);
}

function safeExtFromName(filename: string): string | null {
  const dot = filename.lastIndexOf('.');
  if (dot <= 0 || dot >= filename.length - 1) return null;
  const ext = filename.slice(dot + 1).toLowerCase();
  return /^[a-z0-9]{1,12}$/.test(ext) ? ext : null;
}

function extFromMime(mimeType: string): string | null {
  const base = mimeType.split(';')[0].trim().toLowerCase();
  const img = imageFormats.find((entry) => entry.mime === base);
  if (img) return img.ext;
  for (const [ext, mime] of Object.entries(extToMime)) {
    if (mime.split(';')[0].toLowerCase() === base) return ext;
  }
  return null;
}

function isBlockedIpv4(ip: string): boolean {
  const parts = ip.split('.').map(Number);
  if (parts.length !== 4 || parts.some((n) => !Number.isInteger(n) || n < 0 || n > 255)) return true;
  const [a, b] = parts;
  if (a === 0 || a === 10 || a === 127) return true;
  if (a === 100 && b >= 64 && b <= 127) return true; // CGNAT / Tailscale
  if (a === 169 && b === 254) return true; // Link-local / cloud metadata
  if (a === 172 && b >= 16 && b <= 31) return true;
  if (a === 192 && b === 168) return true;
  if (a === 192 && b === 0) return true;
  if (a === 198 && (b === 18 || b === 19)) return true;
  if (a >= 224) return true; // Multicast & reserved
  return false;
}

function isBlockedIp(rawIp: string): boolean {
  let ip = rawIp.trim().toLowerCase().replace(/^\[|\]$/g, '').split('%')[0];
  const version = isIP(ip);
  if (version === 4) return isBlockedIpv4(ip);
  if (version === 6) {
    ip = new URL(`http://[${ip}]`).hostname.slice(1, -1);
    if (ip === '::' || ip === '::1') return true;
    if (ip.startsWith('::ffff:')) {
      const [high, low] = ip.slice(7).split(':').map((part) => Number.parseInt(part, 16));
      return isBlockedIpv4([high >> 8, high & 255, low >> 8, low & 255].join('.'));
    }
    const firstHextet = Number.parseInt(ip.split(':')[0] || '0', 16);
    if (!Number.isNaN(firstHextet)) {
      if ((firstHextet & 0xfe00) === 0xfc00) return true; // fc00::/7 ULA
      if ((firstHextet & 0xffc0) === 0xfe80) return true; // fe80::/10 link-local
      if ((firstHextet & 0xff00) === 0xff00) return true; // ff00::/8 multicast
    }
    return false;
  }
  return true;
}

async function resolveRemoteAddress(
  parsed: URL,
  remoteLookup: RemoteLookup,
  allowPrivate: boolean,
): Promise<LookupAddress> {
  if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
    throw new GatewayError(400, '仅支持 http/https 链接拉取');
  }
  if (parsed.username || parsed.password) {
    throw new GatewayError(400, '远程文件链接不能包含用户名或密码');
  }
  const host = parsed.hostname.trim().toLowerCase().replace(/^\[|\]$/g, '');
  const domain = host.replace(/\.$/, '');
  if (!allowPrivate && (domain === 'localhost' || /\.(localhost|local|internal)$/.test(domain))) {
    throw new GatewayError(403, '安全拦截：禁止拉取本机或内网地址');
  }
  const literalFamily = isIP(host);
  if (!allowPrivate && literalFamily && isBlockedIp(host)) {
    throw new GatewayError(403, '安全拦截：禁止拉取本机、局域网或 Tailscale 内网地址');
  }
  let records: LookupAddress[];
  try {
    records = await remoteLookup(host, { all: true, verbatim: true });
  } catch {
    throw new GatewayError(502, '无法解析远程域名');
  }
  if (!records.length || records.some(({ address, family }) =>
    (family !== 4 && family !== 6) || isIP(address) !== family || (!allowPrivate && isBlockedIp(address)))) {
    throw new GatewayError(403, '安全拦截：目标域名解析到非公网地址');
  }
  // Node connects directly for IP literals, bypassing the lookup callback.
  if (literalFamily && records[0].address !== host) {
    throw new GatewayError(502, '远程地址解析结果与链接不符');
  }
  return records[0];
}

function downloadRemoteHop(parsed: URL, pinned: LookupAddress, maxBytes: number, signal: AbortSignal) {
  const get = parsed.protocol === 'https:' ? httpsGet : httpGet;
  const host = parsed.hostname.replace(/^\[|\]$/g, '');
  return new Promise<{ redirect: string } | { data: Buffer; headers: IncomingHttpHeaders }>((resolve, reject) => {
    const request = get(parsed, {
      agent: false,
      signal,
      family: pinned.family,
      servername: isIP(host) ? undefined : host,
      headers: { 'Accept-Encoding': 'identity' },
      lookup: (_hostname, options, callback) => {
        if (options.all) callback(null, [pinned]);
        else callback(null, pinned.address, pinned.family);
      },
    }, (response) => {
      const stop = (error?: GatewayError) => {
        if (error) reject(error);
        response.destroy();
        request.destroy();
      };
      response.on('error', reject);
      response.once('close', () => {
        if (!response.complete) reject(new GatewayError(502, '远程文件响应提前结束'));
      });
      const status = response.statusCode ?? 502;
      if (status >= 300 && status < 400) {
        const location = response.headers.location;
        if (location) {
          resolve({ redirect: location });
          stop();
        } else {
          stop(new GatewayError(502, '远程链接重定向无效'));
        }
        return;
      }
      if (status < 200 || status >= 300) {
        stop(new GatewayError(502, `拉取远程文件失败（HTTP ${status}）`));
        return;
      }
      const tooLarge = () => stop(new GatewayError(413, `远程文件超过 ${maxBytes} 字节限制`));
      if (Number(response.headers['content-length']) > maxBytes) {
        tooLarge();
        return;
      }
      const chunks: Buffer[] = [];
      let totalBytes = 0;
      response.on('data', (chunk: Buffer) => {
        totalBytes += chunk.length;
        if (totalBytes > maxBytes) {
          tooLarge();
          return;
        }
        chunks.push(chunk);
      });
      response.once('end', () => {
        if (totalBytes <= maxBytes) resolve({ data: Buffer.concat(chunks, totalBytes), headers: response.headers });
      });
    });
    request.on('error', reject);
  });
}

const BLOCKED_SENSITIVE_PATH_PATTERNS: RegExp[] = [
  /\/\.ssh(\/|$)/i,
  /\/\.gnupg(\/|$)/i,
  /\/\.aws(\/|$)/i,
  /\/\.kube(\/|$)/i,
  /\/(\.npmrc|\.pypirc|\.netrc|\.git-credentials)$/i,
  /\/\.gemini\/(oauth|accounts|credentials|tokens|config\/floatneko\/(config\.json|chat\.db))/i,
  /\/(application_default_credentials\.json|credentials\.db)$/i,
  /\/windows\/system32\/config(\/|$)/i,
  /\/appdata\/(local|roaming)\/microsoft\/(credentials|protect|vault)(\/|$)/i,
  /\/(login data|local state|web data|cookies)$/i,
];

function assertSafeLocalOutboundPath(resolvedPath: string, ownDataDir: string): void {
  const realTarget = (() => {
    try { return realpathSync(resolvedPath); } catch { return resolvedPath; }
  })();
  const norm = realTarget.replace(/\\/g, '/').toLowerCase();
  const normOwnDir = path.resolve(ownDataDir).replace(/\\/g, '/').toLowerCase();
  if (
    norm === `${normOwnDir}/config.json` ||
    norm === `${normOwnDir}/chat.db` ||
    norm === `${normOwnDir}/chat.db-wal` ||
    norm === `${normOwnDir}/chat.db-shm`
  ) {
    throw new GatewayError(403, '安全拦截：禁止外发网关凭据或数据库文件');
  }
  if (BLOCKED_SENSITIVE_PATH_PATTERNS.some((re) => re.test(norm))) {
    throw new GatewayError(403, '安全拦截：禁止外发系统凭据或敏感密钥文件');
  }
}

interface UploadStoreOptions {
  maxRemoteBytes?: number;
  maxConcurrentRemote?: number;
  remoteLookup?: RemoteLookup;
  allowPrivateRemoteForTest?: boolean;
}

export class UploadStore {
  private readonly dataDir: string;
  private readonly directory: string;
  private readonly maxRemoteBytes: number;
  private readonly maxConcurrentRemote: number;
  private readonly remoteLookup: RemoteLookup;
  private readonly allowPrivateRemoteForTest: boolean;
  private activeRemote = 0;

  constructor(dataDir: string, options: UploadStoreOptions = {}) {
    this.dataDir = path.resolve(dataDir);
    this.directory = path.resolve(dataDir, 'uploads');
    this.maxRemoteBytes = options.maxRemoteBytes ?? maxOutboundLocalBytes;
    this.maxConcurrentRemote = options.maxConcurrentRemote ?? 3;
    this.remoteLookup = options.remoteLookup ?? lookup;
    this.allowPrivateRemoteForTest = options.allowPrivateRemoteForTest === true;
    mkdirSync(this.directory, { recursive: true, mode: 0o700 });
  }

  async save(input: unknown) {
    const body = bodyObject(input);
    const filename = optionalString(body.filename, 'filename', 255);
    const mimeType = optionalString(body.mimeType, 'mimeType', 150)?.toLowerCase() ?? 'application/octet-stream';
    if (!filename || /[/\\:\x00-\x1f]/.test(filename) || filename === '.' || filename === '..') {
      throw new GatewayError(400, '文件名无效');
    }
    const base64 = body.base64;
    if (typeof base64 !== 'string' || !base64) throw new GatewayError(400, '文件 Base64 无效');
    if (base64.length > maxBase64Length) throw new GatewayError(413, '文件不能超过 25 MB');
    if (/[^a-zA-Z0-9+/=]/.test(base64)) throw new GatewayError(400, '文件 Base64 无效');
    const data = Buffer.from(base64, 'base64');
    if (!data.length) throw new GatewayError(400, '文件内容为空');
    if (data.length > maxUploadBytes) throw new GatewayError(413, '文件不能超过 25 MB');
    const canonical = data.toString('base64');
    if (base64 !== canonical && base64 !== canonical.replace(/=+$/, '')) {
      throw new GatewayError(400, '文件 Base64 无效');
    }
    return this.saveBuffer(data, filename, mimeType);
  }

  async saveBuffer(
    data: Buffer,
    rawFilename: string | undefined,
    rawMimeType: string | undefined,
    maxBytes = maxUploadBytes,
  ) {
    if (!data.length) throw new GatewayError(400, '文件内容为空');
    if (data.length > maxBytes) {
      throw new GatewayError(413, `文件不能超过 ${Math.round(maxBytes / (1024 * 1024))} MB`);
    }

    const originalName = sanitizeFilename(rawFilename);
    const declaredMime = (rawMimeType ?? 'application/octet-stream').split(';')[0].trim().toLowerCase();

    // Detect real image signature first (fixes GIF/PNG/WEBP uploaded with mismatched MIME or .jpg name)
    const detectedImage = imageFormats.find((entry) => entry.matches(data));
    const isImage = Boolean(detectedImage);

    let ext: string;
    let finalMime: string;
    if (detectedImage) {
      ext = detectedImage.ext;
      finalMime = detectedImage.mime;
    } else {
      const nameExt = safeExtFromName(originalName);
      const mimeExt = extFromMime(declaredMime);
      ext = nameExt ?? mimeExt ?? 'bin';
      if (declaredMime && declaredMime !== 'application/octet-stream' && !declaredMime.startsWith('image/')) {
        finalMime = declaredMime;
      } else {
        finalMime = extToMime[ext]?.split(';')[0] ?? 'application/octet-stream';
      }
    }

    const id = randomUUID();
    const savedName = `${id}.${ext}`;
    const finalPath = path.join(this.directory, savedName);
    const metaPath = path.join(this.directory, `.${id}.meta.json`);
    const temporary = path.join(this.directory, `.${id}.upload`);

    const meta: UploadMeta = {
      originalName: detectedImage && !originalName.toLowerCase().endsWith(`.${detectedImage.ext}`)
        && /^photo\.(jpg|jpeg|png|webp)$/i.test(originalName)
        ? `image.${detectedImage.ext}`
        : originalName,
      mimeType: finalMime,
      sizeBytes: data.length,
      isImage,
    };

    try {
      await writeFile(temporary, data, { flag: 'wx', mode: 0o600 });
      await rename(temporary, finalPath);
      await writeFile(metaPath, JSON.stringify(meta), { mode: 0o600 });
    } catch (error) {
      await rm(temporary, { force: true }).catch(() => {});
      await rm(metaPath, { force: true }).catch(() => {});
      throw error;
    }

    return {
      id,
      filename: meta.originalName,
      mimeType: meta.mimeType,
      sizeBytes: meta.sizeBytes,
      isImage: meta.isImage,
      absolutePath: finalPath,
      url: '/api/uploads/' + savedName,
    };
  }

  async importLocalFile(rawLocalPath: string, overrideName?: string) {
    let cleaned = rawLocalPath.trim().replace(/^["'`]+|["'`]+$/g, '').trim();
    if (/^file:\/\//i.test(cleaned)) {
      try {
        const parsed = new URL(cleaned);
        cleaned = decodeURIComponent(parsed.pathname);
        if (/^\/[a-zA-Z]:/.test(cleaned)) cleaned = cleaned.slice(1);
      } catch {
        cleaned = cleaned.replace(/^file:\/\/\//i, '');
      }
    }
    if (!cleaned || cleaned.includes('\0')) {
      throw new GatewayError(400, '本地文件路径无效');
    }
    const resolved = path.resolve(cleaned);
    const stat = statSync(resolved, { throwIfNoEntry: false });
    if (!stat?.isFile()) {
      throw new GatewayError(404, `找不到本地文件：${path.basename(resolved)}`);
    }
    assertSafeLocalOutboundPath(resolved, this.dataDir);
    if (stat.size <= 0) {
      throw new GatewayError(400, '本地文件为空');
    }
    if (stat.size > maxOutboundLocalBytes) {
      throw new GatewayError(413, '电脑端发送的文件超过 50 MB 限制');
    }
    const data = await readFile(resolved);
    const name = overrideName?.trim() || path.basename(resolved);
    const ext = safeExtFromName(name);
    const guessedMime = (ext && extToMime[ext]?.split(';')[0]) || 'application/octet-stream';
    return this.saveBuffer(data, name, guessedMime, maxOutboundLocalBytes);
  }

  async importFromUrl(rawUrl: string, overrideName?: string) {
    if (this.activeRemote >= this.maxConcurrentRemote) {
      throw new GatewayError(429, '远程文件拉取并发数已达上限，请稍后再试');
    }
    this.activeRemote++;
    try {
      return await this.downloadAndSave(rawUrl, overrideName);
    } finally {
      this.activeRemote--;
    }
  }

  private async downloadAndSave(rawUrl: string, overrideName?: string) {
    const cleaned = rawUrl.trim().replace(/^["'`]+|["'`]+$/g, '').trim();
    let parsed: URL;
    try {
      parsed = new URL(cleaned);
    } catch {
      throw new GatewayError(400, '远程文件链接无效');
    }

    const signal = AbortSignal.timeout(remoteTimeoutMs);
    const timeoutError = new GatewayError(504, '拉取远程文件超时');
    const abortLookup = new Promise<never>((_resolve, reject) => {
      signal.addEventListener('abort', () => reject(timeoutError), { once: true });
    });
    let download: { data: Buffer; headers: IncomingHttpHeaders };
    try {
      for (let hop = 0; ; hop++) {
        const pinned = await Promise.race([
          resolveRemoteAddress(parsed, this.remoteLookup, this.allowPrivateRemoteForTest), abortLookup,
        ]);
        const result = await downloadRemoteHop(parsed, pinned, this.maxRemoteBytes, signal);
        if ('data' in result) {
          download = result;
          break;
        }
        if (hop === 5) throw new GatewayError(502, '远程链接重定向次数过多');
        try {
          parsed = new URL(result.redirect, parsed);
        } catch {
          throw new GatewayError(502, '远程链接重定向无效');
        }
      }
    } catch (error) {
      if (signal.aborted) throw timeoutError;
      if (error instanceof GatewayError) throw error;
      throw new GatewayError(502, '拉取远程文件失败');
    }

    const { data, headers } = download;
    if (!data.length) throw new GatewayError(400, '远程文件内容为空');
    const disposition = headers['content-disposition'] ?? '';
    const utf8Name = /filename\*=UTF-8''([^;\s]+)/i.exec(disposition)?.[1];
    const plainName = /filename="?([^";\r\n]+)"?/i.exec(disposition)?.[1];
    let inferredName = overrideName?.trim() || '';
    if (!inferredName && utf8Name) {
      try { inferredName = decodeURIComponent(utf8Name); } catch { inferredName = utf8Name; }
    }
    if (!inferredName && plainName) inferredName = plainName.trim();
    if (!inferredName) {
      let pathname = parsed.pathname;
      try { pathname = decodeURIComponent(pathname); } catch { /* Keep the encoded path. */ }
      const seg = path.basename(pathname);
      inferredName = seg && seg !== '/' ? seg : 'downloaded.bin';
    }
    const mimeType = headers['content-type'] ?? 'application/octet-stream';
    return this.saveBuffer(data, inferredName, mimeType, this.maxRemoteBytes);
  }

  async importOutboundSource(rawSource: string, overrideName?: string) {
    const cleaned = rawSource.trim().replace(/^["'`]+|["'`]+$/g, '').trim();
    if (/^https?:\/\//i.test(cleaned)) {
      return this.importFromUrl(cleaned, overrideName);
    }
    return this.importLocalFile(cleaned, overrideName);
  }

  private readMeta(id: string): UploadMeta | null {
    try {
      const raw = readFileSync(path.join(this.directory, `.${id}.meta.json`), 'utf8');
      const parsed = JSON.parse(raw) as Partial<UploadMeta>;
      if (typeof parsed.originalName === 'string' && typeof parsed.mimeType === 'string') {
        return {
          originalName: parsed.originalName,
          mimeType: parsed.mimeType,
          sizeBytes: typeof parsed.sizeBytes === 'number' ? parsed.sizeBytes : 0,
          isImage: Boolean(parsed.isImage),
        };
      }
    } catch {
      // Legacy upload without sidecar metadata
    }
    return null;
  }

  resolve(filename: string): ResolvedUpload | null {
    const match = uploadNameRegex.exec(filename);
    if (!match) return null;
    const [, id, ext] = match;
    const absolutePath = path.join(this.directory, filename);
    const stat = lstatSync(absolutePath, { throwIfNoEntry: false });
    if (!stat?.isFile()) return null;

    const meta = this.readMeta(id);
    const imgFormat = imageFormats.find((entry) => entry.ext === ext);
    const mimeType = meta?.mimeType ?? imgFormat?.mime ?? extToMime[ext]?.split(';')[0] ?? 'application/octet-stream';
    const isImage = meta?.isImage ?? Boolean(imgFormat);
    const originalName = meta?.originalName ?? filename;

    return {
      id,
      originalName,
      mimeType,
      sizeBytes: stat.size,
      isImage,
      absolutePath,
      url: '/api/uploads/' + filename,
    };
  }

  findById(id: string): ResolvedUpload | null {
    if (!uploadIdRegex.test(id)) return null;
    for (const { ext } of imageFormats) {
      const file = this.resolve(`${id}.${ext}`);
      if (file) return file;
    }
    try {
      const prefix = `${id}.`;
      for (const name of readdirSync(this.directory)) {
        if (name.startsWith(prefix)) {
          const found = this.resolve(name);
          if (found) return found;
        }
      }
    } catch {
      return null;
    }
    return null;
  }
}
