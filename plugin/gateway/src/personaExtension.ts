import { existsSync, mkdirSync, readFileSync, rmSync, statSync, watch, writeFileSync } from 'node:fs';
import path from 'node:path';
import type { GatewayConfig } from './config.js';
import { bodyObject, GatewayError, optionalString } from './gatewaySupport.js';

export interface PersonaExtensionData {
  provider: string;
  enabled?: boolean;
  botName?: string;
  avatarPath?: string;
  stickersDir?: string;
  systemPrompt?: string;
  casualStylePrompt?: string;
  cwd?: string;
  updatedAt: string;
}

export interface EffectivePersona {
  provider: string | null;
  enabled: boolean;
  botName: string;
  avatarPath: string;
  avatarVersion: string;
  stickersDir: string;
  systemPrompt: string;
  casualStylePrompt: string;
  cwd: string;
}

const MAX_AVATAR_BYTES = 5 * 1024 * 1024;

function detectAvatarExt(data: Buffer): string | null {
  if (data.length >= 8 && data.subarray(0, 8).toString('hex') === '89504e470d0a1a0a') return 'png';
  if (data.length >= 3 && data.subarray(0, 3).toString('hex') === 'ffd8ff') return 'jpg';
  if (data.length >= 6 && /^GIF8[79]a$/.test(data.toString('ascii', 0, 6))) return 'gif';
  if (data.length >= 12 && data.toString('ascii', 0, 4) === 'RIFF' && data.toString('ascii', 8, 12) === 'WEBP') return 'webp';
  return null;
}

function isFile(p: string | undefined): p is string {
  return Boolean(p) && existsSync(p!) && statSync(p!, { throwIfNoEntry: false })?.isFile() === true;
}

function isDir(p: string | undefined): p is string {
  return Boolean(p) && existsSync(p!) && statSync(p!, { throwIfNoEntry: false })?.isDirectory() === true;
}

function personaSignature(persona: EffectivePersona): string {
  const { provider, enabled, botName, avatarVersion, stickersDir, systemPrompt, casualStylePrompt, cwd } = persona;
  return JSON.stringify([provider, enabled, botName, avatarVersion, stickersDir, systemPrompt, casualStylePrompt, cwd]);
}

/**
 * Open persona/appearance extension store.
 * Third-party plugins can either call POST /api/extensions/persona
 * or write directly to <dataDir>/persona.json for zero-restart hot reload.
 */
export class PersonaRegistry {
  private readonly filePath: string;
  private cachedMtimeMs = -1;
  private cachedData: PersonaExtensionData | null = null;
  private watchedSignature?: string;

  constructor(private readonly config: GatewayConfig) {
    mkdirSync(config.dataDir, { recursive: true, mode: 0o700 });
    this.filePath = path.join(config.dataDir, 'persona.json');
  }

  getPersonaFilePath(): string {
    return this.filePath;
  }

  watch(onChange: () => void): () => void {
    let timer: NodeJS.Timeout | undefined;
    try {
      this.watchedSignature = personaSignature(this.getEffective());
      const watcher = watch(this.config.dataDir, { persistent: false }, (_event, filename) => {
        if (filename !== null && filename.toLowerCase() !== 'persona.json') return;
        clearTimeout(timer);
        timer = setTimeout(() => {
          let signature: string;
          try {
            this.cachedMtimeMs = -1;
            signature = personaSignature(this.getEffective());
          } catch {
            return;
          }
          if (signature === this.watchedSignature) return;
          this.watchedSignature = signature;
          onChange();
        }, 200).unref();
      });
      const stop = () => {
        clearTimeout(timer);
        watcher.close();
      };
      watcher.on('error', stop);
      return stop;
    } catch {
      return () => {};
    }
  }

  getRaw(): PersonaExtensionData | null {
    const stat = statSync(this.filePath, { throwIfNoEntry: false });
    if (!stat?.isFile()) {
      this.cachedMtimeMs = -1;
      this.cachedData = null;
      return null;
    }
    if (stat.mtimeMs === this.cachedMtimeMs) return this.cachedData;
    try {
      const parsed = JSON.parse(readFileSync(this.filePath, 'utf8').replace(/^\uFEFF/, '')) as Partial<PersonaExtensionData>;
      if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
        this.cachedData = {
          provider: typeof parsed.provider === 'string' && parsed.provider.trim() ? parsed.provider.trim() : 'external',
          enabled: parsed.enabled !== false,
          botName: typeof parsed.botName === 'string' && parsed.botName.trim() ? parsed.botName.trim() : undefined,
          avatarPath: typeof parsed.avatarPath === 'string' && parsed.avatarPath.trim() ? path.resolve(parsed.avatarPath.trim()) : undefined,
          stickersDir: typeof parsed.stickersDir === 'string' && parsed.stickersDir.trim() ? path.resolve(parsed.stickersDir.trim()) : undefined,
          systemPrompt: typeof parsed.systemPrompt === 'string' && parsed.systemPrompt.trim() ? parsed.systemPrompt.trim() : undefined,
          casualStylePrompt: typeof parsed.casualStylePrompt === 'string' && parsed.casualStylePrompt.trim() ? parsed.casualStylePrompt.trim() : undefined,
          cwd: typeof parsed.cwd === 'string' && parsed.cwd.trim() ? path.resolve(parsed.cwd.trim()) : undefined,
          updatedAt: typeof parsed.updatedAt === 'string' && parsed.updatedAt.trim() ? parsed.updatedAt : stat.mtime.toISOString(),
        };
        this.cachedMtimeMs = stat.mtimeMs;
        return this.cachedData;
      }
    } catch {
      // Ignore malformed external file rather than crashing the gateway
    }
    return null;
  }

  getEffective(): EffectivePersona {
    const ext = this.getRaw();
    const activeExt = ext && ext.enabled !== false ? ext : null;
    const avatarPath = isFile(activeExt?.avatarPath) ? activeExt!.avatarPath : this.config.avatarPath;
    const avatarStat = statSync(avatarPath, { throwIfNoEntry: false });
    const avatarVersion = activeExt
      ? `on-${activeExt.updatedAt}`
      : `off-${ext?.updatedAt || (avatarStat ? String(Math.floor(avatarStat.mtimeMs)) : 'default')}`;
    const stickersDir = isDir(activeExt?.stickersDir) ? activeExt!.stickersDir : this.config.stickersDir;
    const cwd = isDir(activeExt?.cwd) ? activeExt!.cwd : this.config.defaultCwd;
    return {
      provider: activeExt?.provider ?? null,
      enabled: Boolean(activeExt),
      botName: activeExt?.botName || this.config.botName,
      avatarPath,
      avatarVersion,
      stickersDir,
      systemPrompt: activeExt?.systemPrompt ?? '',
      casualStylePrompt: activeExt?.casualStylePrompt ?? '',
      cwd,
    };
  }

  update(input: unknown): EffectivePersona {
    const body = bodyObject(input ?? {});
    if (body.clear === true) {
      return this.clear();
    }
    const existing = this.getRaw();
    const provider = optionalString(body.provider, 'provider', 120) ?? existing?.provider ?? 'custom';
    const next: PersonaExtensionData = {
      provider,
      enabled: typeof body.enabled === 'boolean' ? body.enabled : (existing?.enabled ?? true),
      botName: body.botName === null ? undefined : (optionalString(body.botName, 'botName', 80) ?? existing?.botName),
      avatarPath: existing?.avatarPath,
      stickersDir: existing?.stickersDir,
      systemPrompt: body.systemPrompt === null ? undefined : (optionalString(body.systemPrompt, 'systemPrompt', 16000) ?? existing?.systemPrompt),
      casualStylePrompt: body.casualStylePrompt === null ? undefined : (optionalString(body.casualStylePrompt, 'casualStylePrompt', 4000) ?? existing?.casualStylePrompt),
      cwd: existing?.cwd,
      updatedAt: new Date().toISOString(),
    };

    if (body.avatarPath === null) {
      next.avatarPath = undefined;
    } else if (body.avatarPath !== undefined) {
      const p = optionalString(body.avatarPath, 'avatarPath', 2048);
      if (p) {
        const resolved = path.resolve(p);
        const st = statSync(resolved, { throwIfNoEntry: false });
        if (!st?.isFile()) throw new GatewayError(400, '指定的头像文件不存在');
        if (st.size <= 0 || st.size > MAX_AVATAR_BYTES) throw new GatewayError(413, '头像大小需在 5 MB 以内');
        const buf = readFileSync(resolved);
        const ext = detectAvatarExt(buf);
        if (!ext) throw new GatewayError(415, '头像文件不是有效的 png/jpeg/webp/gif 图片');
        const savedAvatar = path.join(this.config.dataDir, `persona-avatar.${ext}`);
        writeFileSync(savedAvatar, buf, { mode: 0o600 });
        next.avatarPath = savedAvatar;
      }
    }

    if (typeof body.avatarBase64 === 'string' && body.avatarBase64.trim()) {
      const rawB64 = body.avatarBase64.trim();
      const buf = Buffer.from(rawB64, 'base64');
      if (!buf.length || buf.length > MAX_AVATAR_BYTES) {
        throw new GatewayError(413, '头像大小需在 5 MB 以内');
      }
      const ext = detectAvatarExt(buf);
      if (!ext) throw new GatewayError(415, '头像仅支持有效的 png/jpeg/webp/gif 图片');
      const savedAvatar = path.join(this.config.dataDir, `persona-avatar.${ext}`);
      writeFileSync(savedAvatar, buf, { mode: 0o600 });
      next.avatarPath = savedAvatar;
    }

    if (body.stickersDir === null) {
      next.stickersDir = undefined;
    } else if (body.stickersDir !== undefined) {
      const d = optionalString(body.stickersDir, 'stickersDir', 2048);
      if (d) {
        const resolved = path.resolve(d);
        if (!isDir(resolved)) throw new GatewayError(400, '指定的表情目录不存在');
        next.stickersDir = resolved;
      }
    }

    if (body.cwd === null) {
      next.cwd = undefined;
    } else if (body.cwd !== undefined) {
      const d = optionalString(body.cwd, 'cwd', 2048);
      if (d) {
        const resolved = path.resolve(d);
        if (!isDir(resolved)) throw new GatewayError(400, '指定的工作目录不存在');
        next.cwd = resolved;
      }
    }

    writeFileSync(this.filePath, JSON.stringify(next, null, 2) + '\n', { mode: 0o600 });
    this.cachedMtimeMs = -1;
    return this.recordUpdatedPersona();
  }

  clear(): EffectivePersona {
    if (existsSync(this.filePath)) rmSync(this.filePath, { force: true });
    this.cachedMtimeMs = -1;
    this.cachedData = null;
    return this.recordUpdatedPersona();
  }

  private recordUpdatedPersona(): EffectivePersona {
    const persona = this.getEffective();
    this.watchedSignature = personaSignature(persona);
    return persona;
  }
}
