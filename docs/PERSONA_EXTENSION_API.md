# FloatNeko Persona & Appearance Extension API

FloatNeko exposes an open local extension interface so any third-party Antigravity plugin (persona engines, roleplay/soul managers, sticker packs, or custom scripts) can inject assistant identity, avatar, stickers, and prompt instructions into FloatNeko — and push those updates to connected Android clients in real time without restarting the gateway.

---

## Integration Method 1: HTTP API (Instant Hot Reload + Mobile Broadcast)

Endpoint: `http://127.0.0.1:<port>/api/extensions/persona` (default port `8787`)

- Requests from `127.0.0.1` / `::1` require no token.
- Remote requests must include `Authorization: Bearer <PAIR_TOKEN>`.

### 1. Register / Update Persona (`POST /api/extensions/persona`)

```json
{
  "provider": "my-persona-plugin",
  "botName": "StarCat",
  "avatarPath": "C:\\path\\to\\avatar.png",
  "stickersDir": "C:\\path\\to\\stickers",
  "systemPrompt": "Persona or workspace instruction injected on session start.",
  "casualStylePrompt": "Optional override for mobile casual chat style cue.",
  "cwd": "C:\\path\\to\\workspace"
}
```

All fields except `provider` are optional; omitted fields preserve previously registered values, and passing `null` clears an individual field.

You may also upload an avatar inline instead of `avatarPath`:

```json
{
  "provider": "my-persona-plugin",
  "botName": "StarCat",
  "avatarBase64": "<base64-encoded png/jpg/webp/gif>",
  "avatarMime": "image/png"
}
```

When updated, FloatNeko immediately:
1. Persists the extension to `~/.gemini/config/floatneko/persona.json`;
2. Reloads the sticker catalog (`stickersDir`);
3. Broadcasts a WebSocket `persona_updated` event so connected Android clients refresh the assistant name, avatar (`/api/avatar?v=<avatarVersion>`), and sticker drawer immediately.

### 2. Inspect Active Persona (`GET /api/extensions/persona`)

Returns the active merged configuration and the path to `persona.json`.

### 3. Reset to Native Default (`DELETE /api/extensions/persona`)

Clears the external persona injection and broadcasts `persona_updated` so mobile clients revert immediately to the default `FloatNeko` name and icon.

---

## Integration Method 2: File Protocol (Zero HTTP Dependency)

Any plugin can write directly to:

```
~/.gemini/config/floatneko/persona.json
```

using the same JSON fields (`provider`, `botName`, `avatarPath`, `stickersDir`, `systemPrompt`, `casualStylePrompt`, `cwd`, `updatedAt`). FloatNeko watches the file modification timestamp on read and hot-reloads changes automatically.

---

## Sticker Folder Convention

Files in `stickersDir` matching `NN-Name.(png|jpg|jpeg|webp|gif)` (where `NN` is `01`–`99`) are automatically indexed and served over `/api/stickers`. When no stickers are available, the FloatNeko mobile app automatically hides the sticker button.
