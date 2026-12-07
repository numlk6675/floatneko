<div align="center">
  <img src="./plugin/assets/logo.png" alt="FloatNeko Logo" width="112" />
  <h1>FloatNeko</h1>
  <p>自托管 Tailscale / 局域网移动端网关、Antigravity IDE 侧栏插件与原生 Jetpack Compose Android 客户端，将手机直连本地 <code>agy acp</code>。</p>
  <p>
    <strong>简体中文</strong> ·
    <a href="./README.md">English</a> ·
    <a href="./快速上手指南.md">中文快速上手指南</a> ·
    <a href="./QUICK_START.md">Quick Start (EN)</a> ·
    <a href="./docs/PERSONA_EXTENSION_API.md">人格扩展 API</a> ·
    <a href="https://github.com/numlk6675/floatneko/releases">Releases</a> ·
    <a href="./LICENSE">MIT 协议</a>
  </p>
</div>

---

**FloatNeko** 将网关运行在你的电脑本机，通过 **Tailscale** 私网（无法直连时可能使用 Tailscale 端到端加密 DERP 中继）或可选的可信**局域网（LAN）**，把 Android 手机连接到本地 **Antigravity CLI（`agy acp`）**，不经由任何 FloatNeko 云端托管服务器。同时内置电脑端任务完工通知、双向文件互传，以及面向第三方插件开放的人格/头像/表情包热更新扩展接口。

## 演示视频

16 秒英文静音演示。

https://github.com/user-attachments/assets/f7692538-4d71-410b-ac59-3f4a27add7fa

## 界面预览

<table align="center">
  <tr>
    <td align="center"><img src="./docs/images/demo-chat.png" alt="FloatNeko 对话与文件卡片" width="250" /></td>
    <td align="center"><img src="./docs/images/demo-chat-settings.png" alt="FloatNeko 模型与思考级别" width="250" /></td>
    <td align="center"><img src="./docs/images/demo-workbench.png" alt="FloatNeko 桌面通知与待办" width="250" /></td>
  </tr>
  <tr>
    <td align="center"><strong>对话、代码块与文件卡片</strong></td>
    <td align="center"><strong>模型与思考级别切换</strong></td>
    <td align="center"><strong>桌面通知与同步待办</strong></td>
  </tr>
</table>

<p align="center"><em>以上界面使用 FloatNeko v0.9.2 发布版 APK 在 Android 15 模拟器与示例数据下截取。</em></p>

## 架构概览

```mermaid
flowchart LR
  Phone["Android 客户端<br/>(com.floatneko.mobile, Jetpack Compose)"]
  Net["Tailscale 私网 (100.64.0.0/10)<br/>或可选可信局域网 (LAN)"]
  GW["本地网关 (Node.js 22.13+)<br/>Express 5 + WebSocket + node:sqlite"]
  ACP["Antigravity CLI (agy acp)"]
  IDE["Antigravity IDE 侧栏面板<br/>与 Stop Hook (notify-completion.mjs)"]
  Ext["第三方人格扩展插件<br/>(HTTP / persona.json)"]

  Phone <-->|"HTTP + WS + Bearer Token"| Net
  Net <--> GW
  GW <-->|"ACP SDK"| ACP
  IDE <-->|"仅限 127.0.0.1"| GW
  Ext -.->|"秒级热重载"| GW
```

## 核心特性

### 原生 Jetpack Compose Android 客户端（`com.floatneko.mobile`）
- **流畅移动端体验**：Telegram 风格布局，内置 3 套主题（**Dusk**、**Telegram**、**Day**）、中英双语切换、轻触气泡音效、手势侧栏、右滑引用回复与送达回执。
- **后台保活与应用内更新**：前台保活服务保障消息与任务提醒及时送达，并支持在 App 内直接从电脑端网关（`/api/apk`）一键拉取并安装新版 APK。

### 实时流式对话、打断重发与单会话控制
- **ACP 流式输出与打断**：支持逐字流式渲染、可选的日常多气泡拆分（`segmentedChat`），以及回复生成过程中的即时打断补发。
- **按会话独立配置**：可为每个对话分别切换**模型**、**思考级别**、**权限模式**（`default` / `acceptEdits` / `auto` / `plan`）、工作目录（`cwd`）及自定义系统提示词。
- **移动端交互审批**：高风险工具调用可直接向手机弹窗请求确认或拒绝。

### 桌面工作台与任务完工提醒
- **IDE 侧栏控制面板**：在 Antigravity IDE 内一站式管理网关启停、Windows 开机自启、Tailscale / LAN 配对二维码、APK 下载二维码、会话管理、人格模式切换与手动推送文件。
- **Stop Hook 推送与双向同步待办**：通过 `plugin/scripts/notify-completion.mjs` 挂接 Antigravity 的 `Stop` 事件，电脑端任务完工或报错时自动推送提醒到手机与侧栏，并支持实时同步**待办便签**及一键将通知转为待办。

### 双向文件与动图互传
- **手机 → 电脑**：通过原始二进制上传（`/api/upload-raw`）发送图片、GIF 动图（`coil-gif`）、PDF、代码、压缩包、音视频等文件，单文件上限 **25 MB**。
- **电脑 → 手机**：支持助手或侧栏推送本地、生成或远程拉取的文件至手机（上限 **50 MB**），手机端可直接预览文本/图片、保存至相册或下载到 `Download/FloatNeko`。

### 开放的人格与外观扩展接口
- 任何第三方 Antigravity 插件均可通过 `POST http://127.0.0.1:8787/api/extensions/persona` 或写入 `~/.gemini/config/floatneko/persona.json` 注入自定义 `botName`、`avatarPath` / `avatarBase64`、`stickersDir`、`systemPrompt`、`casualStylePrompt` 与 `cwd`。
- 变更立即热重载并通过 WebSocket 广播 `persona_updated`，已连接手机无需重启网关即可实时刷新助手名称、头像与表情包面板。
- 完整接口规范见 [docs/PERSONA_EXTENSION_API.md](./docs/PERSONA_EXTENSION_API.md)。

### 默认安全设计
- **严格来源网段白名单**：默认仅放行本机回环（`127.0.0.1` / `::1`）与 Tailscale 网段（`100.64.0.0/10`、`fd7a:115c:a1e0::/48`）；私有局域网访问（`allowLanAccess`）需手动开启。
- **256 位本地配对令牌**：本地随机生成 32 字节 Hex 令牌并采用常量时间比对（`crypto.timingSafeEqual`），配合按 IP 认证失败速率限制与一键重置令牌（立即断开已有连接）。
- **本机管理隔离与 SSRF 防护**：桌面管理路由（`/desktop`、`/api/desktop/*`）拒绝所有非本机回环请求；远程文件拉取屏蔽回环、私网、链路本地、CGNAT 及云元数据 IP 段。

## 准备条件

1. **Antigravity CLI（`agy`）**：
   - 已在电脑端安装且可在终端调用（运行 `agy --version` 正常输出版本号）。
   - 在发起移动端会话前，已在电脑本机完成 Antigravity 账号登录。
2. **Node.js `>= 22.13.0`（LTS）**：需支持免启动标志的原生 `node:sqlite`（运行 `node -v` 核对）。
3. **Android 8.0+（API 26+）** 手机设备。
4. **连接网络（二选一）**：
   - **Tailscale（推荐）**：电脑与手机均安装 Tailscale 并登录同一账号。
   - **同局域网直连（LAN）**：电脑与手机位于同一可信 Wi-Fi，并在 FloatNeko 侧栏开启「允许局域网访问」。

## 快速开始（Windows）

如需更详尽的分步操作说明，可直接阅读 [快速上手指南.md](./快速上手指南.md)。

### 方式 A：通过 GitHub Release 整合包安装（推荐）

1. 前往 [Releases](https://github.com/numlk6675/floatneko/releases) 下载 **`floatneko-v0.9.2-friend-pack.zip`** 并解压到任意文件夹。
2. 在解压目录打开 PowerShell 执行：
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\install-plugin.ps1
   ```
   脚本会校验 Node.js 22.13+（`node:sqlite`），将插件复制到 `~/.gemini/config/plugins/floatneko`，向 `sidecar.json` 绑定绝对 `node.exe` 路径，并安装网关生产依赖。
3. 重启或重载 **Antigravity IDE**，在插件管理中启用 **FloatNeko**，打开 **FloatNeko** 侧栏并点击 **「启动网关」**（右上角变为绿色「在线」并显示配对二维码即成功）。
4. 在手机安装 **`floatneko-v0.9.2.apk`**（使用整合包安装且网关已内置 APK 时，可直接扫侧栏「安装 Android 应用」二维码下载，或直接传 APK 到手机安装），随后打开 App 扫描 **配对二维码** 即可连接。

### 方式 B：从源码仓库安装

```powershell
git clone https://github.com/numlk6675/floatneko.git
cd floatneko
cd plugin\gateway
npm install
npm run build
cd ..\..
powershell -ExecutionPolicy Bypass -File .\install-plugin.ps1
```

> - `install-plugin.ps1` 仅在**已安装目标目录**（`~/.gemini/config/plugins/floatneko/gateway/`）缺少 `dist\index.js` 时自动触发 TypeScript 编译。若覆盖重装已有插件，请务必先在源码目录执行 `npm run build`，避免继续运行旧版网关。
> - 源码仓库不包含预编译 APK（`plugin/assets/`）；手机端请前往 [Releases](https://github.com/numlk6675/floatneko/releases) 单独下载 `floatneko-v0.9.2.apk`，或按下方说明自行从 `android/` 编译。

## 配置与环境变量

网关持久化数据默认保存在 `~/.gemini/config/floatneko/`：
- `config.json` — 网关配置与 256 位配对令牌
- `chat.db` — SQLite（WAL 模式）数据库，保存会话、消息、桌面事件与待办便签
- `persona.json` — 可选的第三方人格扩展配置
- `uploads/` — 上传与下发文件暂存目录

独立运行网关时可选用的环境变量覆盖项：

> **IDE 侧栏用户注意**：`PORT` 与 `DATA_DIR` 仅直接作用于网关进程；IDE 侧栏启动器（`plugin/sidecars/launcher/main.mjs`）始终从 `~/.gemini/config/floatneko/config.json` 读取目标端口。常规侧栏安装如需更换端口，请**先停止网关**，再修改 `~/.gemini/config/floatneko/config.json` 中的 `port`，最后重新启动网关（若在运行时先改端口，侧栏按新端口查找进程可能导致旧网关残留运行）。

| 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `DATA_DIR` | `~/.gemini/config/floatneko` | 存放 `config.json`、`chat.db`、`persona.json` 与上传文件的目录（仅作用于网关进程，侧栏仍读默认路径） |
| `PORT` | `8787` | 网关 HTTP 与 WebSocket 端口（侧栏模式请先停网关，改 `config.json` 后再启动） |
| `HOST` | `0.0.0.0` | 监听地址（来源网段白名单仍强制限制为本机 / Tailscale / 可选 LAN） |
| `PAIR_TOKEN` | 自动生成于 `config.json` | 覆盖 64 个十六进制字符（32 字节）配对令牌 |
| `BOT_NAME` | `FloatNeko` | 默认助手显示名称 |
| `DEFAULT_CWD` | 用户主目录 | 新建会话的默认工作目录 |
| `AGY_PATH` | 自动探测 | 显式指定 `agy` / `agy.exe` 可执行文件路径 |
| `PROXY_URL` | *（空）* | 为拉起的 `agy acp` 子进程注入 `HTTP_PROXY` / `HTTPS_PROXY` / `ALL_PROXY`（仅在环境中未预先设置时生效） |
| `ALLOW_LAN_ACCESS` | `false` | 设为 `true` 以允许 RFC 1918 / 链路本地局域网客户端接入 |
| `AGY_AUTO_APPROVE_ALL` | `false` | 设为 `true` 以自动批准所有 ACP 工具调用请求（请谨慎开启） |
| `STICKERS_DIR` | 可选自动探测 | 存放 `NN-Name.(png\|jpg\|webp\|gif)` 表情贴纸的目录 |
| `AVATAR_PATH` | `plugin/assets/logo.png` | 默认助手头像图片路径 |

## 仓库目录结构

```text
floatneko/
├── android/                         # 原生 Jetpack Compose Android 客户端（Kotlin，API 26–35）
│   └── app/src/main/java/com/floatneko/mobile/
├── plugin/
│   ├── plugin.json                  # Antigravity 插件清单
│   ├── hooks.json                   # 任务完工通知 Stop Hook 注册配置
│   ├── assets/                      # Logo（及可选预置的 floatneko.apk / apk-meta.json）
│   ├── gateway/                     # Node.js + TypeScript 网关（Express 5、ws、node:sqlite、ACP SDK）
│   │   ├── src/                     # 核心网关模块
│   │   └── test/                    # 单元测试与 ACP 集成测试
│   ├── scripts/                     # 网关拉起脚本与 Stop Hook 通知脚本
│   └── sidecars/launcher/           # Antigravity IDE 侧栏 Web UI
├── docs/
│   ├── images/                      # 界面演示截图（Android 15 模拟器）
│   └── PERSONA_EXTENSION_API.md     # 第三方人格 / 头像 / 表情包扩展协议文档
├── install-plugin.ps1               # Windows 一键插件安装脚本
├── README.md                        # 英文项目主页
├── README.zh-CN.md                  # 中文项目主页（本页）
├── QUICK_START.md                   # 英文 4 步快速上手教程
├── 快速上手指南.md                  # 中文 4 步快速上手教程
└── LICENSE                          # MIT 协议
```

## 开发与从源码构建

### 网关（Node.js 22.13+ / TypeScript）

```powershell
cd plugin\gateway
npm install
npm run typecheck
npm run build
npm test
```

热重载本地开发：

```powershell
npm run dev
```

### Android 客户端（JDK 17 + Android SDK 35）

配置 `ANDROID_HOME`（或 `android/local.properties`）后在 `android/` 目录执行：

```powershell
.\gradlew.bat :app:assembleRelease
```

Release 签名会读取环境变量 `FLOATNEKO_KEYSTORE_FILE`、`FLOATNEKO_KEYSTORE_PASSWORD`、`FLOATNEKO_KEY_ALIAS` 与 `FLOATNEKO_KEY_PASSWORD`（未设置时回退到本地 debug keystore）。跨版本请保持同一 keystore，以确保手机端可通过 `/api/apk` 无损覆盖更新。

如需让自编译 APK 支持侧栏二维码与应用内分发，请在运行 `install-plugin.ps1` 前将生成的 APK 与 `apk-meta.json`（例如 `{"versionCode": 8, "versionName": "0.9.2"}`）放入 `plugin/assets/floatneko.apk` 与 `plugin/assets/apk-meta.json`。

## 常见问题排查

- **电脑显示「在线」，但手机连接超时**：确认两端 Tailscale 登录的是同一账号（或同 Wi-Fi 下已开启「允许局域网访问」），并在 Windows 防火墙放行入站 TCP `8787` 端口（或 `node.exe`）。
- **安装脚本提示不支持 `node:sqlite`**：请将 Node.js 升级到 **22.13.0 或更高版本（LTS）**，重新打开 PowerShell 后再执行 `install-plugin.ps1`。
- **端口 `8787` 冲突**：停用旧版 `antigravity-mobile` 插件；若需改端口，请**先停止网关**，再修改 `~/.gemini/config/floatneko/config.json` 中的 `port`，随后重新启动网关。
- **Android 覆盖升级提示「未安装应用」**：若确认与旧版签名不一致，请优先安装同一签名的构建以支持无损覆盖更新；若选择先卸载旧版再安装，重装后需要重新扫码配对。

## 开源协议

[MIT](./LICENSE)
