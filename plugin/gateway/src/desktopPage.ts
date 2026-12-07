import { existsSync, mkdirSync, readFileSync, rmSync, statSync, writeFileSync } from 'node:fs';
import path from 'node:path';
import type { Request } from 'express';
import QRCode from 'qrcode';
import { DEFAULT_BOT_NAME, PLUGIN_ROOT } from './config.js';

const LOOPBACK_HOST_RE = /^(127\.0\.0\.1|localhost|\[::1\])(:\d+)?$/i;
const LOOPBACK_ORIGIN_RE = /^https?:\/\/(127\.0\.0\.1|localhost|\[::1\])(:\d+)?$/i;

export function isLocalRequest(request: Request): boolean {
  const addr = request.socket.remoteAddress ?? '';
  if (addr !== '127.0.0.1' && addr !== '::1' && addr !== '::ffff:127.0.0.1') {
    return false;
  }
  const host = request.get('host');
  if (host && !LOOPBACK_HOST_RE.test(host.trim())) {
    return false;
  }
  const secFetchSite = request.get('sec-fetch-site')?.trim().toLowerCase();
  if (secFetchSite === 'cross-site') {
    return false;
  }
  const origin = request.get('origin');
  if (origin && !LOOPBACK_ORIGIN_RE.test(origin.trim())) {
    return false;
  }
  return true;
}

export function getStartupVbsPath(): string {
  const appData = process.env.APPDATA || path.join(process.env.USERPROFILE || '', 'AppData', 'Roaming');
  return path.join(appData, 'Microsoft', 'Windows', 'Start Menu', 'Programs', 'Startup', 'FloatNekoGateway.vbs');
}

export function isAutoStartEnabled(): boolean {
  if (process.platform !== 'win32') return false;
  return existsSync(getStartupVbsPath());
}

export function setAutoStartEnabled(enabled: boolean): boolean {
  if (process.platform !== 'win32') return false;
  const vbsPath = getStartupVbsPath();
  if (enabled) {
    const launcher = path.join(PLUGIN_ROOT, 'scripts', 'start-gateway-silent.vbs');
    mkdirSync(path.dirname(vbsPath), { recursive: true });
    const content = [
      'Set WshShell = CreateObject("WScript.Shell")',
      `WshShell.Run "wscript.exe """ & "${launcher.replace(/"/g, '""')}" & """", 0, False`,
      '',
    ].join('\r\n');
    // UTF-16LE with BOM ensures Windows Script Host handles non-ASCII (e.g. Chinese) user profile paths cleanly
    const utf16Bom = Buffer.concat([Buffer.from([0xFF, 0xFE]), Buffer.from(content, 'utf16le')]);
    writeFileSync(vbsPath, utf16Bom);
    return true;
  }
  if (existsSync(vbsPath)) rmSync(vbsPath, { force: true });
  return false;
}

export interface ApkInfo {
  exists: boolean;
  path: string;
  variant: 'release' | 'debug' | null;
  sizeBytes: number;
  updatedAt: string | null;
  versionCode: number | null;
  versionName: string | null;
}

function readApkMetadata(apkFile: string): { versionCode: number | null; versionName: string | null } {
  const dir = path.dirname(apkFile);
  for (const name of ['apk-meta.json', 'output-metadata.json']) {
    try {
      const metaPath = path.join(dir, name);
      if (!existsSync(metaPath)) continue;
      const parsed = JSON.parse(readFileSync(metaPath, 'utf8').replace(/^\uFEFF/, '')) as {
        versionCode?: unknown;
        versionName?: unknown;
        elements?: Array<{ versionCode?: unknown; versionName?: unknown }>;
      };
      if (typeof parsed.versionCode === 'number' || typeof parsed.versionName === 'string') {
        return {
          versionCode: typeof parsed.versionCode === 'number' ? parsed.versionCode : null,
          versionName: typeof parsed.versionName === 'string' ? parsed.versionName : null,
        };
      }
      const first = parsed.elements?.[0];
      if (first) {
        return {
          versionCode: typeof first.versionCode === 'number' ? first.versionCode : null,
          versionName: typeof first.versionName === 'string' ? first.versionName : null,
        };
      }
    } catch {
      // Ignore malformed metadata
    }
  }
  return { versionCode: null, versionName: null };
}

export function resolveApkInfo(): ApkInfo {
  const repoApkRoot = path.resolve(PLUGIN_ROOT, '..', 'android', 'app', 'build', 'outputs', 'apk');
  const candidates: Array<{ variant: 'release' | 'debug'; file: string }> = [
    { variant: 'release', file: path.join(PLUGIN_ROOT, 'assets', 'floatneko.apk') },
    { variant: 'release', file: path.join(repoApkRoot, 'release', 'app-release.apk') },
    { variant: 'debug', file: path.join(repoApkRoot, 'debug', 'app-debug.apk') },
  ];
  for (const item of candidates) {
    const st = statSync(item.file, { throwIfNoEntry: false });
    if (st?.isFile()) {
      const meta = readApkMetadata(item.file);
      return {
        exists: true,
        path: item.file,
        variant: item.variant,
        sizeBytes: st.size,
        updatedAt: st.mtime.toISOString(),
        versionCode: meta.versionCode,
        versionName: meta.versionName,
      };
    }
  }
  return {
    exists: false, path: '', variant: null, sizeBytes: 0, updatedAt: null,
    versionCode: null, versionName: null,
  };
}

export async function renderQrSvg(content: string): Promise<string> {
  return QRCode.toString(content, {
    type: 'svg',
    margin: 2,
    width: 184,
    errorCorrectionLevel: 'M',
    color: { dark: '#141024', light: '#ffffff' },
  });
}

function escapeHtml(text: string): string {
  return text.replace(/[&<>"']/g, (ch) => (
    { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[ch] ?? ch
  ));
}

export function renderDesktopHtml(botName = DEFAULT_BOT_NAME): string {
  const safeName = escapeHtml(botName);
  return `<!doctype html>
<html lang="zh-CN">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1" />
  <title>${safeName} · FloatNeko 网关</title>
  <style>
    :root {
      --bg: #0f0c1a; --card: #181429; --card-hi: #211b38;
      --border: rgba(206, 190, 255, 0.14); --text: #f4f1ff; --muted: #9f96bf;
      --accent: #a68cff; --accent-strong: #7c5ce0; --ok: #34d399; --warn: #fbbf24;
    }
    * { box-sizing: border-box; margin: 0; padding: 0; }
    [hidden] { display: none !important; }
    body {
      font-family: "Segoe UI", "PingFang SC", "Microsoft YaHei", system-ui, sans-serif;
      background:
        radial-gradient(circle at 14% 12%, rgba(166, 140, 255, 0.16), transparent 44%),
        radial-gradient(circle at 86% 84%, rgba(94, 181, 247, 0.12), transparent 46%),
        var(--bg);
      color: var(--text); min-height: 100vh; padding: 24px; line-height: 1.5;
    }
    .wrap { max-width: 920px; margin: 0 auto; display: flex; flex-direction: column; gap: 18px; }
    .hero {
      display: flex; align-items: center; justify-content: space-between; gap: 16px;
      padding: 20px 22px; border-radius: 20px;
      background: linear-gradient(135deg, rgba(33, 27, 56, 0.92), rgba(24, 20, 41, 0.92));
      border: 1px solid var(--border); box-shadow: 0 14px 40px rgba(0, 0, 0, 0.34);
    }
    .hero-left { display: flex; align-items: center; gap: 16px; }
    .hero-actions { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; justify-content: flex-end; }
    #btn-lang { padding: 5px 10px; border-radius: 999px; white-space: nowrap; }
    @media (max-width: 560px) {
      .hero { flex-wrap: wrap; }
      .hero-actions { justify-content: flex-start; }
    }
    .avatar { width: 56px; height: 56px; border-radius: 16px; object-fit: cover; border: 1.5px solid rgba(166, 140, 255, 0.55); }
    .title { font-size: 20px; font-weight: 700; }
    .subtitle { font-size: 13px; color: var(--muted); margin-top: 2px; }
    .badge {
      display: inline-flex; align-items: center; gap: 8px; padding: 7px 14px; border-radius: 999px;
      font-size: 13px; font-weight: 600; background: rgba(52, 211, 153, 0.14); color: var(--ok);
      border: 1px solid rgba(52, 211, 153, 0.3); white-space: nowrap;
    }
    .badge.warn { background: rgba(251, 191, 36, 0.14); color: var(--warn); border-color: rgba(251, 191, 36, 0.3); }
    .dot { width: 8px; height: 8px; border-radius: 50%; background: currentColor; box-shadow: 0 0 10px currentColor; }
    .stats { display: grid; grid-template-columns: repeat(5, minmax(0, 1fr)); gap: 12px; }
    @media (max-width: 760px) { .stats { grid-template-columns: repeat(2, 1fr); } }
    @media (max-width: 760px) { .stat:last-child { grid-column: 1 / -1; } }
    .stat { background: var(--card); border: 1px solid var(--border); border-radius: 16px; padding: 14px 16px; }
    .stat-label { font-size: 12px; color: var(--muted); }
    .stat-val { font-size: 15px; font-weight: 600; margin-top: 4px; word-break: break-all; }
    .grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; }
    @media (max-width: 760px) { .grid { grid-template-columns: 1fr; } }
    .card {
      background: var(--card); border: 1px solid var(--border);
      border-radius: 20px; padding: 20px; display: flex; flex-direction: column; gap: 14px;
    }
    .card h2 { font-size: 16px; font-weight: 650; display: flex; align-items: center; justify-content: space-between; }
    .tag { font-size: 11px; font-weight: 600; padding: 3px 9px; border-radius: 999px; background: rgba(166, 140, 255, 0.16); color: var(--accent); }
    .qr-row { display: flex; gap: 16px; align-items: center; }
    @media (max-width: 480px) { .qr-row { flex-direction: column; align-items: stretch; } }
    .qr-box {
      width: 168px; height: 168px; border-radius: 16px; background: #fff; color: #282144; padding: 8px;
      display: flex; align-items: center; justify-content: center; flex-shrink: 0;
    }
    .qr-box svg { width: 100%; height: 100%; display: block; }
    .qr-info { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 10px; }
    .desc { font-size: 13px; color: var(--muted); }
    .url-box {
      font-family: ui-monospace, SFMono-Regular, Consolas, monospace; font-size: 11.5px; color: #dcd4ff;
      background: rgba(10, 8, 20, 0.72); border: 1px solid var(--border); border-radius: 10px;
      padding: 8px 10px; word-break: break-all; max-height: 66px; overflow: auto;
    }
    .actions { display: flex; flex-wrap: wrap; gap: 8px; }
    button, .btn {
      appearance: none; border: 1px solid var(--border); background: var(--card-hi); color: var(--text);
      font-size: 13px; font-weight: 500; padding: 8px 14px; border-radius: 11px; cursor: pointer;
      text-decoration: none; display: inline-flex; align-items: center; gap: 6px;
    }
    button.primary, .btn.primary { background: linear-gradient(135deg, #6547cc, #8565eb); border-color: transparent; color: #fff; }
    button:disabled { cursor: default; opacity: .55; }
    .connection-modes {
      align-self: center; display: flex; gap: 4px; padding: 4px; border-radius: 14px;
      background: var(--card); border: 1px solid var(--border);
    }
    .connection-modes button { justify-content: center; border-color: transparent; background: transparent; color: var(--muted); }
    .connection-modes button[aria-pressed="true"] { background: var(--card-hi); border-color: var(--border); color: var(--text); }
    .lan-settings { flex-direction: row; justify-content: space-between; align-items: center; flex-wrap: wrap; }
    .lan-settings .desc { margin-top: 4px; }
    .lan-settings.lan-callout { background: rgba(251, 191, 36, 0.08); border-color: rgba(251, 191, 36, 0.4); }
    .toast {
      position: fixed; top: 20px; left: 50%; transform: translateX(-50%) translateY(-16px);
      background: #282144; color: #fff; border: 1px solid rgba(166, 140, 255, 0.4);
      padding: 8px 18px; border-radius: 999px; font-size: 13px; opacity: 0; pointer-events: none; transition: all 0.2s ease;
    }
    .toast.show { opacity: 1; transform: translateX(-50%) translateY(0); }
  </style>
</head>
<body>
  <div class="wrap">
    <div class="hero">
      <div class="hero-left">
        <img class="avatar" src="/api/avatar" alt="${safeName}" />
        <div>
          <div class="title"><span id="botName">${safeName}</span> · <span data-i18n="heading">FloatNeko 连接中心</span></div>
          <div class="subtitle" data-i18n="subtitle">通过 Tailscale 或局域网将 FloatNeko Android 应用连接到电脑上的 Antigravity CLI。</div>
        </div>
      </div>
      <div class="hero-actions">
        <div id="statusBadge" class="badge warn"><span class="dot"></span><span id="statusText">检测中…</span></div>
        <button type="button" id="btn-lang" lang="en">EN</button>
      </div>
    </div>
    <div class="stats">
      <div class="stat"><div class="stat-label" data-i18n="tailscaleLabel">Tailscale 地址</div><div class="stat-val" id="tailscaleVal">检测中…</div></div>
      <div class="stat"><div class="stat-label" data-i18n="lanLabel">局域网地址</div><div class="stat-val" id="lanVal">检测中…</div></div>
      <div class="stat"><div class="stat-label" data-i18n="clientsLabel">已连接手机</div><div class="stat-val" id="clientsVal">—</div></div>
      <div class="stat"><div class="stat-label">Antigravity CLI</div><div class="stat-val" id="agyVal">检测中…</div></div>
      <div class="stat"><div class="stat-label" data-i18n="apkLabel">APK 安装包</div><div class="stat-val" id="apkVal">检测中…</div></div>
    </div>
    <div class="connection-modes" id="connectionModes" role="group" aria-label="连接方式">
      <button type="button" data-conn-mode="tailscale" data-i18n="tailscaleMode" aria-pressed="true">Tailscale 远程</button>
      <button type="button" data-conn-mode="lan" data-i18n="lanMode" aria-pressed="false">局域网直连 (LAN)</button>
    </div>
    <section class="card lan-settings" id="lanSettings" aria-labelledby="lanTitle">
      <div>
        <h2 id="lanTitle" data-i18n="lanHeading">局域网访问</h2>
        <p class="desc" id="lanStatus"></p>
      </div>
      <button type="button" id="toggleLanBtn" disabled>开启局域网访问</button>
    </section>
    <div class="grid">
      <div class="card">
        <h2><span data-i18n="pairHeading">手机 App 扫码配对</span><span class="tag" id="pairTag">Tailscale</span></h2>
        <div class="qr-row">
          <div class="qr-box" id="pairQr">加载中</div>
          <div class="qr-info">
            <div class="desc" data-i18n="pairHelp">在手机 App 中点击「扫码配对电脑」，然后扫描二维码，或复制下方链接。</div>
            <div class="url-box" id="pairUrl">加载中…</div>
            <div class="actions">
              <button type="button" class="primary" id="copyPairBtn" data-i18n="copyPair">复制配对链接</button>
              <button type="button" id="copyTokenBtn" data-i18n="copyToken">复制配对令牌</button>
            </div>
          </div>
        </div>
      </div>
      <div class="card">
        <h2><span data-i18n="apkHeading">安装 Android 应用</span><span class="tag" id="apkTag">Tailscale</span></h2>
        <div class="qr-row">
          <div class="qr-box" id="apkQr">加载中</div>
          <div class="qr-info">
            <div class="desc" id="apkHelp">在手机上开启 Tailscale，然后扫码下载并安装 Android 应用。</div>
            <div class="url-box" id="apkUrl">加载中…</div>
            <div class="actions">
              <button type="button" class="primary" id="copyApkBtn" data-i18n="copyApk">复制下载链接</button>
              <a class="btn" id="downloadApkBtn" data-i18n="downloadApk">下载 APK 到电脑</a>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
  <div id="toast" class="toast" role="status"></div>
  <script>
    const I18N = {
      zh: {
        switchLanguage: '切换为英语',
        pageTitle: 'FloatNeko 网关',
        heading: 'FloatNeko 连接中心',
        subtitle: '通过 Tailscale 或局域网将 FloatNeko Android 应用连接到电脑上的 Antigravity CLI。',
        tailscaleLabel: 'Tailscale 地址',
        lanLabel: '局域网地址',
        connectionMode: '连接方式',
        tailscaleMode: 'Tailscale 远程',
        lanMode: '局域网直连 (LAN)',
        noLanIp: '未检测到局域网 IPv4 地址。',
        clientsLabel: '已连接手机',
        apkLabel: 'APK 安装包',
        pairHeading: '手机 App 扫码配对',
        pairHelp: '在手机 App 中点击「扫码配对电脑」，然后扫描二维码，或复制下方链接。',
        copyPair: '复制配对链接',
        copyToken: '复制配对令牌',
        apkHeading: '安装 Android 应用',
        apkHelp: '在手机上开启 Tailscale，然后扫码下载并安装 Android 应用。',
        lanApkHelp: '将手机连接到与电脑相同的局域网，然后扫码下载并安装 Android 应用。',
        copyApk: '复制下载链接',
        downloadApk: '下载 APK 到电脑',
        lanHeading: '局域网访问',
        lanOn: '已开启。同一局域网中的设备可以使用配对令牌连接。',
        lanOff: '已关闭。仅允许本机和 Tailscale 访问。',
        lanPrompt: '局域网访问已关闭。请开启后再通过校园或家庭网络连接。',
        enableLan: '开启局域网访问',
        disableLan: '关闭局域网访问',
        savingLan: '正在保存…',
        lanEnabled: '已开启局域网访问。',
        lanDisabled: '已关闭局域网访问。',
        lanSaveFailed: '无法保存局域网访问设置。',
        checking: '检测中…',
        loading: '加载中…',
        unavailable: '暂不可用',
        statusFailed: '无法读取网关状态',
        online: 'Tailscale 网关在线',
        waiting: '等待 Tailscale 上线',
        lanOnline: '局域网网关在线',
        lanOffline: '局域网访问已关闭',
        localAddress: '仅本机：',
        clientCount: (count) => count + ' 台',
        agyReady: '已连接待命',
        agyInstalled: '已安装（按需启动）',
        agyMissing: '未检测到 agy',
        apkMissing: '未内置 APK',
        copyEmpty: '没有可复制的内容。',
        copiedPair: '已复制配对链接。',
        copiedToken: '已复制配对令牌。',
        copiedApk: '已复制 APK 下载链接。',
        copyFailed: '复制失败，请手动选择并复制。',
      },
      en: {
        switchLanguage: 'Switch to Simplified Chinese',
        pageTitle: 'FloatNeko Gateway',
        heading: 'FloatNeko Connection Center',
        subtitle: 'Connect the FloatNeko Android app to Antigravity CLI on your computer over Tailscale or your local network.',
        tailscaleLabel: 'Tailscale address',
        lanLabel: 'LAN address',
        connectionMode: 'Connection mode',
        tailscaleMode: 'Tailscale remote',
        lanMode: 'Direct LAN',
        noLanIp: 'No LAN IPv4 address detected.',
        clientsLabel: 'Connected phones',
        apkLabel: 'APK package',
        pairHeading: 'Pair the mobile app',
        pairHelp: 'In the mobile app, tap “Scan to pair with desktop” and scan this QR code, or copy the link below.',
        copyPair: 'Copy pairing link',
        copyToken: 'Copy pairing token',
        apkHeading: 'Install the Android app',
        apkHelp: 'Enable Tailscale on your phone, then scan the QR code to download and install the Android app.',
        lanApkHelp: 'Connect your phone to the same local network as your computer, then scan to download and install the Android app.',
        copyApk: 'Copy download link',
        downloadApk: 'Download APK to computer',
        lanHeading: 'LAN access',
        lanOn: 'Enabled. Devices on the local network can connect with a pairing token.',
        lanOff: 'Disabled. Access is limited to this computer and Tailscale.',
        lanPrompt: 'LAN access is off. Enable it to connect over your campus or home network.',
        enableLan: 'Enable LAN access',
        disableLan: 'Disable LAN access',
        savingLan: 'Saving…',
        lanEnabled: 'LAN access enabled.',
        lanDisabled: 'LAN access disabled.',
        lanSaveFailed: 'Unable to save the LAN access setting.',
        checking: 'Checking…',
        loading: 'Loading…',
        unavailable: 'Unavailable',
        statusFailed: 'Unable to read gateway status',
        online: 'Tailscale gateway online',
        waiting: 'Waiting for Tailscale',
        lanOnline: 'LAN gateway online',
        lanOffline: 'LAN access is off',
        localAddress: 'Local only: ',
        clientCount: (count) => String(count),
        agyReady: 'Connected and ready',
        agyInstalled: 'Installed (starts on demand)',
        agyMissing: 'agy not detected',
        apkMissing: 'No bundled APK',
        copyEmpty: 'There is nothing to copy.',
        copiedPair: 'Pairing link copied.',
        copiedToken: 'Pairing token copied.',
        copiedApk: 'APK download link copied.',
        copyFailed: 'Copy failed. Select and copy the text manually.',
      },
    };

    const LANG_KEY = 'floatneko_desktop_lang';
    const CONN_MODE_KEY = 'floatneko_desktop_conn_mode';
    let lang = navigator.language?.toLowerCase().startsWith('zh') ? 'zh' : 'en';
    let connMode = 'tailscale';
    try {
      const saved = localStorage.getItem(LANG_KEY);
      if (saved === 'zh' || saved === 'en') lang = saved;
      if (localStorage.getItem(CONN_MODE_KEY) === 'lan') connMode = 'lan';
    } catch {}

    let latest = null;
    let statusFailed = false;
    let polling = false;
    let savingLan = false;
    let lanRevision = 0;
    const $ = (id) => document.getElementById(id);
    const modeButtons = document.querySelectorAll('[data-conn-mode]');
    const renderedQr = new Map();
    let toastTimer = null;
    let toastKey = null;

    function showToast(key) {
      toastKey = key;
      const el = $('toast');
      el.textContent = I18N[lang][key];
      el.classList.add('show');
      clearTimeout(toastTimer);
      toastTimer = setTimeout(() => {
        toastKey = null;
        el.classList.remove('show');
        el.textContent = '';
      }, 2200);
    }

    async function copyText(text, key) {
      if (!text) return showToast('copyEmpty');
      try {
        await navigator.clipboard.writeText(text);
        showToast(key);
      } catch {
        const field = document.createElement('textarea');
        field.value = text;
        document.body.appendChild(field);
        field.select();
        try {
          showToast(document.execCommand('copy') ? key : 'copyFailed');
        } catch {
          showToast('copyFailed');
        } finally {
          field.remove();
        }
      }
    }

    function connectionLinks() {
      return connMode === 'lan'
        ? { pairUrl: latest?.lanPairUrl, apkUrl: latest?.lanApkUrl, pairQr: latest?.lanPairQrSvg, apkQr: latest?.lanApkQrSvg }
        : { pairUrl: latest?.pairUrl, apkUrl: latest?.apkUrl, pairQr: latest?.pairQrSvg, apkQr: latest?.apkQrSvg };
    }

    function renderConnection() {
      const strings = I18N[lang];
      const isLan = connMode === 'lan';
      const links = connectionLinks();
      const fallback = !latest ? (statusFailed ? strings.unavailable : strings.loading)
        : isLan && !latest.lanIp ? strings.noLanIp : strings.unavailable;
      for (const button of modeButtons) button.setAttribute('aria-pressed', button.dataset.connMode === connMode);
      for (const name of ['pair', 'apk']) {
        const svg = links[name + 'Qr'] || '';
        const qr = $(name + 'Qr');
        if (renderedQr.get(name) !== svg) {
          qr.innerHTML = svg;
          renderedQr.set(name, svg);
        }
        qr.hidden = !svg;
        $(name + 'Url').textContent = links[name + 'Url'] || fallback;
        $(name + 'Tag').textContent = isLan ? 'LAN' : 'Tailscale';
      }
      $('copyPairBtn').disabled = !links.pairUrl;
      $('copyApkBtn').disabled = !links.apkUrl;
      $('copyTokenBtn').disabled = !latest?.token;
      $('apkHelp').textContent = isLan ? strings.lanApkHelp : strings.apkHelp;
    }

    function renderStatus() {
      const strings = I18N[lang];
      const isLan = connMode === 'lan';
      const allowLan = latest?.allowLanAccess;
      const online = isLan ? Boolean(latest?.lanIp && allowLan) : Boolean(latest?.tailscaleIp);
      const connectionStatus = isLan
        ? (online ? strings.lanOnline : latest?.lanIp ? strings.lanOffline : strings.unavailable)
        : (online ? strings.online : strings.waiting);
      $('statusBadge').className = online && !statusFailed ? 'badge' : 'badge warn';
      $('statusText').textContent = statusFailed ? strings.statusFailed
        : !latest ? strings.checking : connectionStatus;

      if (latest) {
        $('tailscaleVal').textContent = latest.tailscaleIp
          ? latest.tailscaleIp + ':' + latest.port : strings.localAddress + '127.0.0.1:' + latest.port;
        $('lanVal').textContent = latest.lanIp ? latest.lanIp + ':' + latest.port : strings.unavailable;
        $('clientsVal').textContent = strings.clientCount(latest.connectedClients);
        $('agyVal').textContent = latest.agyInstalled
          ? (latest.agyReady ? strings.agyReady : strings.agyInstalled) : strings.agyMissing;
        $('apkVal').textContent = latest.apk.exists
          ? 'v' + (latest.apk.versionName || '1.0') + ' · ' + (latest.apk.sizeBytes / 1048576).toFixed(2) + ' MB'
          : strings.apkMissing;
      } else {
        const status = statusFailed ? strings.unavailable : strings.checking;
        for (const id of ['tailscaleVal', 'lanVal', 'agyVal', 'apkVal']) $(id).textContent = status;
      }

      const lanKnown = typeof allowLan === 'boolean' && !statusFailed;
      const showLanPrompt = isLan && lanKnown && !allowLan;
      $('lanStatus').textContent = !lanKnown ? (statusFailed || latest ? strings.unavailable : strings.checking)
        : allowLan ? strings.lanOn : showLanPrompt ? strings.lanPrompt : strings.lanOff;
      $('lanSettings').classList.toggle('lan-callout', showLanPrompt);
      $('toggleLanBtn').classList.toggle('primary', showLanPrompt);
      $('toggleLanBtn').disabled = savingLan || !lanKnown;
      $('toggleLanBtn').textContent = savingLan ? strings.savingLan : allowLan ? strings.disableLan : strings.enableLan;
      renderConnection();
    }

    function applyTranslations() {
      const strings = I18N[lang];
      document.documentElement.lang = lang === 'zh' ? 'zh-CN' : 'en';
      document.title = $('botName').textContent + ' · ' + strings.pageTitle;
      document.querySelectorAll('[data-i18n]').forEach((el) => {
        el.textContent = strings[el.dataset.i18n];
      });
      const toggle = $('btn-lang');
      toggle.textContent = lang === 'zh' ? 'EN' : '中文';
      toggle.lang = lang === 'zh' ? 'en' : 'zh-CN';
      toggle.setAttribute('aria-label', strings.switchLanguage);
      $('connectionModes').setAttribute('aria-label', strings.connectionMode);
      renderStatus();
      if (toastKey) $('toast').textContent = strings[toastKey];
    }

    async function loadStatus() {
      if (polling || savingLan) return;
      polling = true;
      const revision = lanRevision;
      try {
        const res = await fetch('/api/desktop/status', { cache: 'no-store' });
        if (!res.ok) throw new Error('HTTP ' + res.status);
        const data = await res.json();
        if (revision !== lanRevision) return;
        latest = data;
        statusFailed = false;
        $('downloadApkBtn').href = data.localApkUrl;
      } catch {
        if (revision === lanRevision) statusFailed = true;
      } finally {
        polling = false;
        renderStatus();
      }
    }

    async function toggleLan() {
      if ($('toggleLanBtn').disabled) return;
      savingLan = true;
      lanRevision++;
      renderStatus();
      try {
        const res = await fetch('/api/desktop/config', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ allowLanAccess: !latest.allowLanAccess }),
        });
        if (!res.ok) throw new Error('HTTP ' + res.status);
        const data = await res.json();
        if (typeof data.allowLanAccess !== 'boolean') throw new Error('Missing LAN status');
        latest.allowLanAccess = data.allowLanAccess;
        showToast(data.allowLanAccess ? 'lanEnabled' : 'lanDisabled');
      } catch {
        showToast('lanSaveFailed');
      } finally {
        savingLan = false;
        renderStatus();
      }
    }

    $('btn-lang').addEventListener('click', () => {
      lang = lang === 'zh' ? 'en' : 'zh';
      try { localStorage.setItem(LANG_KEY, lang); } catch {}
      applyTranslations();
    });
    for (const button of modeButtons) {
      button.addEventListener('click', () => {
        connMode = button.dataset.connMode;
        try { localStorage.setItem(CONN_MODE_KEY, connMode); } catch {}
        renderStatus();
      });
    }
    $('toggleLanBtn').addEventListener('click', toggleLan);
    $('copyPairBtn').addEventListener('click', () => copyText(connectionLinks().pairUrl, 'copiedPair'));
    $('copyTokenBtn').addEventListener('click', () => copyText(latest?.token, 'copiedToken'));
    $('copyApkBtn').addEventListener('click', () => copyText(connectionLinks().apkUrl, 'copiedApk'));
    applyTranslations();
    loadStatus();
    setInterval(loadStatus, 5000);
  </script>
</body>
</html>`;
}
