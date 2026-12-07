# FloatNeko

**FloatNeko** (*Antigravity Floating Cat*) is a self-hosted Tailscale & optional LAN mobile gateway, Antigravity IDE side-pane plugin, and native 120Hz Android client (`Jetpack Compose`) that bridges your phone directly to your local **Antigravity CLI (`agy acp`)** — with an open extension API for third-party persona, avatar, and sticker plugins.

## Highlights

- **Private & Self-Hosted**: Connects directly over your **Tailscale** private mesh network with a locally generated 256-bit pairing token — zero third-party cloud relays. Optionally toggle **LAN Access** (`allowLanAccess`) in the side pane when both devices share the same trusted Wi-Fi/campus network.
- **Native 120Hz Android Client (`com.floatneko.mobile`)**: Fluid Telegram-inspired UI, 3 themes, bilingual ZH/EN switcher, soft bubble sound effects, smooth gesture drawer, swipe-to-reply, delivery receipts, and one-tap **in-app APK updates** directly from your desktop gateway (`/api/apk`).
- **Live Streaming, Barge-In & Per-Chat Controls**: Token-by-token streaming, optional casual multi-bubble splitting, instant interrupt-send while generating, per-chat **model**, **thinking level**, and **permission mode** (`default` / `acceptEdits` / `auto` / `plan`) switching, plus interactive mobile **tool-permission approval prompts** (e.g. `fetch` confirmation).
- **Desktop Workbench & Completion Alerts**: Antigravity `Stop` hook (`notify-completion.mjs`) pushes desktop task completion notifications straight to your phone and side pane, paired with real-time synchronized **To-Do** notes (including one-tap alert-to-todo conversion).
- **Bidirectional Files & Animated GIFs**:
  - Phone to PC: Photos, animated GIFs (`coil-gif`), PDFs, code, archives, audio, and video up to **25 MB** via raw binary upload.
  - PC to Phone: Ask the assistant to send any local, newly generated, or remote-fetched file (up to **50 MB**) straight to your phone with text preview, one-tap download to `Download/FloatNeko`, or save to gallery — or push files directly from the side pane.
- **Open Persona & Appearance Extension API**: Any external Antigravity plugin can inject custom `botName`, `avatarPath` / `avatarBase64`, `stickersDir`, `systemPrompt`, and `cwd` via `POST http://127.0.0.1:8787/api/extensions/persona` or `~/.gemini/config/floatneko/persona.json`, pushing live updates to connected phones immediately. See [docs/PERSONA_EXTENSION_API.md](./docs/PERSONA_EXTENSION_API.md).

## Quick Start

See [快速上手指南.md](./快速上手指南.md) for the step-by-step Chinese setup guide, or run on Windows:

```powershell
powershell -ExecutionPolicy Bypass -File .\install-plugin.ps1
```

Then open the **FloatNeko** side pane in Antigravity IDE, click **启动网关 / Start Gateway**, install `floatneko-v0.9.2.apk` (or scan the APK QR code), and scan the pairing QR code.

## Building Android APK from Source

Set `ANDROID_HOME` (or `android/local.properties`) and run inside `android/`:

```powershell
.\gradlew.bat :app:assembleRelease
```

Release signing reads `FLOATNEKO_KEYSTORE_FILE`, `FLOATNEKO_KEYSTORE_PASSWORD`, `FLOATNEKO_KEY_ALIAS`, and `FLOATNEKO_KEY_PASSWORD` from environment variables (falling back to the local debug keystore when unset — keep a consistent keystore across releases so users can update in-place).

## License

MIT
