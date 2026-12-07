const I18N = {
  zh: {
    language: "语言",
    languageAuto: "自动",
    languageZh: "中",
    languageEn: "EN",
    languageChinese: "中文",
    languageEnglish: "英语",
    checking: "检测中",
    online: "在线",
    offline: "离线",
    phones: "台手机",
    phoneCount: "已连接手机：{count} 台",
    start: "启动",
    restart: "重启",
    stop: "停止",
    refresh: "刷新",
    offlineTitle: "网关未启动",
    offlineHelp: "启动网关即可配对手机、管理会话和同步待办。",
    startGateway: "启动网关",
    autostartLabel: "登录时启动",
    windowsAutostart: "在 Windows 登录时启动",
    tabsLabel: "FloatNeko 控制台",
    pair: "配对",
    chats: "会话",
    workbench: "待办",
    settings: "设置",
    unreadCount: "{count} 条未读通知",
    tailscaleLabel: "Tailscale 地址",
    lanLabel: "局域网地址",
    connectionMode: "连接方式",
    tailscaleMode: "Tailscale",
    lanMode: "局域网 (LAN)",
    noLanIp: "未检测到局域网 IPv4 地址。",
    lanPrompt: "局域网访问已关闭。请开启后再通过校园或家庭网络连接。",
    enableLan: "开启局域网访问",
    clientsLabel: "已连接手机",
    cliLabel: "Antigravity CLI",
    apkLabel: "内置 APK",
    addressUnavailable: "未检测到",
    agyReady: "已连接",
    agyInstalled: "已安装",
    agyMissing: "未检测到",
    apkVersion: "{version} · {size} MB",
    apkMissing: "未内置",
    pairHeading: "配对手机应用",
    pairHelp: "在 FloatNeko 手机应用中选择扫码配对电脑。",
    pairQr: "手机配对二维码",
    copyPair: "复制配对链接",
    copyToken: "复制令牌",
    apkHeading: "安装 Android 应用",
    apkHelp: "在手机上连接 Tailscale 并扫码下载。",
    lanApkHelp: "将手机连接到与电脑相同的局域网，然后扫码下载。",
    apkQr: "Android 应用下载二维码",
    copyApk: "复制安装链接",
    openDesktop: "打开网页控制台",
    linkUnavailable: "链接暂不可用",
    chatsHeading: "会话管理",
    newChat: "+ 新建会话",
    newChatTitle: "新会话 {count}",
    noChats: "暂无会话",
    noMessages: "暂无消息",
    rename: "重命名",
    chatTitle: "会话名称",
    save: "保存",
    cancel: "取消",
    titleRequired: "请输入会话名称。",
    changeWorkspace: "更改文件夹",
    mode: "权限模式",
    model: "模型",
    thinkingLevel: "思考级别",
    defaultOption: "默认",
    defaultValue: "默认 · {value}",
    modeDefault: "默认询问",
    modeAcceptEdits: "自动接受编辑",
    modeAuto: "自动执行",
    modePlan: "仅规划",
    thinkingNone: "关闭",
    thinkingMinimal: "最低",
    thinkingLow: "低",
    thinkingMedium: "中",
    thinkingHigh: "高",
    thinkingExtraHigh: "极高",
    thinkingMax: "最高",
    thinkingAuto: "自动",
    pushFile: "推送文件",
    resetContext: "重置上下文",
    clearHistory: "清空记录",
    delete: "删除",
    windowsPicker: "需要 Windows 文件选择器",
    todoHeading: "待办便签",
    todoPlaceholder: "添加待办事项…",
    add: "添加",
    noTodos: "暂无待办事项",
    todoRequired: "请输入待办内容。",
    deleteTodo: "删除待办：{text}",
    eventsHeading: "桌面完工通知",
    testAlert: "测试提醒",
    markRead: "全部标为已读",
    clear: "清空",
    noEvents: "暂无完工通知",
    eventUnread: "未读",
    eventError: "失败",
    eventTodo: "+ 待办",
    deleteEvent: "删除通知：{title}",
    personaHeading: "人格与外观",
    personaEnabled: "人格已启用",
    personaPaused: "人格已暂停",
    personaNative: "原生模式",
    personaDetails: "{name} · {count} 个表情",
    personaHelp: "设置助手名称、头像、表情与系统提示词。",
    enablePersona: "启用",
    pausePersona: "暂停",
    personaName: "助手名称",
    namePlaceholder: "例如 FloatNeko",
    personaAvatar: "头像路径",
    avatarPlaceholder: "留空使用默认头像",
    pickImage: "选择图片",
    personaStickers: "表情包目录",
    stickersPlaceholder: "留空自动检测",
    pickFolder: "选择文件夹",
    personaPrompt: "系统提示词",
    promptPlaceholder: "输入自定义系统提示词",
    savePersona: "保存并启用人格",
    copyExtension: "复制开放 API",
    clearPersona: "清除人格",
    settingsHeading: "网关与安全",
    workspace: "默认工作区",
    workspacePlaceholder: "例如 D:\\projects\\workspace",
    botName: "原生默认名称",
    proxy: "代理地址",
    proxyPlaceholder: "例如 http://127.0.0.1:7890",
    allowLan: "允许局域网访问",
    allowOutbound: "允许 AI 发送文件",
    saveConfig: "保存设置",
    rotateToken: "重置配对令牌",
    confirmReset: "确认重置？",
    working: "正在处理…",
    refreshed: "状态已刷新。",
    started: "网关已启动。",
    restarted: "网关已重启。",
    stopped: "网关已停止。",
    autostart_enabled: "已开启登录时启动。",
    autostart_disabled: "已关闭登录时启动。",
    config_saved: "设置已保存。",
    token_rotated: "配对令牌已重置，请重新配对。",
    token_rotated_live: "配对令牌已重置，旧连接已断开。请重新配对。",
    lan_enabled: "已允许局域网访问。",
    lan_disabled: "已关闭局域网访问。",
    outbound_enabled: "已允许 AI 发送文件。",
    outbound_disabled: "已禁止 AI 发送文件。",
    persona_saved: "人格已启用并同步。",
    persona_paused: "人格已暂停。",
    persona_updated: "人格设置已更新。",
    persona_cleared: "人格配置已清除。",
    chat_updated: "会话已更新。",
    chat_created: "会话已创建。",
    chat_workspace_changed: "工作目录已更改为 {cwd}。",
    chat_renamed: "会话已重命名。",
    chat_mode_changed: "权限模式已更新。",
    chat_model_changed: "模型设置已更新。",
    chat_history_cleared: "会话记录已清空。",
    chat_context_reset: "会话上下文已重置。",
    chat_deleted: "会话已删除。",
    file_pushed: "文件已推送。",
    test_alert_sent: "测试提醒已发送。",
    events_marked_read: "所有通知已标为已读。",
    event_deleted: "通知已删除。",
    events_cleared: "通知已清空。",
    todo_added: "待办已添加。",
    todo_updated: "待办已更新。",
    todo_deleted: "待办已删除。",
    actionCompleted: "操作已完成。",
    actionFailed: "操作失败，请重试。",
    communicationFailed: "无法连接插件。",
    statusUnavailable: "无法读取网关状态。",
    pickerFailed: "无法打开选择器。",
    hubFailed: "无法打开网页控制台。",
    gateway_build_missing: "缺少网关构建产物，请在 gateway 目录中运行 npm run build。",
    gateway_start_failed: "网关启动失败，请查看网关日志。",
    gateway_start_timeout: "网关启动超时。请检查 Node.js 版本和端口。",
    workspace_missing: "工作目录不存在。",
    chat_missing: "会话不存在。",
    chat_busy: "此会话正在生成回复，请稍后再试。",
    chat_required: "至少需要保留一个会话。",
    file_missing: "文件不存在。",
    event_missing: "通知不存在。",
    todo_missing: "待办事项不存在。",
    avatar_missing: "头像文件不存在。",
    stickers_missing: "表情包目录不存在。",
    copyEndpoint: "复制网关地址",
    copiedEndpoint: "已复制网关地址。",
    copiedPair: "已复制配对链接。",
    copiedToken: "已复制配对令牌。",
    copiedApk: "已复制安装链接。",
    copiedExtension: "已复制开放 API 地址。",
    copyEmpty: "没有可复制的内容。",
    copyFailed: "复制失败。",
  },
  en: {
    language: "Language",
    languageAuto: "Auto",
    languageZh: "中",
    languageEn: "EN",
    languageChinese: "Chinese",
    languageEnglish: "English",
    checking: "Checking",
    online: "Online",
    offline: "Offline",
    phones: "phones",
    phoneCount: "Connected phones: {count}",
    start: "Start",
    restart: "Restart",
    stop: "Stop",
    refresh: "Refresh",
    offlineTitle: "Gateway is offline",
    offlineHelp: "Start the gateway to pair your phone, manage chats, and sync To-Do notes.",
    startGateway: "Start gateway",
    autostartLabel: "Start at login",
    windowsAutostart: "Start at Windows login",
    tabsLabel: "FloatNeko console",
    pair: "Pair",
    chats: "Chats",
    workbench: "Workbench",
    settings: "Settings",
    unreadCount: "{count} unread notices",
    tailscaleLabel: "Tailscale address",
    lanLabel: "LAN address",
    connectionMode: "Connection mode",
    tailscaleMode: "Tailscale",
    lanMode: "Local network (LAN)",
    noLanIp: "No LAN IPv4 address detected.",
    lanPrompt: "LAN access is off. Enable it to connect over your campus or home network.",
    enableLan: "Enable LAN access",
    clientsLabel: "Connected phones",
    cliLabel: "Antigravity CLI",
    apkLabel: "Bundled APK",
    addressUnavailable: "Unavailable",
    agyReady: "Connected",
    agyInstalled: "Installed",
    agyMissing: "Unavailable",
    apkVersion: "{version} · {size} MB",
    apkMissing: "Unavailable",
    pairHeading: "Mobile app pairing",
    pairHelp: "In the FloatNeko app, scan this code to pair with your computer.",
    pairQr: "Mobile pairing QR code",
    copyPair: "Copy pairing link",
    copyToken: "Copy token",
    apkHeading: "Install Android app",
    apkHelp: "Connect your phone to Tailscale and scan to download the APK.",
    lanApkHelp: "Connect your phone to the same local network as your computer, then scan to download the APK.",
    apkQr: "Android app download QR code",
    copyApk: "Copy install link",
    openDesktop: "Open web hub",
    linkUnavailable: "Link unavailable",
    chatsHeading: "Chat sessions",
    newChat: "+ New chat",
    newChatTitle: "New chat {count}",
    noChats: "No chats yet",
    noMessages: "No messages yet",
    rename: "Rename",
    chatTitle: "Chat name",
    save: "Save",
    cancel: "Cancel",
    titleRequired: "Enter a chat name.",
    changeWorkspace: "Change folder",
    mode: "Mode",
    model: "Model",
    thinkingLevel: "Thinking",
    defaultOption: "Default",
    defaultValue: "Default · {value}",
    modeDefault: "Default",
    modeAcceptEdits: "Accept edits",
    modeAuto: "Auto",
    modePlan: "Plan",
    thinkingNone: "Off",
    thinkingMinimal: "Minimal",
    thinkingLow: "Low",
    thinkingMedium: "Medium",
    thinkingHigh: "High",
    thinkingExtraHigh: "Extra high",
    thinkingMax: "Maximum",
    thinkingAuto: "Auto",
    pushFile: "Push file",
    resetContext: "Reset context",
    clearHistory: "Clear history",
    delete: "Delete",
    windowsPicker: "Requires the Windows file picker",
    todoHeading: "To-Do notes",
    todoPlaceholder: "Add a note…",
    add: "Add",
    noTodos: "No To-Do notes yet",
    todoRequired: "Enter a To-Do note.",
    deleteTodo: "Delete note: {text}",
    eventsHeading: "Desktop completion notices",
    testAlert: "Test alert",
    markRead: "Mark all read",
    clear: "Clear",
    noEvents: "No completion notices yet",
    eventUnread: "Unread",
    eventError: "Failed",
    eventTodo: "+ To-Do",
    deleteEvent: "Delete notice: {title}",
    personaHeading: "Persona & appearance",
    personaEnabled: "Persona enabled",
    personaPaused: "Persona paused",
    personaNative: "Default appearance",
    personaDetails: "{name} · {count} stickers",
    personaHelp: "Customize the assistant name, avatar, stickers, and prompt.",
    enablePersona: "Enable",
    pausePersona: "Pause",
    personaName: "Assistant name",
    namePlaceholder: "e.g. FloatNeko",
    personaAvatar: "Avatar path",
    avatarPlaceholder: "Blank uses the default avatar",
    pickImage: "Choose image",
    personaStickers: "Stickers folder",
    stickersPlaceholder: "Blank auto-detects stickers",
    pickFolder: "Choose folder",
    personaPrompt: "System prompt",
    promptPlaceholder: "Enter a custom system prompt",
    savePersona: "Save & enable persona",
    copyExtension: "Copy Open API",
    clearPersona: "Clear persona",
    settingsHeading: "Gateway & security",
    workspace: "Default workspace",
    workspacePlaceholder: "e.g. D:\\projects\\workspace",
    botName: "Native default name",
    proxy: "Proxy URL",
    proxyPlaceholder: "e.g. http://127.0.0.1:7890",
    allowLan: "Allow LAN access",
    allowOutbound: "Allow AI outbound files",
    saveConfig: "Save settings",
    rotateToken: "Reset pairing token",
    confirmReset: "Confirm reset?",
    working: "Working…",
    refreshed: "Status refreshed.",
    started: "Gateway started.",
    restarted: "Gateway restarted.",
    stopped: "Gateway stopped.",
    autostart_enabled: "Start at login enabled.",
    autostart_disabled: "Start at login disabled.",
    config_saved: "Settings saved.",
    token_rotated: "Pairing token reset. Pair your phone again.",
    token_rotated_live: "Pairing token reset and existing clients disconnected. Pair your phone again.",
    lan_enabled: "LAN access enabled.",
    lan_disabled: "LAN access disabled.",
    outbound_enabled: "AI outbound files enabled.",
    outbound_disabled: "AI outbound files disabled.",
    persona_saved: "Persona enabled and synced.",
    persona_paused: "Persona paused.",
    persona_updated: "Persona updated.",
    persona_cleared: "Persona cleared.",
    chat_updated: "Chat updated.",
    chat_created: "Chat created.",
    chat_workspace_changed: "Working directory changed to {cwd}.",
    chat_renamed: "Chat renamed.",
    chat_mode_changed: "Permission mode updated.",
    chat_model_changed: "Model settings updated.",
    chat_history_cleared: "Chat history cleared.",
    chat_context_reset: "Chat context reset.",
    chat_deleted: "Chat deleted.",
    file_pushed: "File pushed.",
    test_alert_sent: "Test alert sent.",
    events_marked_read: "All notices marked as read.",
    event_deleted: "Notice deleted.",
    events_cleared: "Notices cleared.",
    todo_added: "To-Do note added.",
    todo_updated: "To-Do note updated.",
    todo_deleted: "To-Do note deleted.",
    actionCompleted: "Action completed.",
    actionFailed: "Action failed. Try again.",
    communicationFailed: "Unable to reach the plugin.",
    statusUnavailable: "Unable to read gateway status.",
    pickerFailed: "Unable to open the picker.",
    hubFailed: "Unable to open the web hub.",
    gateway_build_missing: "The gateway build is missing. Run npm run build in the gateway folder.",
    gateway_start_failed: "The gateway failed to start. Check its log.",
    gateway_start_timeout: "Gateway startup timed out. Check the Node.js version and port.",
    workspace_missing: "The working directory does not exist.",
    chat_missing: "The chat does not exist.",
    chat_busy: "This chat is generating a reply. Try again shortly.",
    chat_required: "Keep at least one chat.",
    file_missing: "The file does not exist.",
    event_missing: "The notice does not exist.",
    todo_missing: "The To-Do note does not exist.",
    avatar_missing: "The avatar image does not exist.",
    stickers_missing: "The stickers folder does not exist.",
    copyEndpoint: "Copy gateway address",
    copiedEndpoint: "Gateway address copied.",
    copiedPair: "Pairing link copied.",
    copiedToken: "Pairing token copied.",
    copiedApk: "Install link copied.",
    copiedExtension: "Open API address copied.",
    copyEmpty: "There is nothing to copy.",
    copyFailed: "Copy failed.",
  },
};


const LANG_KEY = 'floatneko_panel_lang';
const TAB_KEY = 'floatneko_panel_tab';
const CONN_MODE_KEY = 'floatneko_panel_conn_mode';
const TABS = ['pair', 'chats', 'workbench', 'settings'];
const byId = (id) => document.getElementById(id);
const all = (selector) => [...document.querySelectorAll(selector)];
const on = (id, event, handler) => byId(id).addEventListener(event, handler);

function storedChoice(key, values) {
  try {
    const value = localStorage.getItem(key);
    if (values.includes(value)) return value;
  } catch {}
  return values[0];
}

function saveChoice(key, value) {
  try { localStorage.setItem(key, value); } catch {}
}

let langMode = storedChoice(LANG_KEY, ['auto', 'zh', 'en']);
let activeTab = storedChoice(TAB_KEY, TABS);
let connMode = storedChoice(CONN_MODE_KEY, ['tailscale', 'lan']);
function resolvedLang() {
  return langMode === 'auto'
    ? (navigator.language?.toLowerCase().startsWith('zh') ? 'zh' : 'en')
    : langMode;
}

function t(key, params = {}) {
  return I18N[resolvedLang()][key].replace(/\{(\w+)\}/g, (_, name) => params[name] ?? '');
}

const escapeHtml = (value) => String(value ?? '').replace(/[&<>"']/g, (character) => ({
  '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
})[character]);
const text = (id, value) => { byId(id).textContent = value; };

let current;
let busy = false;
let polling = false;
let mutationRevision = 0;
let editingChatId = null;
let renameDraft = '';
let toast;
let toastTimer;
let resetTimer;
const listSignatures = new Map();
const formValues = new Map();

function renderToast() {
  const element = byId('toast');
  element.textContent = toast ? t(toast.key, toast.params) : '';
  element.dataset.tone = toast?.tone || '';
  element.classList.toggle('visible', Boolean(toast));
}

function showToast(key, tone = 'info', params) {
  clearTimeout(toastTimer);
  toast = { key, tone, params };
  renderToast();
  toastTimer = setTimeout(() => {
    toast = null;
    renderToast();
  }, 2800);
}

function applyTranslations() {
  document.documentElement.lang = resolvedLang() === 'zh' ? 'zh-CN' : 'en';
  for (const element of all('[data-i18n]')) element.textContent = t(element.dataset.i18n);
  for (const [suffix, attribute] of [
    ['Placeholder', 'placeholder'], ['Aria', 'aria-label'], ['Alt', 'alt'], ['Title', 'title'],
  ]) {
    for (const element of all(`[data-i18n-${suffix.toLowerCase()}]`)) {
      element.setAttribute(attribute, t(element.dataset[`i18n${suffix}`]));
    }
  }
  for (const button of all('[data-lang]')) {
    button.setAttribute('aria-pressed', button.dataset.lang === langMode);
  }
  if (current) render(current, 'language');
  renderToast();
  renderResetButton();
}

function renderTabs() {
  const running = Boolean(current?.running);
  byId('tabs').hidden = !running;
  for (const name of TABS) {
    const selected = activeTab === name;
    const tab = byId(`select-${name}`);
    tab.setAttribute('aria-selected', selected);
    tab.tabIndex = selected ? 0 : -1;
    byId(`tab-${name}`).hidden = !running || !selected;
  }
}

function selectTab(tab) {
  activeTab = tab;
  saveChoice(TAB_KEY, tab);
  renderTabs();
  renderLists();
}

function setList(id, data, renderMarkup, reason) {
  const list = byId(id);
  if (reason === 'poll' && (list.contains(document.activeElement) || (id === 'chat-list' && editingChatId !== null))) return;
  const signature = JSON.stringify([resolvedLang(), data]);
  if (listSignatures.get(id) === signature) return;
  list.innerHTML = renderMarkup();
  listSignatures.set(id, signature);
}

const MODE_LABELS = {
  default: 'modeDefault', 'accept-edits': 'modeAcceptEdits', auto: 'modeAuto', plan: 'modePlan',
};
const THINKING_LABELS = {
  none: 'thinkingNone', off: 'thinkingNone', minimal: 'thinkingMinimal', low: 'thinkingLow',
  medium: 'thinkingMedium', high: 'thinkingHigh', xhigh: 'thinkingExtraHigh', max: 'thinkingMax', auto: 'thinkingAuto',
};
const FALLBACK_MODES = Object.keys(MODE_LABELS);

function chatSelect(field, currentValue, choices, defaultValue, labels = {}) {
  const options = new Map(choices.map((choice) => typeof choice === 'string'
    ? [choice, choice] : [choice.id, choice.name || choice.id]));
  if (currentValue && !options.has(currentValue)) options.set(currentValue, currentValue);
  const label = (id) => Object.hasOwn(labels, id) ? t(labels[id]) : options.get(id) || id;
  const defaultLabel = defaultValue ? t('defaultValue', { value: label(defaultValue) }) : t('defaultOption');
  return `<label class="field">
    <span class="label">${t(field)}</span>
    <select data-chat-field="${field}" data-mutation>
      <option value="">${escapeHtml(defaultLabel)}</option>
      ${[...options.keys()].map((id) => `
        <option value="${escapeHtml(id)}"${id === currentValue ? ' selected' : ''}>${escapeHtml(label(id))}</option>
      `).join('')}
    </select>
  </label>`;
}

function chatButton(op, caption, extra = '') {
  return `<button class="small ${extra}" type="button" data-chat-op="${op}" data-mutation>${t(caption)}</button>`;
}

function renderChat(chat, canDelete) {
  const title = escapeHtml(chat.title);
  const cwd = escapeHtml(chat.cwd);
  const header = chat.id === editingChatId
    ? `<form class="row rename" novalidate>
        <input class="rename-input" value="${escapeHtml(renameDraft)}" aria-label="${t('chatTitle')}" maxlength="200">
        <button class="small primary" type="submit" data-mutation>${t('save')}</button>
        <button class="small" type="button" data-chat-op="cancel">${t('cancel')}</button>
      </form>`
    : `<div class="row spread"><h3 class="truncate" title="${title}">${title}</h3>${chatButton('rename', 'rename')}</div>`;
  const preview = escapeHtml(chat.lastMessagePreview || t('noMessages'));
  return `<article class="card stack chat-card" data-chat-id="${escapeHtml(chat.id)}">
    ${header}
    <div class="row spread">
      <p class="mono truncate muted" title="${cwd}">${cwd}</p>
      ${chatButton('cwd', 'changeWorkspace')}
    </div>
    <div class="selectors">
      ${chatSelect('mode', chat.mode, current.modes?.length ? current.modes : FALLBACK_MODES, current.defaultMode, MODE_LABELS)}
      ${chatSelect('model', chat.model, current.models || [], current.defaultModel)}
      ${chatSelect('thinkingLevel', chat.thinkingLevel, current.thinkingLevels || [], current.defaultThinkingLevel, THINKING_LABELS)}
    </div>
    <p class="muted truncate" title="${preview}">${preview}</p>
    <div class="actions">
      ${chatButton('push', 'pushFile')}
      ${chatButton('reset', 'resetContext')}
      ${chatButton('clear', 'clearHistory', 'danger')}
      ${canDelete ? chatButton('delete', 'delete', 'danger') : ''}
    </div>
  </article>`;
}

function timestamp(value) {
  const date = new Date(value);
  const clock = new Intl.DateTimeFormat(resolvedLang(), { hour: '2-digit', minute: '2-digit', hourCycle: 'h23' });
  const time = clock.format(date);
  if (date.toDateString() === new Date().toDateString()) return time;
  const twoDigits = (part) => String(part).padStart(2, '0');
  return `${twoDigits(date.getMonth() + 1)}-${twoDigits(date.getDate())} ${time}`;
}

function renderTodo(todo) {
  return `<li class="row spread${todo.done ? ' done' : ''}" data-todo-id="${escapeHtml(todo.id)}">
    <label class="row todo-text">
      <input type="checkbox"${todo.done ? ' checked' : ''} data-mutation>
      <span>${escapeHtml(todo.text)}</span>
    </label>
    <button class="small danger icon-button" type="button" aria-label="${escapeHtml(t('deleteTodo', { text: todo.text }))}" data-mutation>×</button>
  </li>`;
}

function renderEvent(event) {
  return `<li class="event" data-event-id="${escapeHtml(event.id)}">
    <div class="row spread">
      <div class="row truncate">
        ${event.read ? '' : `<span class="unread-dot" role="img" aria-label="${t('eventUnread')}" title="${t('eventUnread')}"></span>`}
        <h3 class="truncate" title="${escapeHtml(event.title)}">${escapeHtml(event.title)}</h3>
      </div>
      <time class="muted" datetime="${new Date(event.createdAt).toISOString()}">${timestamp(event.createdAt)}</time>
    </div>
    <div class="row">
      ${event.projectName ? `<span class="pill truncate">${escapeHtml(event.projectName)}</span>` : ''}
      ${event.status === 'error' ? `<span class="event-status danger">${t('eventError')}</span>` : ''}
    </div>
    <p>${escapeHtml(event.summary)}</p>
    <div class="actions">
      <button class="small" type="button" data-event-op="todo" data-mutation>${t('eventTodo')}</button>
      <button class="small danger icon-button" type="button" data-event-op="delete"
        aria-label="${escapeHtml(t('deleteEvent', { title: event.title }))}" data-mutation>×</button>
    </div>
  </li>`;
}

function renderLists(reason = 'poll') {
  if (!current?.running) return;
  const { chats = [], todos = [], desktopEvents = [] } = current;
  const empty = (key, tag) => `<${tag} class="empty">${t(key)}</${tag}>`;
  if (activeTab === 'chats') {
    setList('chat-list', [chats, current.models, current.modes, current.thinkingLevels,
      current.defaultModel, current.defaultMode, current.defaultThinkingLevel, editingChatId],
    () => chats.length ? chats.map((chat) => renderChat(chat, chats.length > 1)).join('') : empty('noChats', 'p'), reason);
  }
  if (activeTab === 'workbench') {
    setList('todo-list', todos, () => todos.length
      ? [...todos].sort((a, b) => Number(a.done) - Number(b.done)).map(renderTodo).join('') : empty('noTodos', 'li'), reason);
    setList('event-list', [desktopEvents, new Date().toDateString()], () => desktopEvents.length
      ? desktopEvents.map(renderEvent).join('') : empty('noEvents', 'li'), reason);
  }
  syncControls();
}

function hydrateFields(id, values, submitted) {
  const form = byId(id);
  for (const [name, value] of Object.entries(values)) {
    const input = form.elements.namedItem(name);
    const prev = formValues.get(input);
    const next = value ?? '';
    const accepted = submitted?.has(input) && submitted.get(input) === input.value;
    if (accepted || (!formValues.has(input) || (input.value === prev && input !== document.activeElement))) {
      input.value = next;
      formValues.set(input, next);
    }
  }
}

function syncControls() {
  for (const element of all('[data-mutation]')) {
    const windowsOnly = element.dataset.chatOp === 'cwd' || element.dataset.chatOp === 'push';
    let disabled = busy || !current;
    if (windowsOnly && current?.platform !== 'win32') disabled = true;
    if (element.id === 'read-all' && !current?.unreadDesktopEventCount) disabled = true;
    if (element.id === 'clear-events' && !current?.desktopEvents?.length) disabled = true;
    if (windowsOnly) element.title = current?.platform === 'win32' ? '' : t('windowsPicker');
    element.disabled = disabled;
  }
}

function activeEndpoint() {
  if (!current) return null;
  const ip = connMode === 'lan' ? current.lanIp : current.tailscaleIp || '127.0.0.1';
  return ip ? `${ip}:${current.port}` : null;
}

function connectionLinks() {
  return connMode === 'lan'
    ? { pairUrl: current?.lanPairUrl, apkUrl: current?.lanApkUrl, pairQr: current?.lanPairQrSvg, apkQr: current?.lanApkQrSvg }
    : { pairUrl: current?.pairUrl, apkUrl: current?.apkUrl, pairQr: current?.pairQrSvg, apkQr: current?.apkQrSvg };
}

function renderQr(name, url, svg, fallback) {
  const img = byId(`${name}-qr`);
  const src = svg ? `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}` : null;
  if (src && img.getAttribute('src') !== src) img.setAttribute('src', src);
  if (!src) img.removeAttribute('src');
  img.hidden = !src;
  byId(`${name}-qr-slot`).hidden = !src;
  text(`${name}-url`, url || fallback);
}

function renderConnection() {
  const isLan = connMode === 'lan';
  const address = activeEndpoint();
  const endpoint = byId('endpoint');
  endpoint.textContent = address || t('addressUnavailable');
  endpoint.setAttribute('aria-label', address ? `${t('copyEndpoint')} · ${address}` : t('noLanIp'));
  endpoint.disabled = !address;

  for (const button of all('[data-conn-mode]')) {
    button.setAttribute('aria-pressed', button.dataset.connMode === connMode);
  }
  if (!current?.running) return;

  byId('lan-warning').hidden = !isLan || Boolean(current.allowLanAccess);
  text('apk-help', t(isLan ? 'lanApkHelp' : 'apkHelp'));
  const { pairUrl, apkUrl, pairQr, apkQr } = connectionLinks();
  const fallback = t(isLan && !current.lanIp ? 'noLanIp' : 'linkUnavailable');
  renderQr('pair', pairUrl, pairQr, fallback);
  renderQr('apk', apkUrl, apkQr, fallback);
  byId('copy-pair').disabled = !pairUrl;
  byId('copy-apk').disabled = !apkUrl;
}

function render(state, reason = 'poll', submitted) {
  const wasRunning = current?.running;
  current = state;
  if (wasRunning && !state.running) disarmReset();
  const running = Boolean(state.running);
  const phoneCount = state.connectedClients ?? 0;
  const badge = byId('gateway-status');
  badge.dataset.running = running;
  badge.textContent = t(running ? 'online' : 'offline');
  renderConnection();
  text('header-phone-count', phoneCount);
  byId('phone-pill').setAttribute('aria-label', t('phoneCount', { count: phoneCount }));
  byId('start').hidden = running;
  for (const id of ['restart', 'stop', 'refresh']) byId(id).hidden = !running;
  byId('offline').hidden = running;
  for (const element of all('[data-windows]')) element.hidden = state.platform !== 'win32';
  for (const input of all('[data-autostart]')) input.checked = Boolean(state.autoStart);
  renderTabs();
  syncControls();
  if (!running) {
    const avatar = byId('persona-avatar-preview');
    if (avatar.getAttribute('src') !== '/avatar') avatar.setAttribute('src', '/avatar');
    return;
  }

  for (const [mode, ip] of [['tailscale', state.tailscaleIp], ['lan', state.lanIp]]) {
    const metric = byId(`metric-${mode}`);
    metric.textContent = ip ? `${ip}:${state.port}` : t('addressUnavailable');
    metric.classList.toggle('mono', Boolean(ip));
  }
  text('metric-clients', phoneCount);
  text('metric-cli', t(state.agyReady ? 'agyReady' : state.agyInstalled ? 'agyInstalled' : 'agyMissing'));
  text('metric-apk', state.apk?.exists ? t('apkVersion', {
    version: state.apk.versionName ? `v${state.apk.versionName}` : 'APK',
    size: (state.apk.sizeBytes / 1048576).toLocaleString(resolvedLang(), { maximumFractionDigits: 2 }),
  }) : t('apkMissing'));
  byId('copy-token').disabled = !state.token;
  const unread = state.unreadDesktopEventCount ?? 0;
  const unreadBadge = byId('unread-count');
  unreadBadge.hidden = unread <= 0;
  unreadBadge.textContent = unread;
  unreadBadge.setAttribute('aria-label', t('unreadCount', { count: unread }));

  const persona = state.personaExtension || {};
  text('persona-title', t(persona.enabled ? 'personaEnabled' : persona.raw ? 'personaPaused' : 'personaNative'));
  text('persona-description', persona.enabled
    ? t('personaDetails', { name: state.botName, count: persona.stickerCount ?? 0 })
    : t('personaHelp'));
  text('toggle-persona', t(persona.enabled ? 'pausePersona' : 'enablePersona'));
  byId('clear-persona').hidden = !persona.raw;
  text('persona-api', `http://127.0.0.1:${state.port}/api/extensions/persona`);
  const avatar = byId('persona-avatar-preview');
  const avatarSrc = state.avatarVersion ? `/avatar?v=${encodeURIComponent(state.avatarVersion)}` : '/avatar';
  if (avatar.getAttribute('src') !== avatarSrc) avatar.setAttribute('src', avatarSrc);

  byId('allow-lan').checked = Boolean(state.allowLanAccess);
  byId('allow-outbound').checked = state.allowOutboundFiles !== false;
  hydrateFields('persona-form', {
    botName: persona.raw?.botName, avatarPath: persona.raw?.avatarPath,
    stickersDir: persona.raw?.stickersDir, systemPrompt: persona.raw?.systemPrompt,
  }, submitted);
  hydrateFields('gateway-form', {
    botName: state.configuredBotName, defaultCwd: state.defaultCwd, proxyUrl: state.proxyUrl,
  }, submitted);
  renderLists(reason);
}

async function callApi(action, payload = {}) {
  const response = await window.sidecar.fetch(`/api/${action}`, {
    method: 'POST', headers: { 'Content-Type': 'application/json; charset=utf-8' },
    body: JSON.stringify(payload),
  });
  if (!response.ok) throw new Error(`HTTP ${response.status}`);
  return response.json();
}

async function refresh(manual = false) {
  if (busy || polling) return;
  polling = true;
  const revision = mutationRevision;
  try {
    const state = await callApi('status');
    if (revision !== mutationRevision) return;
    render(state);
    if (manual) showToast('refreshed');
  } catch (error) {
    if (revision === mutationRevision) showToast('statusUnavailable', 'error');
    console.warn(error);
  } finally {
    polling = false;
  }
}

async function runAction(action, payload = {}, { submitted, onSuccess, onFailure } = {}) {
  if (busy) return;
  busy = true;
  mutationRevision++;
  syncControls();
  showToast('working');
  try {
    const state = await callApi(action, payload);
    const failed = Boolean(state.actionError);
    if (failed) onFailure?.();
    else onSuccess?.();
    render(state, 'action', failed ? undefined : submitted);
    const pack = I18N[resolvedLang()];
    if (failed) {
      console.warn(state.actionError);
      showToast(Object.hasOwn(pack, state.actionErrorCode) ? state.actionErrorCode : 'actionFailed', 'error');
    } else {
      showToast(Object.hasOwn(pack, state.noticeCode) ? state.noticeCode : 'actionCompleted', 'success', state.noticeParams);
    }
  } catch (error) {
    onFailure?.();
    if (current) render(current, 'action');
    showToast('communicationFailed', 'error');
    console.warn(error);
  } finally {
    busy = false;
    syncControls();
  }
}

async function copyValue(value, key) {
  if (!value) return showToast('copyEmpty', 'error');
  try {
    await navigator.clipboard.writeText(value);
  } catch {
    const field = document.createElement('textarea');
    const previous = document.activeElement;
    field.value = value;
    field.style.cssText = 'position:fixed;opacity:0;inset:0 auto auto 0;pointer-events:none';
    document.body.append(field);
    field.select();
    try {
      if (!document.execCommand('copy')) throw new Error('Copy failed');
    } catch {
      return showToast('copyFailed', 'error');
    } finally {
      field.remove();
      previous?.focus();
    }
  }
  showToast(key, 'success');
}

let picking = false;
async function pickPath(action, initialPath) {
  if (picking || busy) return null;
  picking = true;
  try {
    const result = await callApi(action, { initialPath, lang: resolvedLang() });
    if (!result.ok) throw new Error(result.error);
    return result.path;
  } catch (error) {
    console.warn(error);
    showToast('pickerFailed', 'error');
    return null;
  } finally {
    picking = false;
  }
}


function setChatEditor(chatId, draft = '') {
  editingChatId = chatId;
  renameDraft = draft;
  renderLists('action');
  const input = byId('chat-list').querySelector('.rename-input');
  if (input) {
    input.focus();
    input.select();
  }
}

function updateChat(chatId, patch, options) {
  return runAction('chat-action', { op: 'update', chatId, ...patch }, options);
}

function runEvent(op, id) {
  return runAction('event-action', { op, id, lang: resolvedLang() });
}

function formSnapshot(formId) {
  return new Map([...byId(formId).querySelectorAll('input[name], textarea[name]')]
    .map((input) => [input, input.value]));
}

function formPayload(submitted, useNull = false) {
  return Object.fromEntries([...submitted].map(([input, value]) => [
    input.name, value.trim() || (useNull ? null : ''),
  ]));
}

function savePersona() {
  const submitted = formSnapshot('persona-form');
  void runAction('persona', {
    provider: current?.personaExtension?.raw?.provider || 'panel-custom',
    enabled: true,
    ...formPayload(submitted, true),
  }, { submitted });
}

function renderResetButton() {
  text('rotate-token', t(resetTimer ? 'confirmReset' : 'rotateToken'));
}

function disarmReset() {
  clearTimeout(resetTimer);
  resetTimer = null;
  renderResetButton();
}

function syncHostTheme() {
  const background = getComputedStyle(document.documentElement).getPropertyValue('--background').trim();
  if (!background || !CSS.supports('color', background)) return;
  const canvas = document.createElement('canvas');
  canvas.width = canvas.height = 1;
  const context = canvas.getContext('2d', { willReadFrequently: true });
  if (!context) return;
  context.fillStyle = background;
  context.fillRect(0, 0, 1, 1);
  const [r, g, b, alpha] = context.getImageData(0, 0, 1, 1).data;
  if (alpha) document.documentElement.dataset.theme = (0.2126 * r + 0.7152 * g + 0.0722 * b) < 128 ? 'dark' : 'light';
}

window.addEventListener('message', (event) => {
  if (event.source === window.parent && event.data?.type === 'theme-change') syncHostTheme();
});
window.addEventListener('languagechange', () => {
  if (langMode === 'auto') applyTranslations();
});
for (const button of all('[data-lang]')) {
  button.addEventListener('click', () => {
    langMode = button.dataset.lang;
    saveChoice(LANG_KEY, langMode);
    applyTranslations();
  });
}
for (const tab of all('[data-tab]')) {
  tab.addEventListener('click', () => selectTab(tab.dataset.tab));
}
for (const button of all('[data-conn-mode]')) {
  button.addEventListener('click', () => {
    connMode = button.dataset.connMode;
    saveChoice(CONN_MODE_KEY, connMode);
    renderConnection();
  });
}
on('tabs', 'keydown', (event) => {
  if (!['ArrowLeft', 'ArrowRight', 'Home', 'End'].includes(event.key)) return;
  event.preventDefault();
  const index = TABS.indexOf(activeTab);
  const next = event.key === 'Home' ? 0 : event.key === 'End' ? TABS.length - 1
    : (index + (event.key === 'ArrowRight' ? 1 : -1) + TABS.length) % TABS.length;
  selectTab(TABS[next]);
  byId(`select-${TABS[next]}`).focus();
});

for (const [id, action] of [['start', 'start'], ['start-hero', 'start'], ['stop', 'stop'], ['restart', 'restart']]) {
  on(id, 'click', () => void runAction(action));
}
on('refresh', 'click', () => void refresh(true));
on('endpoint', 'click', () => void copyValue(activeEndpoint(), 'copiedEndpoint'));
on('copy-pair', 'click', () => void copyValue(connectionLinks().pairUrl, 'copiedPair'));
on('copy-token', 'click', () => void copyValue(current?.token, 'copiedToken'));
on('copy-apk', 'click', () => void copyValue(connectionLinks().apkUrl, 'copiedApk'));
on('copy-extension', 'click', () => void copyValue(byId('persona-api').textContent, 'copiedExtension'));
on('open-desktop', 'click', async () => {
  try {
    const result = await callApi('open-desktop');
    if (!result.ok) throw new Error('Web hub launch failed');
  } catch (error) {
    console.warn(error);
    showToast('hubFailed', 'error');
  }
});

on('new-chat', 'click', () => {
  const count = (current?.chats?.length ?? 0) + 1;
  void runAction('chat-action', { op: 'create', title: t('newChatTitle', { count }) });
});
on('chat-list', 'click', async (event) => {
  const button = event.target.closest('[data-chat-op]');
  if (!button) return;
  const card = button.closest('[data-chat-id]');
  const chatId = card.dataset.chatId;
  const chat = current?.chats?.find((entry) => entry.id === chatId);
  if (!chat) return;
  const op = button.dataset.chatOp;
  switch (op) {
    case 'rename':
      setChatEditor(chatId, chat.title);
      break;
    case 'cancel':
      setChatEditor(null);
      byId('chat-list').querySelector(`[data-chat-id="${CSS.escape(chatId)}"] [data-chat-op="rename"]`)?.focus();
      break;
    case 'cwd': {
      const cwd = await pickPath('pick-folder', chat.cwd);
      if (cwd) void updateChat(chatId, { cwd });
      break;
    }
    case 'push': {
      const localPath = await pickPath('pick-file');
      if (localPath) void runAction('push-file', { chatId, localPath });
      break;
    }
    case 'reset':
    case 'clear':
      void runAction('chat-action', { op: 'reset', chatId, clearHistory: op === 'clear' });
      break;
    case 'delete':
      void runAction('chat-action', { op, chatId }, {
        onSuccess: () => { if (editingChatId === chatId) editingChatId = null; },
      });
      break;
  }
});
on('chat-list', 'input', (event) => {
  if (event.target.matches('.rename-input')) renameDraft = event.target.value;
});
on('chat-list', 'keydown', (event) => {
  if (event.key === 'Escape' && event.target.matches('.rename-input')) {
    event.target.form.querySelector('[data-chat-op="cancel"]').click();
  }
});
on('chat-list', 'submit', (event) => {
  event.preventDefault();
  const title = renameDraft.trim();
  if (!title) return showToast('titleRequired', 'error');
  const chatId = event.target.closest('[data-chat-id]').dataset.chatId;
  const submittedDraft = renameDraft;
  void updateChat(chatId, { title }, {
    onSuccess: () => {
      if (editingChatId === chatId && renameDraft === submittedDraft) editingChatId = null;
    },
  });
});
on('chat-list', 'change', (event) => {
  const field = event.target.dataset.chatField;
  if (!field) return;
  const chatId = event.target.closest('[data-chat-id]').dataset.chatId;
  const chat = current?.chats?.find((entry) => entry.id === chatId);
  void updateChat(chatId, { [field]: event.target.value || null }, {
    onFailure: () => { event.target.value = chat?.[field] ?? ''; },
  });
});

on('todo-form', 'submit', (event) => {
  event.preventDefault();
  const input = byId('todo-input');
  const submitted = input.value;
  const text = submitted.trim();
  if (!text) return showToast('todoRequired', 'error');
  void runAction('todo-action', { op: 'add', text }, {
    onSuccess: () => { if (input.value === submitted) input.value = ''; },
  });
});
on('todo-list', 'change', (event) => {
  const row = event.target.closest('[data-todo-id]');
  if (!row) return;
  const done = event.target.checked;
  void runAction('todo-action', { op: 'toggle', id: row.dataset.todoId, done }, {
    onFailure: () => { event.target.checked = !done; },
  });
});
on('todo-list', 'click', (event) => {
  const row = event.target.closest('button')?.closest('[data-todo-id]');
  if (row) void runAction('todo-action', { op: 'delete', id: row.dataset.todoId });
});
on('tab-workbench', 'click', (event) => {
  const button = event.target.closest('[data-event-op]');
  if (!button) return;
  const id = button.closest('[data-event-id]')?.dataset.eventId;
  if (button.dataset.eventOp === 'todo') {
    const notice = current?.desktopEvents?.find((entry) => entry.id === id);
    if (notice) void runAction('todo-action', { op: 'add', text: notice.summary, sourceEventId: id });
  } else {
    void runEvent(button.dataset.eventOp, id);
  }
});

for (const input of all('[data-autostart]')) {
  input.addEventListener('change', () => void runAction('autostart', { enabled: input.checked }));
}
for (const button of all('[data-picker]')) {
  button.addEventListener('click', async () => {
    const input = byId(button.dataset.target);
    const selected = await pickPath(button.dataset.picker, input.value.trim());
    if (selected) input.value = selected;
  });
}
on('toggle-persona', 'click', () => {
  const persona = current?.personaExtension;
  if (persona?.raw) {
    void runAction('persona', { enabled: !persona.enabled, provider: persona.raw.provider });
  } else {
    savePersona();
  }
});
on('persona-form', 'submit', (event) => {
  event.preventDefault();
  savePersona();
});
on('clear-persona', 'click', () => {
  void runAction('clear-persona', {}, { submitted: formSnapshot('persona-form') });
});
on('allow-lan', 'change', (event) => void runAction('config', { allowLanAccess: event.target.checked }));
on('enable-lan', 'click', () => void runAction('config', { allowLanAccess: true }));
on('allow-outbound', 'change', (event) => void runAction('config', { allowOutboundFiles: event.target.checked }));
on('gateway-form', 'submit', (event) => {
  event.preventDefault();
  const submitted = formSnapshot('gateway-form');
  const payload = formPayload(submitted);
  if (payload.proxyUrl === (current?.proxyUrl || '')) delete payload.proxyUrl;
  void runAction('config', { ...payload, applyToDefaultChat: true }, { submitted });
});
on('rotate-token', 'click', () => {
  if (!resetTimer) {
    resetTimer = setTimeout(disarmReset, 4000);
    renderResetButton();
    return;
  }
  disarmReset();
  void runAction('config', { rotateToken: true });
});

for (const id of ['chat-list', 'todo-list', 'event-list']) {
  on(id, 'focusout', () => requestAnimationFrame(() => { if (!busy) renderLists(); }));
}
syncHostTheme();
applyTranslations();
void refresh();
setInterval(() => void refresh(), 5000);

