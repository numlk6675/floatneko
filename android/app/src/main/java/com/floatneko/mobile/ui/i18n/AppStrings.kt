package com.floatneko.mobile.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.floatneko.mobile.data.AppTheme
import com.floatneko.mobile.data.DiscoveredMode
import com.floatneko.mobile.data.PromptPreset
import java.util.Locale

enum class AppLanguage(val id: String) { SYSTEM("system"), ZH("zh"), EN("en") }

interface AppStrings {
    val locale: Locale
    val today: String
    val yesterday: String
    val menu: String
    val defaultLabel: String
    val modelAndThinking: String
    val more: String
    val updateSettings: String
    val settings: String
    val workbenchTitle: String
    val workbenchShort: String
    val desktopNoticesTab: String
    val todoNotesTab: String
    val desktopNoticeDoneBadge: String
    val desktopNoticeErrorBadge: String
    val desktopNoticeDoneTitle: String
    val desktopNoticeErrorTitle: String
    val desktopNoticeDefaultBody: String
    val noDesktopNotices: String
    val noDesktopNoticesHint: String
    val clearAllNotices: String
    val noticesCleared: String
    val addToTodo: String
    val addedToTodo: String
    val todoPlaceholder: String
    val addTodo: String
    val noTodos: String
    val noTodosHint: String
    val completedTodosSection: String
    val editTodoTitle: String
    val todoDeleted: String
    val tapToViewWorkbench: String
    val activeSystemPresets: String
    val systemPresets: String
    val resetContext: String
    val clearHistory: String
    val reconnecting: String
    val retry: String
    val botOnline: String
    val waitingForGateway: String
    val emptyChatHint: String
    val scrollToBottom: String
    val replyTo: String
    val yourself: String
    val fileQuote: String
    val imageQuote: String
    val uploadingAttachment: String
    val animatedGif: String
    val image: String
    val file: String
    val attachment: String
    val deleteChatTitle: String
    val deleteChatDescription: String
    val cancel: String
    val delete: String
    val currentChat: String
    val systemPromptHelp: String
    val save: String
    val close: String
    val awaitingApproval: String
    val approvalTimeout: String
    val stickers: String
    val promptsAndPresets: String
    val sendImage: String
    val sendFile: String
    val messagePlaceholder: String
    val stop: String
    val interruptAndSend: String
    val send: String
    val connecting: String
    val thinking: String
    val replying: String
    val online: String
    val thinkingBubble: String
    val codeCopied: String
    val chatModelAndThinking: String
    val availableModels: String
    val thinkingLevel: String
    val lowThinking: String
    val mediumThinking: String
    val highThinking: String
    val extraThinking: String
    val chatChannels: String
    val newItem: String
    val startChat: String
    val updateTo: String
    val settingsAndUpdates: String
    val back: String
    val theme: String
    val duskViolet: String
    val oceanSlate: String
    val clearDay: String
    val language: String
    val followSystem: String
    val chatExperience: String
    val bubbleSound: String
    val bubbleSoundDescription: String
    val backgroundNotifications: String
    val backgroundNotificationsDescription: String
    val systemNotificationSettings: String
    val naturalSplitting: String
    val naturalSplittingDescription: String
    val desktopGateway: String
    val tailscaleMode: String
    val lanMode: String
    val lanShort: String
    val lanAddress: String
    val lanConnectionFailed: String
    val gatewayConnected: String
    val disconnected: String
    val settingsQrPrompt: String
    val scanToPair: String
    val manualSetup: String
    val appUpdates: String
    val unknown: String
    val currentVersion: String
    val desktopNewVersion: String
    val desktopVersion: String
    val downloadingInstaller: String
    val checkingUpdate: String
    val checkUpdates: String
    val downloading: String
    val installUpdate: String
    val alreadyLatest: String
    val connectGateway: String
    val encryptedConnection: String
    val pairingQrPrompt: String
    val scanGateway: String
    val pastePairingLink: String
    val tailscaleAddress: String
    val pairingToken: String
    val saveAndConnect: String
    val quickPrompts: String
    val activeChatPresets: String
    val chatPresets: String
    val noQuickPrompts: String
    val restoreDefaultPrompts: String
    val sendNow: String
    val newQuickPrompt: String
    val promptTitleExample: String
    val quickPromptPlaceholder: String
    val chatTitleDescription: String
    val applyPreset: String
    val deletePreset: String
    val customSystemPrompt: String
    val systemPromptPlaceholder: String
    val saveAsPreset: String
    val restoreDefault: String
    val apply: String
    val saveSystemPreset: String
    val presetNamePlaceholder: String
    val systemPromptContent: String
    val reply: String
    val notDeliveredRetry: String
    val copyAll: String
    val copiedToClipboard: String
    val sendFailed: String
    val sending: String
    val receivedByDesktop: String
    val you: String
    val tapToDownload: String
    val downloadAndOpen: String
    val copyCode: String
    val copy: String
    val invalidToken: String
    val connectionTimeout: String
    val gatewayNotRunning: String
    val unreachableNetwork: String
    val gatewayUnavailable: String
    val disconnectedRetry: String
    val replyInterrupted: String
    val replyMissing: String
    val errorRetry: String
    val receivingInterrupted: String
    val missingPairingDetails: String
    val pairedGateway: String
    val invalidQr: String
    val foundVersion: String
    val latestVersion: String
    val allowUnknownApps: String
    val themeChanged: String
    val soundEnabled: String
    val soundDisabled: String
    val notificationsEnabled: String
    val notificationsDisabled: String
    val splittingEnabled: String
    val splittingDisabled: String
    val cannotReadFile: String
    val emptySelectedFile: String
    val fileSizeLimit: String
    val offlineRetry: String
    val offlineUndelivered: String
    val sendDisconnectedRetry: String
    val reconnectToRetry: String
    val ackTimeoutRetry: String
    val ackTimeout: String
    val newChat: String
    val chatCleared: String
    val contextReset: String
    val defaultModel: String
    val modelChanged: String
    val thinkingLevelChanged: String
    val systemPromptApplied: String
    val systemPromptCleared: String
    val missingPresetDetails: String
    val systemPresetSaved: String
    val presetDeleted: String
    val missingQuickPromptDetails: String
    val quickPromptAdded: String
    val quickPromptDeleted: String
    val quickPromptsReset: String
    val savingToGallery: String
    val downloadingFile: String
    val previewFile: String
    val saveToPhone: String
    val openWithApp: String
    val loadingPreview: String
    val previewTruncated: String
    val previewFailed: String
    val previewEmpty: String
    val tapForOptions: String
    val permissionMode: String
    val modeDefault: String
    val modeDefaultDescription: String
    val modeAcceptEdits: String
    val modeAcceptEditsDescription: String
    val modeAuto: String
    val modeAutoDescription: String
    val modePlan: String
    val modePlanDescription: String
    val modeChanged: String
    val renameChat: String
    val chatName: String
    val chatRenamed: String
    val saveToGallery: String
    val viewFullscreen: String
    val replyToMessage: String
    val resetZoom: String
    val writeFile: String
    val editFile: String
    val deleteFile: String
    val runCommand: String
    val networkRequest: String
    val fileChange: String
    val actionApproval: String
    val targetPath: String
    val command: String
    val details: String
    val allowOnce: String
    val alwaysAllow: String
    val deny: String
    val alwaysDeny: String
    val savedToLocation: String
    val fileSaved: String
    val saveFailed: String
    val downloadFailed: String
    val emptyResponse: String
    val openFile: String
    val openFileFailed: String
    val allStickers: String
    val classicStickers: String
    val extraStickers: String
    val searchStickers: String
    val closeStickers: String

    fun themeName(theme: AppTheme): String = when (theme) {
        AppTheme.DUSK -> duskViolet
        AppTheme.TELEGRAM -> oceanSlate
        AppTheme.DAY -> clearDay
    }

    fun languageName(language: AppLanguage): String = when (language) {
        AppLanguage.SYSTEM -> followSystem
        AppLanguage.ZH -> "简体中文"
        AppLanguage.EN -> "English"
    }

    fun thinkingLabel(level: String?): String = when (level?.lowercase()) {
        null -> defaultLabel
        "low" -> lowThinking
        "medium" -> mediumThinking
        "high" -> highThinking
        "xhigh" -> extraThinking
        else -> level
    }

    fun modeLabel(id: String, discoveredName: String? = null): String = when (id) {
        "default" -> modeDefault
        "accept-edits" -> modeAcceptEdits
        "auto" -> modeAuto
        "plan" -> modePlan
        else -> discoveredName ?: id
    }

    fun modeDescription(mode: DiscoveredMode): String? = when (mode.id) {
        "default" -> modeDefaultDescription
        "accept-edits" -> modeAcceptEditsDescription
        "auto" -> modeAutoDescription
        "plan" -> modePlanDescription
        else -> mode.description
    }

    fun localizePreset(preset: PromptPreset): PromptPreset {
        if (!preset.builtIn || locale.language == "zh") return preset
        val translation = englishPresets[preset.id] ?: return preset
        return preset.copy(title = translation.first, content = translation.second)
    }
}

fun resolveAppStrings(language: AppLanguage): AppStrings = when (language) {
    AppLanguage.ZH -> ZhAppStrings
    AppLanguage.EN -> EnAppStrings
    AppLanguage.SYSTEM -> if (Locale.getDefault().language.startsWith("zh")) ZhAppStrings else EnAppStrings
}

val LocalAppStrings = staticCompositionLocalOf<AppStrings> { ZhAppStrings }

object ZhAppStrings : AppStrings {
    override val locale = Locale.SIMPLIFIED_CHINESE
    override val today = "今天"
    override val yesterday = "昨天"
    override val menu = "菜单"
    override val defaultLabel = "默认"
    override val modelAndThinking = "模型与思考强度"
    override val more = "更多"
    override val updateSettings = "设置（有新版本）"
    override val settings = "设置"
    override val workbenchTitle = "完工通知与待办"
    override val workbenchShort = "通知与待办"
    override val desktopNoticesTab = "完工通知"
    override val todoNotesTab = "待办便签"
    override val desktopNoticeDoneBadge = "已完工"
    override val desktopNoticeErrorBadge = "异常"
    override val desktopNoticeDoneTitle = "%s · 已完工"
    override val desktopNoticeErrorTitle = "%s · 运行异常"
    override val desktopNoticeDefaultBody = "电脑端会话已完成，点击查看详情"
    override val noDesktopNotices = "暂无电脑完工通知"
    override val noDesktopNoticesHint = "电脑端 Antigravity 完成一轮任务后，会自动叮铃提醒你"
    override val clearAllNotices = "清空通知"
    override val noticesCleared = "已清空完工通知"
    override val addToTodo = "转为待办"
    override val addedToTodo = "已加入待办便签"
    override val todoPlaceholder = "记一条待办或随手便签…"
    override val addTodo = "添加"
    override val noTodos = "还没有待办便签"
    override val noTodosHint = "记下待办事项，或从完工通知一键转入"
    override val completedTodosSection = "已完成 (%s)"
    override val editTodoTitle = "编辑便签"
    override val todoDeleted = "已删除便签"
    override val tapToViewWorkbench = "点击查看"
    override val activeSystemPresets = "会话提示词预设（已启用）"
    override val systemPresets = "会话提示词预设"
    override val resetContext = "重置上下文"
    override val clearHistory = "清空当前记录"
    override val reconnecting = "重连中"
    override val retry = "重试"
    override val botOnline = "%s 已在线"
    override val waitingForGateway = "等待连接电脑网关…"
    override val emptyChatHint = "原生直连电脑 Antigravity · 左滑气泡可快捷回复"
    override val scrollToBottom = "到底部"
    override val replyTo = "回复 %s"
    override val yourself = "自己"
    override val fileQuote = "[文件] %s"
    override val imageQuote = "[图片]"
    override val uploadingAttachment = "正在上传附件到电脑…"
    override val animatedGif = "GIF 动图"
    override val image = "图片"
    override val file = "文件"
    override val attachment = "附件"
    override val deleteChatTitle = "确认删除该会话？"
    override val deleteChatDescription = "删除后该会话的聊天记录将无法恢复。"
    override val cancel = "取消"
    override val delete = "删除"
    override val currentChat = "当前对话"
    override val systemPromptHelp = "留空时遵循电脑端默认或人格扩展设置；为当前对话设定后将在下一条消息生效（不清空历史记录）。"
    override val save = "保存"
    override val close = "关闭"
    override val awaitingApproval = "等待操作授权"
    override val approvalTimeout = "%s 秒超时"
    override val stickers = "表情包"
    override val promptsAndPresets = "快捷指令与提示词预设"
    override val sendImage = "发图片或 GIF"
    override val sendFile = "发文件"
    override val messagePlaceholder = "发消息…"
    override val stop = "停止"
    override val interruptAndSend = "插话发送"
    override val send = "发送"
    override val connecting = "正在连接电脑…"
    override val thinking = "正在思考"
    override val replying = "正在回复"
    override val online = "在线"
    override val thinkingBubble = "思考中"
    override val codeCopied = "代码已复制"
    override val chatModelAndThinking = "当前对话模型与思考强度"
    override val availableModels = "可用模型（实时同步自 agy）"
    override val thinkingLevel = "思考强度"
    override val lowThinking = "低"
    override val mediumThinking = "中"
    override val highThinking = "高"
    override val extraThinking = "极高"
    override val chatChannels = "对话频道"
    override val newItem = "新建"
    override val startChat = "点击开始对话"
    override val updateTo = "一键更新到 v%s"
    override val settingsAndUpdates = "设置与更新"
    override val back = "返回"
    override val theme = "外观主题"
    override val duskViolet = "暮紫夜空"
    override val oceanSlate = "深海蓝夜"
    override val clearDay = "清透白昼"
    override val language = "语言"
    override val followSystem = "跟随系统"
    override val chatExperience = "聊天体验"
    override val bubbleSound = "气泡提示音"
    override val bubbleSoundDescription = "收到回复时播放轻柔气泡提示音"
    override val backgroundNotifications = "界面外消息提醒"
    override val backgroundNotificationsDescription = "切后台或锁屏时保持连接并弹横幅通知"
    override val systemNotificationSettings = "系统通知与悬浮窗设置"
    override val naturalSplitting = "自然分段连发"
    override val naturalSplittingDescription = "将日常回复拆分为多条短气泡依次呈现，阅读更轻松"
    override val desktopGateway = "电脑网关"
    override val tailscaleMode = "Tailscale 远程"
    override val lanMode = "局域网直连 (LAN)"
    override val lanShort = "局域网"
    override val lanAddress = "局域网地址"
    override val lanConnectionFailed = "无法连接局域网网关。请确认手机与电脑在同一局域网，并在电脑端开启局域网访问。"
    override val gatewayConnected = "已连接电脑网关"
    override val disconnected = "当前未连接"
    override val settingsQrPrompt = "对准电脑侧栏「Antigravity手机端」配对二维码"
    override val scanToPair = "扫码配对"
    override val manualSetup = "手动配置"
    override val appUpdates = "应用更新"
    override val unknown = "未知"
    override val currentVersion = "当前版本：v%s (%s)"
    override val desktopNewVersion = "电脑端有新版：%s %s"
    override val desktopVersion = "电脑端版本：%s %s"
    override val downloadingInstaller = "正在从电脑下载安装包… %s%%"
    override val checkingUpdate = "检查中…"
    override val checkUpdates = "检查更新"
    override val downloading = "下载中…"
    override val installUpdate = "一键更新"
    override val alreadyLatest = "已是最新版"
    override val connectGateway = "连接电脑网关"
    override val encryptedConnection = "Tailscale 远程 / 局域网直连"
    override val pairingQrPrompt = "对准电脑 FloatNeko 插件面板的配对二维码"
    override val scanGateway = "扫码配对电脑网关"
    override val pastePairingLink = "或粘贴配对链接（自动拆分）"
    override val tailscaleAddress = "Tailscale 地址"
    override val pairingToken = "配对 Token"
    override val saveAndConnect = "保存并连接"
    override val quickPrompts = "快捷指令"
    override val activeChatPresets = "会话预设 · 开"
    override val chatPresets = "会话预设"
    override val noQuickPrompts = "暂无快捷指令"
    override val restoreDefaultPrompts = "恢复默认指令"
    override val sendNow = "直接发送"
    override val newQuickPrompt = "新建快捷指令"
    override val promptTitleExample = "例如：翻译为英文 / 润色邮件"
    override val quickPromptPlaceholder = "输入点击后要插入或发送的常用提示词内容…"
    override val chatTitleDescription = "当前对话：%s"
    override val applyPreset = "一键套用预设"
    override val deletePreset = "删除预设"
    override val customSystemPrompt = "自定义系统提示词（留空为默认）"
    override val systemPromptPlaceholder = "当前为默认状态（不额外叠加会话系统提示词）。可点上方预设，或直接手写规则…"
    override val saveAsPreset = "存为预设"
    override val restoreDefault = "恢复默认"
    override val apply = "应用"
    override val saveSystemPreset = "保存为常用系统预设"
    override val presetNamePlaceholder = "给这个预设起个简短名字…"
    override val systemPromptContent = "系统提示词内容"
    override val reply = "回复"
    override val notDeliveredRetry = "未送达 · 点此重发"
    override val copyAll = "复制全文"
    override val copiedToClipboard = "已复制到剪贴板"
    override val sendFailed = "发送失败"
    override val sending = "发送中"
    override val receivedByDesktop = "电脑已签收"
    override val you = "你"
    override val tapToDownload = "点击下载查看"
    override val downloadAndOpen = "下载并打开文件"
    override val copyCode = "复制代码"
    override val copy = "复制"
    override val invalidToken = "配对 Token 无效，请在连接设置更新"
    override val connectionTimeout = "连接超时，请确认电脑网关与网络已开启"
    override val gatewayNotRunning = "电脑端网关未启动，正在自动重试…"
    override val unreachableNetwork = "网络不可达，请确认局域网或 Tailscale 已连接"
    override val gatewayUnavailable = "无法连接电脑网关，正在自动重试…"
    override val disconnectedRetry = "连接断开，未收到回执 · 点此重发"
    override val replyInterrupted = "连接意外中断，上一条回复可能未完整接收"
    override val replyMissing = "连接意外中断，未收到电脑端回复（重连后可重新发送）"
    override val errorRetry = "%s · 点此重发"
    override val receivingInterrupted = "接收异常中断：%s"
    override val missingPairingDetails = "请填写网关地址与配对 Token"
    override val pairedGateway = "已连接电脑网关"
    override val invalidQr = "未识别到有效的网关配对二维码"
    override val foundVersion = "发现新版本 v%s"
    override val latestVersion = "当前已是最新版本 v%s"
    override val allowUnknownApps = "请先开启「允许安装未知应用」，返回后再点一次一键更新"
    override val themeChanged = "已切换主题：%s"
    override val soundEnabled = "已开启消息提示音"
    override val soundDisabled = "已关闭消息提示音"
    override val notificationsEnabled = "已开启界面外消息提醒"
    override val notificationsDisabled = "已关闭界面外消息提醒"
    override val splittingEnabled = "已开启自然分段连发"
    override val splittingDisabled = "已切换为单条流式回复"
    override val cannotReadFile = "无法读取所选文件"
    override val emptySelectedFile = "所选文件为空"
    override val fileSizeLimit = "文件超过 25 MB 限制"
    override val offlineRetry = "当前未连接电脑网关 · 点此重发"
    override val offlineUndelivered = "未连接电脑网关，消息未送达"
    override val sendDisconnectedRetry = "发送失败，连接已断开 · 点此重发"
    override val reconnectToRetry = "发送失败，请重连后点击重发"
    override val ackTimeoutRetry = "电脑端未返回回执（超时）· 点此重发"
    override val ackTimeout = "消息未收到电脑回执，可点击气泡下方重发"
    override val newChat = "新对话 %s"
    override val chatCleared = "已清空当前对话"
    override val contextReset = "已开启全新上下文"
    override val defaultModel = "默认模型"
    override val modelChanged = "已切换模型：%s"
    override val thinkingLevelChanged = "思考强度：%s"
    override val systemPromptApplied = "已应用会话提示词（下条消息生效）"
    override val systemPromptCleared = "已清除会话提示词，恢复默认"
    override val missingPresetDetails = "请填写预设名称和提示词内容"
    override val systemPresetSaved = "已保存系统提示词预设：%s"
    override val presetDeleted = "已删除预设"
    override val missingQuickPromptDetails = "请填写指令标题与内容"
    override val quickPromptAdded = "已添加快捷指令：%s"
    override val quickPromptDeleted = "已删除快捷指令"
    override val quickPromptsReset = "已恢复默认快捷指令"
    override val savingToGallery = "正在保存到相册…"
    override val downloadingFile = "正在下载 %s…"
    override val previewFile = "预览内容"
    override val saveToPhone = "保存到手机"
    override val openWithApp = "用其他应用打开"
    override val loadingPreview = "正在加载预览…"
    override val previewTruncated = "文件较大，仅预览前 256 KB"
    override val previewFailed = "加载预览失败：%s"
    override val previewEmpty = "（文件内容为空）"
    override val tapForOptions = "点击预览或保存"
    override val permissionMode = "权限模式"
    override val modeDefault = "默认"
    override val modeDefaultDescription = "需要时请求操作授权"
    override val modeAcceptEdits = "接受编辑"
    override val modeAcceptEditsDescription = "自动接受文件编辑，其他操作按需确认"
    override val modeAuto = "自动"
    override val modeAutoDescription = "由代理自动处理授权"
    override val modePlan = "规划"
    override val modePlanDescription = "仅查看和规划，暂不执行修改"
    override val modeChanged = "已切换权限模式：%s"
    override val renameChat = "重命名会话"
    override val chatName = "会话名称"
    override val chatRenamed = "已重命名会话"
    override val saveToGallery = "保存到相册"
    override val viewFullscreen = "放大预览"
    override val replyToMessage = "回复此消息"
    override val resetZoom = "重置缩放"
    override val writeFile = "写入文件"
    override val editFile = "修改文件"
    override val deleteFile = "删除文件"
    override val runCommand = "执行终端命令"
    override val networkRequest = "网络请求"
    override val fileChange = "写入/修改文件"
    override val actionApproval = "敏感操作确认"
    override val targetPath = "目标路径"
    override val command = "命令"
    override val details = "详情"
    override val allowOnce = "允许一次"
    override val alwaysAllow = "始终允许"
    override val deny = "拒绝"
    override val alwaysDeny = "始终拒绝"
    override val savedToLocation = "已保存到 %s"
    override val fileSaved = "已保存文件"
    override val saveFailed = "无法保存文件"
    override val downloadFailed = "下载失败（HTTP %s）"
    override val emptyResponse = "响应内容为空"
    override val openFile = "打开文件"
    override val openFileFailed = "找不到可打开此文件的应用"
    override val allStickers = "全部"
    override val classicStickers = "经典"
    override val extraStickers = "扩展"
    override val searchStickers = "搜表情…"
    override val closeStickers = "关闭表情包"
}

object EnAppStrings : AppStrings {
    override val locale = Locale.ENGLISH
    override val today = "Today"
    override val yesterday = "Yesterday"
    override val menu = "Menu"
    override val defaultLabel = "Default"
    override val modelAndThinking = "Model and thinking level"
    override val more = "More"
    override val updateSettings = "Settings (update available)"
    override val settings = "Settings"
    override val workbenchTitle = "Notices & To-Do"
    override val workbenchShort = "Notices & To-Do"
    override val desktopNoticesTab = "Notices"
    override val todoNotesTab = "To-Do"
    override val desktopNoticeDoneBadge = "Done"
    override val desktopNoticeErrorBadge = "Error"
    override val desktopNoticeDoneTitle = "%s · Completed"
    override val desktopNoticeErrorTitle = "%s · Error"
    override val desktopNoticeDefaultBody = "Desktop session finished. Tap to view."
    override val noDesktopNotices = "No desktop notices yet"
    override val noDesktopNoticesHint = "You'll get a chime whenever a desktop Antigravity task finishes"
    override val clearAllNotices = "Clear all"
    override val noticesCleared = "Notices cleared"
    override val addToTodo = "Add to To-Do"
    override val addedToTodo = "Added to To-Do"
    override val todoPlaceholder = "Add a to-do or quick note…"
    override val addTodo = "Add"
    override val noTodos = "No to-do notes yet"
    override val noTodosHint = "Jot down a task or convert a desktop notice in one tap"
    override val completedTodosSection = "Completed (%s)"
    override val editTodoTitle = "Edit note"
    override val todoDeleted = "Note deleted"
    override val tapToViewWorkbench = "Tap to view"
    override val activeSystemPresets = "Chat prompt presets (active)"
    override val systemPresets = "Chat prompt presets"
    override val resetContext = "Reset context"
    override val clearHistory = "Clear chat history"
    override val reconnecting = "Reconnecting"
    override val retry = "Retry"
    override val botOnline = "%s is online"
    override val waitingForGateway = "Waiting for the desktop gateway…"
    override val emptyChatHint = "Connect directly to Antigravity · Swipe left on a bubble to reply"
    override val scrollToBottom = "Scroll to bottom"
    override val replyTo = "Reply to %s"
    override val yourself = "yourself"
    override val fileQuote = "[File] %s"
    override val imageQuote = "[Image]"
    override val uploadingAttachment = "Uploading attachment to desktop…"
    override val animatedGif = "Animated GIF"
    override val image = "Image"
    override val file = "File"
    override val attachment = "Attachment"
    override val deleteChatTitle = "Delete this chat?"
    override val deleteChatDescription = "This chat's history will be permanently deleted."
    override val cancel = "Cancel"
    override val delete = "Delete"
    override val currentChat = "Current chat"
    override val systemPromptHelp = "Leave blank to use the desktop or persona defaults. Changes take effect on the next message and preserve chat history."
    override val save = "Save"
    override val close = "Close"
    override val awaitingApproval = "Awaiting approval"
    override val approvalTimeout = "%s s timeout"
    override val stickers = "Stickers"
    override val promptsAndPresets = "Quick prompts and presets"
    override val sendImage = "Send an image or GIF"
    override val sendFile = "Send a file"
    override val messagePlaceholder = "Message…"
    override val stop = "Stop"
    override val interruptAndSend = "Interrupt and send"
    override val send = "Send"
    override val connecting = "Connecting…"
    override val thinking = "Thinking"
    override val replying = "Replying"
    override val online = "Online"
    override val thinkingBubble = "Thinking"
    override val codeCopied = "Code copied"
    override val chatModelAndThinking = "Chat model and thinking level"
    override val availableModels = "Available models from agy"
    override val thinkingLevel = "Thinking level"
    override val lowThinking = "Low"
    override val mediumThinking = "Medium"
    override val highThinking = "High"
    override val extraThinking = "Extra high"
    override val chatChannels = "Chats"
    override val newItem = "New"
    override val startChat = "Tap to start chatting"
    override val updateTo = "Update to v%s"
    override val settingsAndUpdates = "Settings and updates"
    override val back = "Back"
    override val theme = "Theme"
    override val duskViolet = "Dusk Violet"
    override val oceanSlate = "Ocean Slate"
    override val clearDay = "Clear Day"
    override val language = "Language"
    override val followSystem = "Follow System"
    override val chatExperience = "Chat experience"
    override val bubbleSound = "Bubble sound"
    override val bubbleSoundDescription = "Play a soft bubble pop when replies arrive"
    override val backgroundNotifications = "Background notifications"
    override val backgroundNotificationsDescription = "Stay connected and show notifications in the background or on the lock screen"
    override val systemNotificationSettings = "System notification settings"
    override val naturalSplitting = "Natural Bubble Splitting"
    override val naturalSplittingDescription = "Split casual replies into short consecutive chat bubbles"
    override val desktopGateway = "Desktop gateway"
    override val tailscaleMode = "Tailscale"
    override val lanMode = "LAN"
    override val lanShort = "LAN"
    override val lanAddress = "LAN address"
    override val lanConnectionFailed = "Couldn't reach the LAN gateway. Check that your phone and desktop are on the same local network and LAN access is enabled on the desktop."
    override val gatewayConnected = "Connected to desktop gateway"
    override val disconnected = "Disconnected"
    override val settingsQrPrompt = "Scan the pairing QR code in the Antigravity desktop sidebar"
    override val scanToPair = "Scan to pair"
    override val manualSetup = "Manual setup"
    override val appUpdates = "App updates"
    override val unknown = "Unknown"
    override val currentVersion = "Current version: v%s (%s)"
    override val desktopNewVersion = "Desktop update available: %s %s"
    override val desktopVersion = "Desktop version: %s %s"
    override val downloadingInstaller = "Downloading installer from desktop… %s%%"
    override val checkingUpdate = "Checking…"
    override val checkUpdates = "Check for updates"
    override val downloading = "Downloading…"
    override val installUpdate = "Install update"
    override val alreadyLatest = "Up to date"
    override val connectGateway = "Connect to desktop gateway"
    override val encryptedConnection = "Tailscale remote or LAN direct"
    override val pairingQrPrompt = "Scan the pairing QR code in the FloatNeko desktop panel"
    override val scanGateway = "Scan to pair with the desktop gateway"
    override val pastePairingLink = "Or paste a pairing link"
    override val tailscaleAddress = "Tailscale address"
    override val pairingToken = "Pairing token"
    override val saveAndConnect = "Save and connect"
    override val quickPrompts = "Quick prompts"
    override val activeChatPresets = "Chat presets · On"
    override val chatPresets = "Chat presets"
    override val noQuickPrompts = "No quick prompts yet"
    override val restoreDefaultPrompts = "Restore default prompts"
    override val sendNow = "Send now"
    override val newQuickPrompt = "New quick prompt"
    override val promptTitleExample = "For example, translate to English or polish an email"
    override val quickPromptPlaceholder = "Enter a prompt to insert or send…"
    override val chatTitleDescription = "Current chat: %s"
    override val applyPreset = "Choose a preset"
    override val deletePreset = "Delete preset"
    override val customSystemPrompt = "Custom system prompt (optional)"
    override val systemPromptPlaceholder = "Choose a preset or write instructions. Leave blank to use the default."
    override val saveAsPreset = "Save as preset"
    override val restoreDefault = "Restore default"
    override val apply = "Apply"
    override val saveSystemPreset = "Save a system prompt preset"
    override val presetNamePlaceholder = "Give this preset a short name…"
    override val systemPromptContent = "System prompt content"
    override val reply = "Reply"
    override val notDeliveredRetry = "Undelivered · Tap to retry"
    override val copyAll = "Copy full text"
    override val copiedToClipboard = "Copied to clipboard"
    override val sendFailed = "Send failed"
    override val sending = "Sending"
    override val receivedByDesktop = "Received by desktop"
    override val you = "You"
    override val tapToDownload = "Tap to download"
    override val downloadAndOpen = "Download and open file"
    override val copyCode = "Copy code"
    override val copy = "Copy"
    override val invalidToken = "Invalid pairing token. Update it in connection settings."
    override val connectionTimeout = "Connection timed out. Check that the desktop gateway and network are running."
    override val gatewayNotRunning = "Desktop gateway is unavailable. Retrying…"
    override val unreachableNetwork = "Network unreachable. Check your LAN or Tailscale connection."
    override val gatewayUnavailable = "Cannot reach the desktop gateway. Retrying…"
    override val disconnectedRetry = "Disconnected before acknowledgement · Tap to retry"
    override val replyInterrupted = "Connection lost. The last reply may be incomplete."
    override val replyMissing = "Connection lost before the desktop replied. You can resend after reconnecting."
    override val errorRetry = "%s · Tap to retry"
    override val receivingInterrupted = "Reply interrupted: %s"
    override val missingPairingDetails = "Enter the gateway address and pairing token"
    override val pairedGateway = "Connected to the desktop gateway"
    override val invalidQr = "No valid gateway pairing QR code found"
    override val foundVersion = "Update available: v%s"
    override val latestVersion = "You're on the latest version, v%s"
    override val allowUnknownApps = "Allow installation from this source, then return and tap Install update again."
    override val themeChanged = "Theme changed to %s"
    override val soundEnabled = "Message sound on"
    override val soundDisabled = "Message sound off"
    override val notificationsEnabled = "Background notifications on"
    override val notificationsDisabled = "Background notifications off"
    override val splittingEnabled = "Natural Bubble Splitting enabled"
    override val splittingDisabled = "Switched to a single streaming reply"
    override val cannotReadFile = "Cannot read the selected file"
    override val emptySelectedFile = "The selected file is empty"
    override val fileSizeLimit = "The file exceeds the 25 MB limit"
    override val offlineRetry = "Desktop gateway disconnected · Tap to retry"
    override val offlineUndelivered = "Message undelivered. The desktop gateway is disconnected."
    override val sendDisconnectedRetry = "Sending failed after disconnecting · Tap to retry"
    override val reconnectToRetry = "Sending failed. Reconnect and tap to retry."
    override val ackTimeoutRetry = "Desktop acknowledgement timed out · Tap to retry"
    override val ackTimeout = "No desktop acknowledgement. Tap below the bubble to retry."
    override val newChat = "New chat %s"
    override val chatCleared = "Chat history cleared"
    override val contextReset = "Started a fresh context"
    override val defaultModel = "Default model"
    override val modelChanged = "Model changed to %s"
    override val thinkingLevelChanged = "Thinking level: %s"
    override val systemPromptApplied = "Chat prompt applied for the next message"
    override val systemPromptCleared = "Chat prompt restored to default"
    override val missingPresetDetails = "Enter a preset name and prompt"
    override val systemPresetSaved = "System prompt preset saved: %s"
    override val presetDeleted = "Preset deleted"
    override val missingQuickPromptDetails = "Enter a quick prompt title and content"
    override val quickPromptAdded = "Quick prompt added: %s"
    override val quickPromptDeleted = "Quick prompt deleted"
    override val quickPromptsReset = "Default quick prompts restored"
    override val savingToGallery = "Saving to gallery…"
    override val downloadingFile = "Downloading %s…"
    override val previewFile = "Preview"
    override val saveToPhone = "Save to phone"
    override val openWithApp = "Open with other app"
    override val loadingPreview = "Loading preview…"
    override val previewTruncated = "Large file: showing first 256 KB"
    override val previewFailed = "Preview failed: %s"
    override val previewEmpty = "(Empty file)"
    override val tapForOptions = "Tap to preview or save"
    override val permissionMode = "Permission Mode"
    override val modeDefault = "Default"
    override val modeDefaultDescription = "Ask for approval when required"
    override val modeAcceptEdits = "Accept Edits"
    override val modeAcceptEditsDescription = "Accept file edits automatically and ask about other actions as needed"
    override val modeAuto = "Auto"
    override val modeAutoDescription = "Let the agent handle approvals automatically"
    override val modePlan = "Plan"
    override val modePlanDescription = "Inspect and plan before making changes"
    override val modeChanged = "Permission mode changed to %s"
    override val renameChat = "Rename Chat"
    override val chatName = "Chat name"
    override val chatRenamed = "Chat renamed"
    override val saveToGallery = "Save to Gallery"
    override val viewFullscreen = "View Fullscreen"
    override val replyToMessage = "Reply"
    override val resetZoom = "Reset zoom"
    override val writeFile = "Write File"
    override val editFile = "Edit File"
    override val deleteFile = "Delete File"
    override val runCommand = "Run Command"
    override val networkRequest = "Network Request"
    override val fileChange = "File Change"
    override val actionApproval = "Action Approval"
    override val targetPath = "Target path"
    override val command = "Command"
    override val details = "Details"
    override val allowOnce = "Allow once"
    override val alwaysAllow = "Always allow"
    override val deny = "Deny"
    override val alwaysDeny = "Always deny"
    override val savedToLocation = "Saved to %s"
    override val fileSaved = "File saved"
    override val saveFailed = "Could not save file"
    override val downloadFailed = "Download failed (HTTP %s)"
    override val emptyResponse = "Empty response"
    override val openFile = "Open file"
    override val openFileFailed = "No app can open this file"
    override val allStickers = "All"
    override val classicStickers = "Classic"
    override val extraStickers = "Extras"
    override val searchStickers = "Search stickers…"
    override val closeStickers = "Close stickers"
}


private val englishPresets = mapOf(
    "sys_default" to ("Default" to ""),
    "sys_concise" to ("Concise and practical" to
        "Lead with the answer and actionable steps. Keep the introduction brief and present key points concisely."),
    "sys_coder" to ("Code architecture and debugging" to
        "Identify the root cause, then propose the smallest precise change. Explain edge cases and how to verify the fix. Avoid presenting unverified code or results as tested."),
    "sys_translate" to ("English and Chinese translation" to
        "Translate into natural, fluent language while preserving meaning and technical terminology. Return only the translation unless asked for more."),
    "sys_english" to ("English conversation practice" to
        "Chat with me in everyday English. End each reply with one or two brief suggestions in Chinese on how I can phrase things more naturally."),
    "sys_review" to ("Paper and document review" to
        "Review the logic, clarity of structure, and professionalism of the wording. Point out issues directly and show how to revise them."),
    "qp_summary" to ("Summarize key points" to "Summarize the content above in three to five concise bullet points:"),
    "qp_translate" to ("Translate to Chinese" to "Translate the following into natural, fluent Chinese:\n"),
    "qp_polish" to ("Polish wording" to "Make this clearer and more polished:\n"),
    "qp_debug" to ("Debug issue" to "Find the root cause of this issue and suggest the smallest fix:\n"),
    "qp_explain" to ("Explain code" to "Explain what this code does and identify potential risks in plain language:\n"),
    "qp_continue" to ("Continue in more detail" to "Expand on the conclusions above."),
)
