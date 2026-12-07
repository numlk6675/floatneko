<div align="center">
  <img src="./plugin/assets/logo.png" alt="FloatNeko Logo" width="112" />
  <h1>FloatNeko</h1>
  <p>Self-hosted Tailscale / LAN mobile gateway, Antigravity IDE side-pane plugin, and native Jetpack Compose Android client for <code>agy acp</code>.</p>
  <p>
    <strong>English</strong> ·
    <a href="./README.zh-CN.md">简体中文</a> ·
    <a href="./QUICK_START.md">Quick Start Guide</a> ·
    <a href="./快速上手指南.md">中文快速上手指南</a> ·
    <a href="./docs/PERSONA_EXTENSION_API.md">Persona Extension API</a> ·
    <a href="https://github.com/numlk6675/floatneko/releases">Releases</a> ·
    <a href="./LICENSE">MIT License</a>
  </p>
</div>

---

**FloatNeko** runs its gateway locally on your PC and bridges your Android phone to your local **Antigravity CLI (`agy acp`)** over **Tailscale** (which may fall back to Tailscale's end-to-end encrypted DERP relays when a direct connection is unavailable) or an optional trusted **LAN** — without hosting your chats on any FloatNeko cloud server. It also includes real-time desktop completion alerts, bidirectional file transfer, and an open extension API for custom personas, avatars, and stickers.

## Demo video

https://github.com/user-attachments/assets/f34ae7cc-6021-4c53-b94d-c0988046fa52

## Screenshots

<table align="center">
  <tr>
    <td align="center"><img src="./docs/images/demo-chat.png" alt="FloatNeko Chat and File Cards" width="250" /></td>
    <td align="center"><img src="./docs/images/demo-chat-settings.png" alt="FloatNeko Model and Thinking Level" width="250" /></td>
    <td align="center"><img src="./docs/images/demo-workbench.png" alt="FloatNeko Desktop Notices and To-Do" width="250" /></td>
  </tr>
  <tr>
    <td align="center"><strong>Chat, Code &amp; File Cards</strong></td>
    <td align="center"><strong>Model &amp; Thinking Level</strong></td>
    <td align="center"><strong>Notices &amp; Synced To-Do</strong></td>
  </tr>
</table>

<p align="center"><em>Captured from the FloatNeko v0.9.2 release APK on an Android 15 emulator using sample data.</em></p>

## Architecture

```mermaid
flowchart LR
  Phone["Android Client<br/>(com.floatneko.mobile, Jetpack Compose)"]
  Net["Tailscale Mesh (100.64.0.0/10)<br/>or Optional Trusted LAN"]
  GW["Local Gateway (Node.js 22.13+)<br/>Express 5 + WebSocket + node:sqlite"]
  ACP["Antigravity CLI (agy acp)"]
  IDE["Antigravity IDE Side Pane<br/>& Stop Hook (notify-completion.mjs)"]
  Ext["External Persona Plugin<br/>(HTTP / persona.json)"]

  Phone <-->|"HTTP + WS + Bearer Token"| Net
  Net <--> GW
  GW <-->|"ACP SDK"| ACP
  IDE <-->|"127.0.0.1 Only"| GW
  Ext -.->|"Hot Reload"| GW
```

## Features

### Native Jetpack Compose Android Client (`com.floatneko.mobile`)
- **Fluid Compose UI**: Telegram-inspired layout with 3 built-in themes (**Dusk**, **Telegram**, **Day**), bilingual **ZH / EN** switcher, soft bubble sound effects, smooth gesture drawer, swipe-to-reply, and delivery receipts.
- **Background Connectivity & In-App Updates**: Foreground keep-alive service for timely notifications and one-tap APK updates fetched directly from your desktop gateway (`/api/apk`).

### Live Streaming, Barge-In & Per-Chat Control
- **Real-Time ACP Streaming**: Token-by-token streaming with optional casual multi-bubble splitting (`segmentedChat`) and instant interrupt-send (barge-in) while a response is generating.
- **Per-Chat Runtime Controls**: Switch **model**, **thinking level**, **permission mode** (`default` / `acceptEdits` / `auto` / `plan`), working directory (`cwd`), and custom system prompt per chat.
- **Interactive Tool Approval**: High-risk tool invocations can prompt for explicit approval directly on your phone.

### Desktop Workbench & Completion Alerts
- **IDE Side Pane**: Manage gateway startup, Windows auto-start, Tailscale / LAN pairing QR codes, APK install QR code, sessions, persona mode, and manual file push from inside Antigravity IDE.
- **Stop Hook Notifications & Synced To-Dos**: `plugin/scripts/notify-completion.mjs` hooks Antigravity's `Stop` event to push desktop task completion/error alerts straight to your phone and side pane, with real-time synchronized **To-Do** notes and one-tap alert-to-todo conversion.

### Bidirectional Files & Animated Media
- **Phone → PC**: Upload photos, animated GIFs (`coil-gif`), PDFs, code, archives, audio, and video up to **25 MB** via raw binary upload (`/api/upload-raw`).
- **PC → Phone**: Let the assistant or side pane push local, generated, or remote-fetched files up to **50 MB** to your phone with inline preview, save-to-gallery, or download to `Download/FloatNeko`.

### Open Persona & Appearance Extension API
- Any external Antigravity plugin can inject custom `botName`, `avatarPath` / `avatarBase64`, `stickersDir`, `systemPrompt`, `casualStylePrompt`, and `cwd` via `POST http://127.0.0.1:8787/api/extensions/persona` or `~/.gemini/config/floatneko/persona.json`.
- Changes hot-reload immediately and broadcast `persona_updated` over WebSocket so connected phones refresh their name, avatar, and sticker drawer without restarting the gateway.
- See [docs/PERSONA_EXTENSION_API.md](./docs/PERSONA_EXTENSION_API.md) for the full specification.

### Security by Default
- **Strict Network Allowlist**: Accepts only loopback (`127.0.0.1` / `::1`) and Tailscale addresses (`100.64.0.0/10`, `fd7a:115c:a1e0::/48`) by default; private LAN access (`allowLanAccess`) is opt-in.
- **256-Bit Pairing Token**: Locally generated 32-byte hex token verified with constant-time comparison (`crypto.timingSafeEqual`), paired with per-IP auth failure rate limiting and one-click token rotation that immediately disconnects existing clients.
- **Local-Only Desktop Control & SSRF Protection**: Desktop management endpoints (`/desktop`, `/api/desktop/*`) reject non-loopback requests, and outbound remote file fetching blocks loopback, private, link-local, CGNAT, and metadata IP ranges.

## Prerequisites

1. **Antigravity CLI (`agy`)**:
   - Installed and callable from your terminal (`agy --version` succeeds).
   - Signed in to your Antigravity account on this PC before starting mobile sessions.
2. **Node.js `>= 22.13.0`** (LTS) with unflagged built-in `node:sqlite` support (`node -v`).
3. **Android 8.0+ (API 26+)** device.
4. **Network (choose one)**:
   - **Tailscale (Recommended)**: Installed and logged into the same Tailscale account on both PC and Android.
   - **Local LAN**: PC and Android on the same trusted Wi-Fi, with **Allow LAN Access** enabled in the FloatNeko side pane.

## Quick Start (Windows)

For a dedicated step-by-step walkthrough, see [QUICK_START.md](./QUICK_START.md) (English) or [快速上手指南.md](./快速上手指南.md) (中文).

### Option A: Install from GitHub Release (Recommended)

1. Download **`floatneko-v0.9.2-friend-pack.zip`** from the [Releases](https://github.com/numlk6675/floatneko/releases) page and extract it to any folder.
2. Open PowerShell in the extracted folder and run:
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\install-plugin.ps1
   ```
   The script verifies Node.js 22.13+ (`node:sqlite`), copies the plugin to `~/.gemini/config/plugins/floatneko`, pins the resolved `node.exe` path into `sidecar.json`, and installs production gateway dependencies.
3. Reload or restart **Antigravity IDE**, enable **FloatNeko** in Plugins, open the **FloatNeko** side pane, and click **Start Gateway** (ready when the status turns green **Online** and the pairing QR code appears).
4. Install **`floatneko-v0.9.2.apk`** on your phone (scan the APK QR code in the side pane when the gateway has an APK bundled—such as `friend-pack.zip`—or sideload the APK from Releases), then scan the **Pairing QR code** inside the app.

### Option B: Install from Source Checkout

```powershell
git clone https://github.com/numlk6675/floatneko.git
cd floatneko
cd plugin\gateway
npm install
npm run build
cd ..\..
powershell -ExecutionPolicy Bypass -File .\install-plugin.ps1
```

> - `install-plugin.ps1` only triggers an automatic TypeScript build when `dist\index.js` is missing in the **installed target directory** (`~/.gemini/config/plugins/floatneko/gateway/`). Always run `npm run build` in your source checkout before reinstalling over an existing installation so you do not keep running an older gateway bundle.
> - A source checkout does not include a prebuilt APK in `plugin/assets/`; download `floatneko-v0.9.2.apk` separately from [Releases](https://github.com/numlk6675/floatneko/releases) or build it from `android/` below.

## Configuration & Environment Variables

Persistent gateway data is stored by default in `~/.gemini/config/floatneko/`:
- `config.json` — gateway settings & 256-bit pairing token
- `chat.db` — SQLite (WAL) database for chats, messages, desktop events, and to-dos
- `persona.json` — optional external persona override
- `uploads/` — uploaded & outbound file staging

Optional environment variable overrides (for standalone gateway runs):

> **Note for Antigravity IDE side-pane users**: `PORT` and `DATA_DIR` only affect the gateway process directly; the IDE side-pane launcher (`plugin/sidecars/launcher/main.mjs`) reads its target port from `~/.gemini/config/floatneko/config.json`. To change the port in a standard side-pane installation, **stop the gateway first**, edit `port` in `~/.gemini/config/floatneko/config.json`, and then start the gateway again (editing `port` while running can leave the previous gateway process active).

| Variable | Default | Description |
| --- | --- | --- |
| `DATA_DIR` | `~/.gemini/config/floatneko` | Directory for `config.json`, `chat.db`, `persona.json`, and uploads (gateway process only; side pane reads default path) |
| `PORT` | `8787` | Gateway HTTP & WebSocket port (for side-pane usage: stop gateway, edit `port` in `config.json`, then start again) |
| `HOST` | `0.0.0.0` | Listen address (network allowlist still enforces loopback / Tailscale / optional LAN) |
| `PAIR_TOKEN` | Auto-generated in `config.json` | 64-char hex pairing token override |
| `BOT_NAME` | `FloatNeko` | Default assistant display name |
| `DEFAULT_CWD` | User home directory | Default working directory for new chats |
| `AGY_PATH` | Auto-detected | Explicit path to `agy` / `agy.exe` |
| `PROXY_URL` | *(empty)* | Proxy URL injected as `HTTP_PROXY` / `HTTPS_PROXY` / `ALL_PROXY` for the spawned `agy acp` process (when not already set in env) |
| `ALLOW_LAN_ACCESS` | `false` | Set `true` to allow RFC 1918 / link-local LAN clients |
| `AGY_AUTO_APPROVE_ALL` | `false` | Set `true` to auto-approve all ACP tool requests (use with caution) |
| `STICKERS_DIR` | Optional auto-detect | Directory of `NN-Name.(png\|jpg\|webp\|gif)` stickers |
| `AVATAR_PATH` | `plugin/assets/logo.png` | Default assistant avatar image path |

## Repository Layout

```text
floatneko/
├── android/                         # Native Jetpack Compose Android client (Kotlin, API 26–35)
│   └── app/src/main/java/com/floatneko/mobile/
├── plugin/
│   ├── plugin.json                  # Antigravity plugin manifest
│   ├── hooks.json                   # Stop hook registration for completion notifications
│   ├── assets/                      # Logo (and optional staged floatneko.apk / apk-meta.json)
│   ├── gateway/                     # Node.js + TypeScript gateway (Express 5, ws, node:sqlite, ACP SDK)
│   │   ├── src/                     # Core gateway modules
│   │   └── test/                    # Unit & ACP integration tests
│   ├── scripts/                     # Gateway launcher & Stop hook notifier
│   └── sidecars/launcher/           # Antigravity IDE side-pane web UI
├── docs/
│   ├── images/                      # Release showcase screenshots (Android 15 emulator)
│   └── PERSONA_EXTENSION_API.md     # External persona / avatar / sticker extension protocol
├── install-plugin.ps1               # Windows one-click plugin installer
├── README.md                        # English project homepage
├── README.zh-CN.md                  # Simplified Chinese project homepage
├── QUICK_START.md                   # English 4-step setup guide
├── 快速上手指南.md                  # Chinese 4-step setup guide
└── LICENSE                          # MIT
```

## Development & Building from Source

### Gateway (Node.js 22.13+ / TypeScript)

```powershell
cd plugin\gateway
npm install
npm run typecheck
npm run build
npm test
```

For hot-reload development:

```powershell
npm run dev
```

### Android Client (JDK 17 + Android SDK 35)

Set `ANDROID_HOME` (or `android/local.properties`) and run inside `android/`:

```powershell
.\gradlew.bat :app:assembleRelease
```

Release signing reads `FLOATNEKO_KEYSTORE_FILE`, `FLOATNEKO_KEYSTORE_PASSWORD`, `FLOATNEKO_KEY_ALIAS`, and `FLOATNEKO_KEY_PASSWORD` from environment variables (falling back to the local debug keystore when unset). Keep a consistent keystore across releases so installed clients can upgrade in-place via `/api/apk`.

To enable in-app APK distribution from your own build, place the built APK at `plugin/assets/floatneko.apk` alongside `plugin/assets/apk-meta.json` (`{"versionCode": 8, "versionName": "0.9.2"}`) before running `install-plugin.ps1`.

## Troubleshooting

- **Gateway shows Online, but phone cannot connect**: Verify both devices are signed into the same Tailscale account (or enable **Allow LAN Access** for same-Wi-Fi LAN) and allow inbound TCP port `8787` (or `node.exe`) in Windows Firewall.
- **`node:sqlite` unsupported error during install**: Upgrade Node.js to **22.13.0 or newer** (LTS) and reopen PowerShell before re-running `install-plugin.ps1`.
- **Port `8787` conflict**: Disable any legacy `antigravity-mobile` plugin, or **stop the gateway first**, change `port` in `~/.gemini/config/floatneko/config.json`, and start the gateway again.
- **Android says "App not installed" when upgrading**: If you confirmed a signing-key mismatch with the existing installation, prefer installing a build signed with the same keystore to upgrade in-place; if you choose to uninstall the previous version first, you will need to scan the pairing QR code again after reinstalling.

## License

[MIT](./LICENSE)
