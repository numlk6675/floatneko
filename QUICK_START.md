# FloatNeko Quick Start Guide (4 Steps to Connect Your Phone to Antigravity)

**FloatNeko** runs its gateway locally on your PC so you can connect your Android phone to your local **Antigravity CLI (`agy`)** in minutes over **Tailscale** (which may fall back to Tailscale's end-to-end encrypted DERP relays when a direct connection is unavailable) or an optional trusted **LAN**, without hosting your chats on any FloatNeko cloud server.

> English README: [README.md](./README.md) · 中文主页：[README.zh-CN.md](./README.zh-CN.md) · 中文指南：[快速上手指南.md](./快速上手指南.md) · Extension API: [docs/PERSONA_EXTENSION_API.md](./docs/PERSONA_EXTENSION_API.md)

---

## Prerequisites (Check These 4 Items First)

1. **Antigravity CLI (`agy`) is installed**: Running `agy --version` in your terminal prints a valid version.
2. **Antigravity CLI (`agy`) is signed in**: Complete your Antigravity account login on this PC before starting mobile sessions.
3. **Node.js `>= 22.13.0` (LTS recommended)**: Running `node -v` confirms `>= v22.13.0` (required for unflagged built-in `node:sqlite`; the Windows install script also needs internet access for `npm install`).
4. **Network (choose one)**:
   - **Tailscale (Recommended, works across networks)**: Install Tailscale and sign in to the same account on both PC and Android (<https://tailscale.com/download>).
   - **Trusted Local LAN**: Keep PC and Android on the same trusted Wi-Fi, then switch to **LAN** and enable **Allow LAN Access** in the side pane.

---

## Which Release Asset Should I Download?

Each version on the [Releases](https://github.com/numlk6675/floatneko/releases) page provides two packages:

- **`floatneko-v0.9.2-friend-pack.zip` (Recommended for first-time setup)**: Ready-to-use bundle containing `install-plugin.ps1`, the prebuilt desktop gateway plugin, documentation, and the bundled Android APK (enables QR-code APK download right from the side pane).
- **`floatneko-v0.9.2.apk` (Android app only)**: Standalone APK for sideloading onto your phone or manual in-place upgrades.

---

## Step 1: Install the FloatNeko Plugin

1. Extract `floatneko-v0.9.2-friend-pack.zip` to any folder.
   > If you are installing or reinstalling from a source checkout, run `npm install` and `npm run build` inside `plugin\gateway` first so the installer does not keep running an older `dist\index.js` in the installed target directory. Source checkouts do not bundle an APK; download `floatneko-v0.9.2.apk` separately from Releases or build it from `android/`.
2. Open PowerShell in that folder and run:
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\install-plugin.ps1
   ```
   > The script verifies Node.js 22.13+ (`node:sqlite`), copies the plugin to `~/.gemini/config/plugins/floatneko/`, binds `sidecar.json` to your `node.exe` path, and installs gateway production dependencies.
3. **Restart or reload Antigravity IDE**, and confirm **FloatNeko** is enabled in Plugins.

---

## Step 2: Start the Desktop Gateway in the Side Pane

1. Open the **FloatNeko** panel in the Antigravity IDE side pane.
2. Click **Start Gateway**. Setup succeeded when the status indicator turns green **Online** and the pairing QR code appears.
3. *(Optional)* Enable **Start on Windows sign-in**; in the **Settings** tab you can configure the default workspace, local proxy URL (for example `http://127.0.0.1:7890`), LAN access toggle, and AI outbound file toggle.

---

## Step 3: Install the FloatNeko Android Client

- **Method A (Recommended when the gateway has a bundled APK, such as `friend-pack.zip`)**: Connect your phone to Tailscale (or the same LAN with LAN access enabled) and scan the **Install Android App** QR code in the side pane.
- **Method B**: Transfer `floatneko-v0.9.2.apk` from Releases to your phone and install it directly (use this method when installing from a source checkout without a bundled APK).
- For future updates, open **Settings → App Updates** inside the Android app to pull and install newer APKs directly from your desktop gateway.

---

## Step 4: Scan the Pairing QR Code

1. Open **FloatNeko** on your phone, tap **Scan Pairing QR Code**, and scan the **Pair Mobile App** QR code shown in the side pane.
2. Key capabilities at a glance:
   - **Per-Chat Controls**: Switch model, thinking level, permission mode (`default` / `acceptEdits` / `auto` / `plan`), and working directory per chat from either the phone or the side pane; high-risk tool calls (such as `fetch`) prompt your phone for confirmation.
   - **Desktop Workbench & Synced To-Dos**: Antigravity's `Stop` hook pushes desktop task completion/error alerts straight to your phone and the side pane's **To-Do** tab, with one-tap alert-to-todo conversion.
   - **Bidirectional Files**: Upload images/GIFs and files up to **25 MB** from phone to PC, and push local, generated, or remote files up to **50 MB** from PC to phone for preview or saving.
   - **Themes & Bilingual UI**: Built-in **Dusk**, **Telegram**, and **Day** themes with ZH/EN language switching, soft bubble sound effects, and gesture drawer.

---

## Troubleshooting

| Symptom | What to Check |
| --- | --- |
| Gateway shows **Online**, but the phone times out when connecting | Confirm both PC and phone are signed into the same Tailscale account (or **Allow LAN Access** is enabled on the same Wi-Fi), and allow `node.exe` or inbound TCP port `8787` in Windows Firewall. |
| Installer reports `node:sqlite` is unsupported | Upgrade Node.js to **22.13.0 or newer (LTS)**, reopen PowerShell, and re-run `install-plugin.ps1`. |
| Gateway fails to start or port `8787` is in use | Disable any legacy `antigravity-mobile` plugin. To change the port, **stop the gateway first**, edit `port` in `~/.gemini/config/floatneko/config.json`, and then start the gateway again (the side pane looks up the running process by the configured port). |
| Android shows "App not installed" when upgrading | If you confirmed a signing-key mismatch with the existing installation, prefer installing a build signed with the same keystore to upgrade in-place; if you uninstall the old version first, you will need to scan the pairing QR code again after reinstalling. |

---

## Advanced: Third-Party Persona / Avatar / Sticker Plugins

FloatNeko exposes a standard local extension interface so external Antigravity plugins can inject assistant name, avatar, stickers, and system prompt with instant hot reload on connected phones:

- HTTP endpoint: `POST http://127.0.0.1:8787/api/extensions/persona`
- File protocol: `~/.gemini/config/floatneko/persona.json`
- Full specification: [docs/PERSONA_EXTENSION_API.md](./docs/PERSONA_EXTENSION_API.md)
- Switch between native and persona mode, pause, or clear injections anytime in **Settings → Persona & Appearance** in the side pane.
