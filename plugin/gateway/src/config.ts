import { spawnSync } from 'node:child_process';
import { randomBytes, randomUUID } from 'node:crypto';
import {
  existsSync, linkSync, mkdirSync, readFileSync, rmSync, statSync, writeFileSync,
} from 'node:fs';
import { homedir, networkInterfaces } from 'node:os';
import { isIP } from 'node:net';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

export const GATEWAY_DIR = fileURLToPath(new URL('../', import.meta.url));
export const PLUGIN_ROOT = path.resolve(GATEWAY_DIR, '..');
export const DEFAULT_BOT_NAME = 'FloatNeko';

export interface SavedGatewaySettings {
  token: string;
  botName?: string;
  port?: number;
  host?: string;
  defaultCwd?: string;
  agyPath?: string;
  proxyUrl?: string;
  autoApproveSafe?: boolean;
  autoApproveAll?: boolean;
  segmentedChat?: boolean;
  allowOutboundFiles?: boolean;
  allowLanAccess?: boolean;
  stickersDir?: string;
  avatarPath?: string;
}

export interface GatewayConfig {
  token: string;
  botName: string;
  port: number;
  host: string;
  defaultCwd: string;
  agyPath: string;
  agyInstalled: boolean;
  proxyUrl: string;
  autoApproveSafe: boolean;
  autoApproveAll: boolean;
  segmentedChat: boolean;
  allowOutboundFiles: boolean;
  allowLanAccess: boolean;
  tailscaleIp: string | null;
  dataDir: string;
  stickersDir: string;
  avatarPath: string;
}

const defaults = {
  botName: DEFAULT_BOT_NAME,
  port: 8787,
  host: '0.0.0.0',
  agyPath: '',
  proxyUrl: '',
  autoApproveSafe: true,
  autoApproveAll: false,
  segmentedChat: true,
  allowOutboundFiles: true,
  allowLanAccess: false,
};

export function normalizeClientAddress(rawAddress: string | undefined): string {
  const address = rawAddress?.split('%')[0].toLowerCase() ?? '';
  if (isIP(address) !== 6) return address;
  const canonical = new URL(`http://[${address}]`).hostname.slice(1, -1);
  if (!canonical.startsWith('::ffff:')) return canonical;
  const [high, low] = canonical.slice(7).split(':').map((part) => Number.parseInt(part, 16));
  return [high >> 8, high & 255, low >> 8, low & 255].join('.');
}

function isPrivateIpv4(first: number, second: number): boolean {
  return first === 10 || (first === 172 && second >= 16 && second <= 31) || (first === 192 && second === 168);
}

export function isAllowedClientAddress(rawAddress: string | undefined, allowLanAccess: boolean): boolean {
  const address = normalizeClientAddress(rawAddress);
  if (address === '127.0.0.1' || address === '::1') return true;
  switch (isIP(address)) {
    case 4: {
      const [first, second] = address.split('.').map(Number);
      return (first === 100 && second >= 64 && second <= 127) ||
        (allowLanAccess && (isPrivateIpv4(first, second) || (first === 169 && second === 254)));
    }
    case 6: {
      const first = Number.parseInt(address.split(':')[0], 16);
      return address.startsWith('fd7a:115c:a1e0:') ||
        (allowLanAccess && (first & 0xffc0) === 0xfe80);
    }
    default:
      return false;
  }
}

function isFile(filename: string): boolean {
  return Boolean(filename) && existsSync(filename) && statSync(filename, { throwIfNoEntry: false })?.isFile() === true;
}

function isDir(dirname: string): boolean {
  return Boolean(dirname) && existsSync(dirname) && statSync(dirname, { throwIfNoEntry: false })?.isDirectory() === true;
}

export function getDefaultDataDir(env = process.env): string {
  if (env.DATA_DIR?.trim()) return path.resolve(env.DATA_DIR.trim());
  return path.join(homedir(), '.gemini', 'config', 'floatneko');
}

export function resolveAgyPath(configuredPath: string, env = process.env): string {
  const localWin = env.LOCALAPPDATA && path.join(env.LOCALAPPDATA, 'agy', 'bin', 'agy.exe');
  const homeBin = path.join(homedir(), '.local', 'bin', process.platform === 'win32' ? 'agy.exe' : 'agy');
  for (const candidate of [env.AGY_PATH, configuredPath, localWin, homeBin]) {
    if (candidate && isFile(candidate)) return path.resolve(candidate);
  }

  const windows = process.platform === 'win32';
  const finder = windows ? path.join(env.SystemRoot || 'C:\\Windows', 'System32', 'where.exe') : 'which';
  const result = spawnSync(finder, [windows ? 'agy.exe' : 'agy'], {
    env, encoding: 'utf8', windowsHide: true, timeout: 3000,
  });
  if (result.status === 0) {
    const match = result.stdout.split(/\r?\n/).map((line) => line.trim()).find(isFile);
    if (match) return path.resolve(match);
  }
  return '';
}

export function detectTailscaleIp(interfaces = networkInterfaces()): string | null {
  for (const addresses of Object.values(interfaces)) {
    for (const address of addresses ?? []) {
      if (address.family !== 'IPv4' || address.internal) continue;
      const [first, second] = address.address.split('.').map(Number);
      if (first === 100 && second >= 64 && second <= 127) return address.address;
    }
  }
  return null;
}

export function detectLanIp(interfaces = networkInterfaces()): string | null {
  const virtualName = /vmware|vmnet|vethernet|wsl|hyper-v|virtual|vbox|docker|veth|br-|tailscale|zerotier|utun|wg\d*|tun\d*|tap\d*|loopback|bluetooth|teredo|isatap|npcap/i;
  const physicalName = /^wl|wi-?fi|wlan|ethernet|以太网|^en\d|^eth\d/i;
  let fallback: string | null = null;
  for (const [name, addresses] of Object.entries(interfaces)) {
    if (virtualName.test(name)) continue;
    for (const address of addresses ?? []) {
      if (address.internal || address.family !== 'IPv4' || isIP(address.address) !== 4) continue;
      const [first, second] = address.address.split('.').map(Number);
      if (!isPrivateIpv4(first, second)) continue;
      if (physicalName.test(name)) return address.address;
      fallback ??= address.address;
    }
  }
  return fallback;
}

function detectOptionalStickersDir(configured: string | undefined, env = process.env): string {
  const candidates = [
    env.STICKERS_DIR?.trim(),
    configured?.trim(),
    path.join(homedir(), '.gemini', 'config', 'plugins', 'anti-meme-picker', 'assets', 'presets', 'default'),
    path.join(PLUGIN_ROOT, 'assets', 'stickers'),
  ];
  for (const candidate of candidates) {
    if (candidate && isDir(candidate)) return path.resolve(candidate);
  }
  return '';
}

export function resolveDefaultAvatarPath(configured: string | undefined, env = process.env): string {
  const candidates = [
    env.AVATAR_PATH?.trim(),
    configured?.trim(),
    path.join(PLUGIN_ROOT, 'assets', 'logo.png'),
  ];
  for (const candidate of candidates) {
    if (candidate && isFile(candidate)) return path.resolve(candidate);
  }
  return path.join(PLUGIN_ROOT, 'assets', 'logo.png');
}

function readConfig(dataDir: string): SavedGatewaySettings {
  mkdirSync(dataDir, { recursive: true, mode: 0o700 });
  const filename = path.join(dataDir, 'config.json');
  if (!existsSync(filename)) {
    const temporary = path.join(dataDir, '.config-' + randomUUID());
    const initial: SavedGatewaySettings = {
      token: randomBytes(32).toString('hex'),
      botName: defaults.botName,
      port: defaults.port,
      host: defaults.host,
      defaultCwd: homedir(),
      agyPath: '',
      proxyUrl: '',
      autoApproveSafe: defaults.autoApproveSafe,
      autoApproveAll: defaults.autoApproveAll,
      segmentedChat: defaults.segmentedChat,
      allowOutboundFiles: defaults.allowOutboundFiles,
      allowLanAccess: defaults.allowLanAccess,
    };
    try {
      writeFileSync(temporary, JSON.stringify(initial, null, 2) + '\n', { flag: 'wx', mode: 0o600 });
      try {
        linkSync(temporary, filename);
      } catch (error) {
        if ((error as NodeJS.ErrnoException).code !== 'EEXIST') throw error;
      }
    } finally {
      rmSync(temporary, { force: true });
    }
  }
  const parsed: unknown = JSON.parse(readFileSync(filename, 'utf8').replace(/^\uFEFF/, ''));
  if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
    throw new Error('config.json must contain an object.');
  }
  return parsed as SavedGatewaySettings;
}

export function saveConfigPatch(dataDir: string, patch: Partial<SavedGatewaySettings>): SavedGatewaySettings {
  const current = readConfig(dataDir);
  const next: SavedGatewaySettings = { ...current, ...patch };
  const filename = path.join(dataDir, 'config.json');
  writeFileSync(filename, JSON.stringify(next, null, 2) + '\n', { mode: 0o600 });
  return next;
}

export function rotatePairingToken(dataDir: string, patch: Partial<SavedGatewaySettings> = {}): string {
  const token = randomBytes(32).toString('hex');
  saveConfigPatch(dataDir, { ...patch, token });
  return token;
}

export function loadConfig(env = process.env): GatewayConfig {
  const dataDir = getDefaultDataDir(env);
  const saved = readConfig(dataDir);
  if (typeof saved.token !== 'string' || !/^[0-9a-f]{64}$/i.test(saved.token)) {
    throw new Error('config.json must contain a 32-byte hexadecimal pairing token.');
  }
  const port = Number(env.PORT ?? saved.port ?? defaults.port);
  if ((env.PORT !== undefined && !/^\d+$/.test(env.PORT)) ||
      !Number.isInteger(port) || port < 0 || port > 65535) {
    throw new Error('PORT must be an integer between 0 and 65535.');
  }
  const agyPath = resolveAgyPath(typeof saved.agyPath === 'string' ? saved.agyPath : '', env);
  const approveAll = readBooleanEnv(env, 'AGY_AUTO_APPROVE_ALL');
  const allowLanAccess = readBooleanEnv(env, 'ALLOW_LAN_ACCESS');
  const rawCwd = env.DEFAULT_CWD?.trim() || (typeof saved.defaultCwd === 'string' && saved.defaultCwd.trim()) || homedir();
  const defaultCwd = isDir(rawCwd) ? path.resolve(rawCwd) : homedir();
  return {
    token: env.PAIR_TOKEN?.trim() || saved.token,
    botName: env.BOT_NAME?.trim() || (typeof saved.botName === 'string' && saved.botName.trim()) || defaults.botName,
    port,
    host: env.HOST?.trim() || (typeof saved.host === 'string' && saved.host.trim()) || defaults.host,
    defaultCwd,
    agyPath,
    agyInstalled: Boolean(agyPath),
    proxyUrl: env.PROXY_URL?.trim() || (typeof saved.proxyUrl === 'string' ? saved.proxyUrl.trim() : ''),
    autoApproveSafe: typeof saved.autoApproveSafe === 'boolean' ? saved.autoApproveSafe : defaults.autoApproveSafe,
    autoApproveAll: approveAll ?? (saved.autoApproveAll === true),
    segmentedChat: typeof saved.segmentedChat === 'boolean' ? saved.segmentedChat : defaults.segmentedChat,
    allowOutboundFiles: typeof saved.allowOutboundFiles === 'boolean' ? saved.allowOutboundFiles : defaults.allowOutboundFiles,
    allowLanAccess: allowLanAccess ?? (typeof saved.allowLanAccess === 'boolean' ? saved.allowLanAccess : defaults.allowLanAccess),
    tailscaleIp: detectTailscaleIp(),
    dataDir,
    stickersDir: detectOptionalStickersDir(saved.stickersDir, env),
    avatarPath: resolveDefaultAvatarPath(saved.avatarPath, env),
  };
}

function readBooleanEnv(env: NodeJS.ProcessEnv, name: string): boolean | undefined {
  const value = env[name]?.trim().toLowerCase();
  if (value === undefined) return undefined;
  if (['1', 'true', 'yes', 'on'].includes(value)) return true;
  if (['0', 'false', 'no', 'off'].includes(value)) return false;
  throw new Error(`${name} must be a boolean.`);
}
