package com.floatneko.mobile.data

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.floatneko.mobile.AppApplication
import com.floatneko.mobile.BuildConfig
import com.floatneko.mobile.service.ApkUpdater
import com.floatneko.mobile.service.DownloadedAttachment
import com.floatneko.mobile.service.FileDownloader
import com.floatneko.mobile.service.TextPreviewResult
import com.floatneko.mobile.ui.i18n.AppLanguage
import com.floatneko.mobile.ui.i18n.resolveAppStrings
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl

data class StreamingBubble(
    val messageId: String,
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
)

data class LegacyAttachmentSave(
    val attachment: DownloadedAttachment,
    val initialDirectory: String,
    val openAfter: Boolean,
)

data class ChatUiState(
    val config: ConnectionConfig,
    val theme: AppTheme,
    val tailscaleUrl: String = "",
    val lanUrl: String = "",
    val connectionMode: ConnectionMode = ConnectionMode.TAILSCALE,
    val soundEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val segmentedChat: Boolean = true,
    val wsConnected: Boolean = false,
    val bootstrapping: Boolean = false,
    val offlineReason: String = "",
    val meta: ServerMeta? = null,
    val stickers: List<Sticker> = emptyList(),
    val stickerByName: Map<String, Sticker> = emptyMap(),
    val chats: List<ChatThread> = emptyList(),
    val activeChatId: String = "default",
    val messagesByChat: Map<String, List<ChatMessage>> = emptyMap(),
    val streamingByChat: Map<String, StreamingBubble> = emptyMap(),
    val animatedMessageIds: Set<String> = emptySet(),
    val chatStates: Map<String, ChatState> = emptyMap(),
    val replyTo: ChatMessage? = null,
    val pendingImage: PendingImage? = null,
    val uploadingImage: Boolean = false,
    val permissionRequest: PermissionRequest? = null,
    val showPairing: Boolean = false,
    val preferredPairingMode: ConnectionMode? = null,
    val showSettings: Boolean = false,
    val pairingTesting: Boolean = false,
    val pairingError: String = "",
    val checkingUpdate: Boolean = false,
    val updateDownloading: Boolean = false,
    val updateProgress: Int = 0,
    val updateError: String = "",
    val systemPresets: List<PromptPreset> = DEFAULT_SYSTEM_PROMPT_PRESETS,
    val quickPrompts: List<PromptPreset> = DEFAULT_QUICK_PROMPTS,
    val toast: String = "",
    val language: AppLanguage = AppLanguage.SYSTEM,
    val desktopEvents: List<DesktopEvent> = emptyList(),
    val todos: List<TodoNote> = emptyList(),
    val showWorkbench: Boolean = false,
    val workbenchTab: WorkbenchTab = WorkbenchTab.NOTICES,
    val activeDesktopBanner: DesktopEvent? = null,
    val desktopBannerCount: Int = 0,
    val legacyAttachmentSaves: List<LegacyAttachmentSave> = emptyList(),
) {
    val unreadDesktopCount: Int get() = desktopEvents.count { !it.read }
    val pendingTodoCount: Int get() = todos.count { !it.done }

    val activeChat: ChatThread?
        get() = chats.firstOrNull { it.id == activeChatId } ?: chats.firstOrNull()
    val activeMessages: List<ChatMessage>
        get() = messagesByChat[activeChatId].orEmpty()
    val activeStreaming: StreamingBubble?
        get() = streamingByChat[activeChatId]
    val activeState: ChatState
        get() = chatStates[activeChatId] ?: ChatState.IDLE
    val hasNewVersion: Boolean
        get() = (meta?.latestApk?.versionCode ?: 0) > BuildConfig.VERSION_CODE
}

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AppApplication
    private val prefs = app.prefs
    private val safeHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable !is CancellationException) {
            _uiState.update {
                it.copy(
                    bootstrapping = false,
                    offlineReason = friendlyError(throwable),
                )
            }
        }
    }

    val gateway: GatewayClient = app.gateway

    private val initialTheme = prefs.loadTheme()
    private val _theme = MutableStateFlow(initialTheme)
    val theme: StateFlow<AppTheme> = _theme.asStateFlow()

    private val _startupReady = MutableStateFlow(false)
    val startupReady: StateFlow<Boolean> = _startupReady.asStateFlow()

    private val initialConfig = prefs.loadConnection()
    private val initialMode = prefs.loadConnectionMode(initialConfig.serverUrl)
    private val _uiState = MutableStateFlow(
        ChatUiState(
            config = initialConfig,
            theme = initialTheme,
            tailscaleUrl = prefs.loadTailscaleUrl().ifBlank {
                initialConfig.serverUrl.takeIf { initialMode == ConnectionMode.TAILSCALE }.orEmpty()
            },
            lanUrl = prefs.loadLanUrl().ifBlank {
                initialConfig.serverUrl.takeIf { initialMode == ConnectionMode.LAN }.orEmpty()
            },
            connectionMode = initialMode,
            language = prefs.loadLanguage(),
            soundEnabled = prefs.loadSoundEnabled(),
            notificationsEnabled = prefs.loadNotificationsEnabled(),
            segmentedChat = prefs.loadSegmentedChat(),
            wsConnected = app.isWsConnected,
            systemPresets = prefs.loadSystemPresets(),
            quickPrompts = prefs.loadQuickPrompts(),
        ),
    )
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private val strings get() = resolveAppStrings(_uiState.value.language)

    private var bootstrapJob: Job? = null
    private var retryJob: Job? = null
    private var desktopBannerJob: Job? = null
    private var workbenchRefreshJob: Job? = null
    private val noticeMutations = Mutex()
    private val todoMutations = Mutex()
    private var noticeRevision = 0L
    private var todoRevision = 0L
    private var hasBootstrapped = false
    private val pendingAckJobs = mutableMapOf<String, Job>()
    private val userCancelledChats = mutableSetOf<String>()

    init {
        observeGatewayEvents()
        bootstrap(_uiState.value.config)
    }

    private fun friendlyError(error: Throwable): String {
        val raw = error.message.orEmpty()
        return when {
            raw.contains("配对令牌无效") || raw.contains("401") -> strings.invalidToken
            raw.contains("timeout", true) || raw.contains("timed out", true) -> strings.connectionTimeout
            raw.contains("refused", true) || raw.contains("failed to connect", true) -> strings.gatewayNotRunning
            raw.contains("unable to resolve host", true) || raw.contains("unreachable", true) -> strings.unreachableNetwork
            raw.isNotBlank() -> raw.take(80)
            else -> strings.gatewayUnavailable
        }
    }

    private fun observeGatewayEvents() {
        viewModelScope.launch(safeHandler) {
            gateway.events.collect { event ->
                when (event) {
                    is GatewayEvent.Connected -> {
                        val wasConnected = _uiState.value.wsConnected
                        if (!event.connected) {
                            pendingAckJobs.values.forEach { it.cancel() }
                            pendingAckJobs.clear()
                        }
                        _uiState.update { state ->
                            if (!event.connected) {
                                val nextMessages = state.messagesByChat.toMutableMap()
                                // Mark any unacknowledged pending user messages as failed
                                for ((cid, list) in nextMessages) {
                                    if (list.any { it.pending }) {
                                        nextMessages[cid] = list.map { m ->
                                            if (m.pending) {
                                                m.copy(
                                                    pending = false,
                                                    failed = true,
                                                    failureReason = strings.disconnectedRetry,
                                                )
                                            } else {
                                                m
                                            }
                                        }
                                    }
                                }
                                // Surface a gentle inline notice if a reply was interrupted mid-flight
                                for ((cid, st) in state.chatStates) {
                                    if (st != ChatState.IDLE && !userCancelledChats.remove(cid)) {
                                        val existing = nextMessages[cid].orEmpty()
                                        val streamingPartial = state.streamingByChat[cid]
                                        val updatedList = existing.toMutableList()
                                        if (streamingPartial != null && streamingPartial.text.isNotBlank()) {
                                            updatedList.add(
                                                ChatMessage(
                                                    id = streamingPartial.messageId,
                                                    chatId = cid,
                                                    role = "assistant",
                                                    text = streamingPartial.text,
                                                    createdAt = streamingPartial.createdAt,
                                                ),
                                            )
                                        }
                                        val noticeText = if (streamingPartial != null && streamingPartial.text.isNotBlank()) {
                                            strings.replyInterrupted
                                        } else {
                                            strings.replyMissing
                                        }
                                        if (updatedList.lastOrNull()?.isSystemNotice != true) {
                                            updatedList.add(
                                                ChatMessage(
                                                    id = "notice-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(4)}",
                                                    chatId = cid,
                                                    role = "system",
                                                    text = noticeText,
                                                    createdAt = System.currentTimeMillis(),
                                                    isSystemNotice = true,
                                                ),
                                            )
                                        }
                                        nextMessages[cid] = updatedList
                                    }
                                }
                                state.copy(
                                    wsConnected = false,
                                    messagesByChat = nextMessages,
                                    chatStates = emptyMap(),
                                    streamingByChat = emptyMap(),
                                )
                            } else {
                                state.copy(
                                    wsConnected = true,
                                    offlineReason = "",
                                )
                            }
                        }
                        if (event.connected && (!wasConnected || !hasBootstrapped)) {
                            syncDataQuietly(_uiState.value.config)
                        }
                    }
                    is GatewayEvent.Status -> {
                        if (event.state == ChatState.IDLE) {
                            userCancelledChats.remove(event.chatId)
                        }
                        _uiState.update { state ->
                            val nextStreaming = if (event.state == ChatState.IDLE) {
                                state.streamingByChat - event.chatId
                            } else {
                                state.streamingByChat
                            }
                            state.copy(
                                chatStates = state.chatStates + (event.chatId to event.state),
                                streamingByChat = nextStreaming,
                            )
                        }
                    }
                    is GatewayEvent.MessageAck -> {
                        event.clientMsgId?.let { cid ->
                            pendingAckJobs.remove(cid)?.cancel()
                        }
                        _uiState.update { state ->
                            val list = state.messagesByChat[event.chatId].orEmpty().toMutableList()
                            val idx = if (event.clientMsgId != null) {
                                list.indexOfFirst { it.id == event.clientMsgId }
                            } else {
                                -1
                            }
                            val acked = event.message.copy(pending = false, failed = false, failureReason = null)
                            if (idx >= 0) {
                                list[idx] = acked
                            } else if (list.none { it.id == acked.id }) {
                                list.add(acked)
                            }
                            state.copy(messagesByChat = state.messagesByChat + (event.chatId to list))
                        }
                    }
                    is GatewayEvent.AssistantStart -> {
                        _uiState.update { state ->
                            state.copy(
                                streamingByChat = state.streamingByChat + (
                                    event.chatId to StreamingBubble(event.messageId, "")
                                ),
                            )
                        }
                    }
                    is GatewayEvent.AssistantDelta -> {
                        _uiState.update { state ->
                            val curr = state.streamingByChat[event.chatId]
                            val nextBubble = if (curr != null && curr.messageId == event.messageId) {
                                curr.copy(text = curr.text + event.delta)
                            } else {
                                StreamingBubble(event.messageId, event.delta)
                            }
                            state.copy(
                                streamingByChat = state.streamingByChat + (event.chatId to nextBubble),
                            )
                        }
                    }
                    is GatewayEvent.AssistantDone -> {
                        _uiState.update { state ->
                            val list = state.messagesByChat[event.chatId].orEmpty().toMutableList()
                            val idx = list.indexOfFirst { it.id == event.message.id }
                            if (idx >= 0) list[idx] = event.message else list.add(event.message)
                            val updatedChats = state.chats.map { c ->
                                if (c.id == event.chatId) {
                                    c.copy(
                                        updatedAt = event.message.createdAt,
                                        lastMessagePreview = event.message.text.take(48),
                                    )
                                } else {
                                    c
                                }
                            }
                            val wasStreamed = state.streamingByChat[event.chatId]?.messageId == event.message.id
                            state.copy(
                                messagesByChat = state.messagesByChat + (event.chatId to list),
                                streamingByChat = if (wasStreamed) state.streamingByChat - event.chatId else state.streamingByChat,
                                animatedMessageIds = if (wasStreamed || idx >= 0) {
                                    state.animatedMessageIds
                                } else {
                                    state.animatedMessageIds + event.message.id
                                },
                                chats = updatedChats,
                            )
                        }
                        refreshMetaQuietly()
                    }
                    is GatewayEvent.PersonaUpdated -> {
                        val cfg = _uiState.value.config
                        viewModelScope.launch(safeHandler) {
                            runCatching {
                                val meta = fetchMeta(cfg)
                                val stickers = runCatching { gateway.getStickers(cfg) }.getOrDefault(emptyList())
                                _uiState.update {
                                    if (it.config != cfg) return@update it
                                    it.copy(
                                        meta = meta,
                                        stickers = stickers,
                                        stickerByName = stickers.associateBy { s -> s.name },
                                    )
                                }
                            }
                        }
                    }
                    is GatewayEvent.DesktopEventReceived -> {
                        val notice = event.event
                        updateDesktopEvents { events ->
                            (listOf(notice) + events.filterNot { it.id == notice.id }).take(100)
                        }
                        if (app.isForeground && event.receivedInForeground) {
                            if (isViewingNotices()) {
                                markAllDesktopEventsRead()
                            } else if (!_uiState.value.showWorkbench) {
                                desktopBannerJob?.cancel()
                                _uiState.update { current ->
                                    val nextCount = if (current.activeDesktopBanner != null) {
                                        current.desktopBannerCount + 1
                                    } else {
                                        1
                                    }
                                    current.copy(activeDesktopBanner = notice, desktopBannerCount = nextCount)
                                }
                                desktopBannerJob = viewModelScope.launch {
                                    delay(5000L)
                                    if (_uiState.value.activeDesktopBanner?.id == notice.id) {
                                        dismissDesktopBanner()
                                    }
                                }
                            }
                        }
                    }
                    GatewayEvent.DesktopEventsRead -> updateDesktopEvents { events ->
                        events.map { it.copy(read = true) }
                    }
                    is GatewayEvent.DesktopEventDeleted -> {
                        updateDesktopEvents { events -> events.filterNot { it.id == event.id } }
                        if (_uiState.value.activeDesktopBanner?.id == event.id) dismissDesktopBanner()
                    }
                    GatewayEvent.DesktopEventsCleared -> {
                        updateDesktopEvents { emptyList() }
                        dismissDesktopBanner()
                    }
                    is GatewayEvent.TodosUpdated -> replaceTodos(event.todos)
                    is GatewayEvent.Permission -> {
                        _uiState.update { it.copy(permissionRequest = event.request) }
                    }
                    is GatewayEvent.PermissionResolved -> {
                        _uiState.update { state ->
                            if (state.permissionRequest?.requestId == event.requestId) {
                                state.copy(permissionRequest = null)
                            } else {
                                state
                            }
                        }
                    }
                    is GatewayEvent.Error -> {
                        _uiState.update { state ->
                            val connectionError = event.chatId == null && !state.wsConnected
                            val cid = event.chatId ?: state.activeChatId
                            val nextStates = if (event.chatId != null) {
                                state.chatStates + (event.chatId to ChatState.IDLE)
                            } else {
                                state.chatStates
                            }
                            val nextStreaming = if (event.chatId != null) {
                                state.streamingByChat - event.chatId
                            } else {
                                state.streamingByChat
                            }
                            val currentList = state.messagesByChat[cid].orEmpty()
                            val hasPending = currentList.any { it.pending }
                            val updatedList = if (hasPending) {
                                currentList.map { m ->
                                    if (m.pending) {
                                        pendingAckJobs.remove(m.id)?.cancel()
                                        m.copy(
                                            pending = false,
                                            failed = true,
                                            failureReason = strings.errorRetry.format(event.message),
                                        )
                                    } else {
                                        m
                                    }
                                }
                            } else {
                                currentList + ChatMessage(
                                    id = "notice-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(4)}",
                                    chatId = cid,
                                    role = "system",
                                    text = strings.receivingInterrupted.format(event.message),
                                    createdAt = System.currentTimeMillis(),
                                    isSystemNotice = true,
                                )
                            }
                            state.copy(
                                messagesByChat = state.messagesByChat + (cid to updatedList),
                                chatStates = nextStates,
                                streamingByChat = nextStreaming,
                                offlineReason = if (connectionError) event.message else state.offlineReason,
                                permissionRequest = if (connectionError) null else state.permissionRequest,
                            )
                        }
                        showToast(event.message)
                    }
                }
            }
        }
    }

    private suspend fun fetchMeta(config: ConnectionConfig): ServerMeta =
        gateway.getMeta(config).also { rememberGatewayEndpoints(config, it) }

    private fun rememberGatewayEndpoints(config: ConnectionConfig, meta: ServerMeta) {
        if (_uiState.value.config != config) return
        fun endpoint(ip: String?): String? = ip?.trim()?.takeIf { it.isNotEmpty() }?.let {
            runCatching {
                HttpUrl.Builder().scheme("http").host(it).port(meta.port).build().toString().trimEnd('/')
            }.getOrNull()
        }

        val tailscaleUrl = endpoint(meta.tailscaleIp)
        val lanUrl = endpoint(meta.lanIp)
        tailscaleUrl?.let(prefs::saveTailscaleUrl)
        lanUrl?.let(prefs::saveLanUrl)
        _uiState.update {
            it.copy(tailscaleUrl = tailscaleUrl ?: it.tailscaleUrl, lanUrl = lanUrl ?: it.lanUrl)
        }
    }

    private fun refreshMetaQuietly() {
        val cfg = _uiState.value.config
        viewModelScope.launch(safeHandler) {
            runCatching { fetchMeta(cfg) }.onSuccess { meta ->
                _uiState.update { if (it.config == cfg) it.copy(meta = meta) else it }
            }
        }
    }

    private fun refreshWorkbench(config: ConnectionConfig) {
        if (config.serverUrl.isBlank() || config.token.isBlank()) return
        workbenchRefreshJob?.cancel()
        workbenchRefreshJob = viewModelScope.launch {
            val noticeRevisionAtStart = noticeRevision
            val todoRevisionAtStart = todoRevision
            launch {
                runCatching { gateway.listDesktopEvents(config) }.onSuccess { response ->
                    if (_uiState.value.config == config && noticeRevision == noticeRevisionAtStart) {
                        updateDesktopEvents {
                            response.events.sortedByDescending { it.createdAt }.distinctBy { it.id }.take(100)
                        }
                        if (app.isForeground && isViewingNotices()) markAllDesktopEventsRead()
                    }
                }
            }
            launch {
                runCatching { gateway.listTodos(config) }.onSuccess { todos ->
                    if (_uiState.value.config == config && todoRevision == todoRevisionAtStart &&
                        !todoMutations.isLocked
                    ) {
                        replaceTodos(todos)
                    }
                }
            }
        }
    }

    private fun syncDataQuietly(config: ConnectionConfig) {
        refreshWorkbench(config)
        viewModelScope.launch(safeHandler) {
            try {
                supervisorScope {
                    val metaDef = async { fetchMeta(config) }
                    val stickersDef = async { gateway.getStickers(config) }
                    val chatsDef = async { gateway.listChats(config) }

                    val meta = metaDef.await()
                    val stickers = stickersDef.await()
                    val chats = chatsDef.await()
                    val currentActive = _uiState.value.activeChatId
                    val targetChatId = chats.firstOrNull { it.id == currentActive }?.id
                        ?: chats.firstOrNull()?.id
                        ?: "default"
                    val messages = gateway.listMessages(config, targetChatId, 150)

                    if (_uiState.value.config != config) return@supervisorScope
                    hasBootstrapped = true
                    retryJob?.cancel()
                    _uiState.update { state ->
                        state.copy(
                            config = config,
                            meta = meta,
                            stickers = stickers,
                            stickerByName = stickers.associateBy { it.name },
                            chats = chats,
                            activeChatId = targetChatId,
                            messagesByChat = state.messagesByChat + (targetChatId to messages),
                            bootstrapping = false,
                            offlineReason = "",
                            pairingError = "",
                        )
                    }
                }
            } catch (_: Exception) {
                // Keep UI alive; WebSocket reconnect loop or retry loop will recover
            }
        }
    }

    fun bootstrap(config: ConnectionConfig, manual: Boolean = false) {
        if (config.serverUrl.isBlank() || config.token.isBlank()) {
            _uiState.update { it.copy(showPairing = true, bootstrapping = false) }
            _startupReady.value = true
            return
        }
        bootstrapJob?.cancel()
        retryJob?.cancel()
        bootstrapJob = viewModelScope.launch(safeHandler) {
            _uiState.update {
                it.copy(
                    bootstrapping = true,
                    offlineReason = if (manual) "" else it.offlineReason,
                )
            }
            try {
                // supervisorScope ensures a failing child async NEVER cancels/crashes the parent Job!
                supervisorScope {
                    val metaDef = async { fetchMeta(config) }
                    val stickersDef = async { gateway.getStickers(config) }
                    val chatsDef = async { gateway.listChats(config) }

                    val chats = chatsDef.await()
                    val currentActive = _uiState.value.activeChatId
                    val targetChatId = chats.firstOrNull { it.id == currentActive }?.id
                        ?: chats.firstOrNull()?.id
                        ?: "default"
                    val messagesDef = async { gateway.listMessages(config, targetChatId, 150) }

                    val meta = metaDef.await()
                    val stickers = runCatching { stickersDef.await() }.getOrDefault(_uiState.value.stickers)
                    val messages = messagesDef.await()

                    hasBootstrapped = true
                    _uiState.update { state ->
                        state.copy(
                            config = config,
                            meta = meta,
                            stickers = stickers,
                            stickerByName = stickers.associateBy { it.name },
                            chats = chats,
                            activeChatId = targetChatId,
                            messagesByChat = state.messagesByChat + (targetChatId to messages),
                            bootstrapping = false,
                            offlineReason = "",
                            showPairing = false,
                            pairingError = "",
                        )
                    }
                    _startupReady.value = true
                }
                refreshWorkbench(config)
                gateway.connectWebSocket(config)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val reason = friendlyError(e)
                _uiState.update {
                    it.copy(
                        bootstrapping = false,
                        offlineReason = reason,
                        pairingError = reason,
                    )
                }
                _startupReady.value = true
                if (manual) showToast(reason)
                scheduleAutoRetry(config)
            }
        }
    }

    private fun scheduleAutoRetry(config: ConnectionConfig) {
        retryJob?.cancel()
        retryJob = viewModelScope.launch(safeHandler) {
            delay(4500)
            if (!hasBootstrapped && _uiState.value.config == config && !_uiState.value.showPairing) {
                bootstrap(config, manual = false)
            }
        }
    }

    fun retryNow() {
        bootstrap(_uiState.value.config, manual = true)
    }

    fun switchConnectionMode(mode: ConnectionMode) {
        val state = _uiState.value
        if (state.pairingTesting) return
        val targetUrl = when (mode) {
            state.connectionMode -> state.config.serverUrl
            ConnectionMode.LAN -> state.lanUrl
            ConnectionMode.TAILSCALE -> state.tailscaleUrl
        }
        if (targetUrl.isBlank() || state.config.token.isBlank()) {
            _uiState.update {
                it.copy(showSettings = false, showPairing = true, preferredPairingMode = mode, pairingError = "")
            }
        } else if (targetUrl == state.config.serverUrl) {
            if (state.connectionMode != mode) prefs.saveConnection(state.config, mode)
            _uiState.update { it.copy(connectionMode = mode, pairingError = "") }
            if (!state.wsConnected) retryNow()
        } else {
            saveAndConnect(targetUrl, state.config.token, mode)
        }
    }

    fun saveAndConnect(
        serverUrl: String,
        token: String,
        mode: ConnectionMode = detectConnectionModeFromUrl(serverUrl),
    ) {
        if (_uiState.value.pairingTesting) return
        val cfg = ConnectionConfig(normalizeBaseUrl(serverUrl), token.trim())
        if (cfg.serverUrl.isBlank() || cfg.token.isBlank()) {
            _uiState.update { it.copy(pairingError = strings.missingPairingDetails) }
            return
        }
        _uiState.update { it.copy(pairingTesting = true, pairingError = "") }
        viewModelScope.launch(safeHandler) {
            try {
                val meta = gateway.getMeta(cfg)
                prefs.saveConnection(cfg, mode)
                desktopBannerJob?.cancel()
                desktopBannerJob = null
                hasBootstrapped = false
                _uiState.update {
                    it.copy(
                        config = cfg,
                        meta = meta,
                        tailscaleUrl = prefs.loadTailscaleUrl(),
                        lanUrl = prefs.loadLanUrl(),
                        connectionMode = mode,
                        wsConnected = it.wsConnected && it.config == cfg,
                        desktopEvents = if (it.config.token == cfg.token) it.desktopEvents else emptyList(),
                        todos = if (it.config.token == cfg.token) it.todos else emptyList(),
                        activeDesktopBanner = null,
                        desktopBannerCount = 0,
                        pairingTesting = false,
                        showPairing = false,
                        preferredPairingMode = null,
                        offlineReason = "",
                    )
                }
                rememberGatewayEndpoints(cfg, meta)
                bootstrap(cfg, manual = false)
                showToast(strings.pairedGateway)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val error = friendlyError(e)
                val reason = if (mode == ConnectionMode.LAN && e is IOException && error != strings.invalidToken) {
                    strings.lanConnectionFailed
                } else {
                    error
                }
                _uiState.update {
                    it.copy(
                        pairingTesting = false,
                        pairingError = reason,
                    )
                }
                when {
                    _uiState.value.showSettings -> Toast.makeText(app, reason, Toast.LENGTH_LONG).show()
                    !_uiState.value.showPairing -> showToast(reason)
                    else -> Unit
                }
            }
        }
    }

    fun openWorkbench(open: Boolean, tab: WorkbenchTab = _uiState.value.workbenchTab) {
        if (open) {
            desktopBannerJob?.cancel()
            desktopBannerJob = null
            _uiState.update {
                it.copy(showWorkbench = true, workbenchTab = tab, activeDesktopBanner = null, desktopBannerCount = 0)
            }
            app.notifications.clearDesktopEventNotifications()
            refreshWorkbench(_uiState.value.config)
            if (tab == WorkbenchTab.NOTICES) markAllDesktopEventsRead()
        } else {
            _uiState.update { it.copy(showWorkbench = false, workbenchTab = tab) }
        }
    }

    fun selectWorkbenchTab(tab: WorkbenchTab) {
        _uiState.update { it.copy(workbenchTab = tab) }
        if (tab == WorkbenchTab.NOTICES) markAllDesktopEventsRead()
    }

    fun dismissDesktopBanner() {
        desktopBannerJob?.cancel()
        desktopBannerJob = null
        _uiState.update { it.copy(activeDesktopBanner = null, desktopBannerCount = 0) }
    }

    private fun isViewingNotices(): Boolean =
        _uiState.value.let { it.showWorkbench && it.workbenchTab == WorkbenchTab.NOTICES }

    private fun updateDesktopEvents(update: (List<DesktopEvent>) -> List<DesktopEvent>) {
        noticeRevision++
        _uiState.update { it.copy(desktopEvents = update(it.desktopEvents)) }
    }

    private fun replaceTodos(todos: List<TodoNote>) {
        todoRevision++
        _uiState.update { it.copy(todos = todos) }
    }

    fun markAllDesktopEventsRead() {
        if (_uiState.value.unreadDesktopCount == 0) return
        mutateWorkbench(noticeMutations, showError = false) { config ->
            val unread = _uiState.value.desktopEvents.filterNot { it.read }.map { it.id }.toSet()
            if (unread.isEmpty()) return@mutateWorkbench
            gateway.markAllDesktopEventsRead(config)
            if (_uiState.value.config == config) {
                updateDesktopEvents { events ->
                    events.map { if (it.id in unread) it.copy(read = true) else it }
                }
            }
        }
    }

    fun deleteDesktopEvent(id: String) {
        mutateWorkbench(noticeMutations) { config ->
            gateway.deleteDesktopEvent(config, id)
            if (_uiState.value.config == config) {
                updateDesktopEvents { events -> events.filterNot { it.id == id } }
                if (_uiState.value.activeDesktopBanner?.id == id) dismissDesktopBanner()
            }
        }
    }

    fun clearDesktopEvents() {
        mutateWorkbench(noticeMutations) { config ->
            val ids = _uiState.value.desktopEvents.map { it.id }.toSet()
            gateway.clearDesktopEvents(config)
            if (_uiState.value.config == config) {
                updateDesktopEvents { events -> events.filterNot { it.id in ids } }
                if (_uiState.value.activeDesktopBanner?.id in ids) dismissDesktopBanner()
                showToast(strings.noticesCleared)
            }
        }
    }

    fun addTodo(text: String, sourceEventId: String? = null) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        mutateTodos(feedback = { if (sourceEventId != null) strings.addedToTodo else "" }) { config ->
            gateway.addTodo(config, trimmed, sourceEventId)
        }
    }

    fun toggleTodo(todo: TodoNote) {
        mutateWorkbench(todoMutations) { config ->
            val notes = _uiState.value.todos
            val current = notes.firstOrNull { it.id == todo.id } ?: return@mutateWorkbench
            val done = !current.done
            replaceTodos(notes.map { if (it.id == current.id) it.copy(done = done) else it })
            val revision = todoRevision
            try {
                val updated = gateway.updateTodo(config, current.id, done = done)
                if (_uiState.value.config == config && todoRevision == revision) replaceTodos(updated)
            } catch (error: Exception) {
                if (_uiState.value.config == config && todoRevision == revision) replaceTodos(notes)
                throw error
            }
        }
    }

    fun editTodo(id: String, newText: String) {
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) return
        mutateTodos { config -> gateway.updateTodo(config, id, text = trimmed) }
    }

    fun deleteTodo(id: String) {
        mutateTodos(feedback = { strings.todoDeleted }) { config -> gateway.deleteTodo(config, id) }
    }

    private fun mutateTodos(
        feedback: () -> String = { "" },
        mutate: suspend (ConnectionConfig) -> List<TodoNote>,
    ) {
        mutateWorkbench(todoMutations) { config ->
            val revision = todoRevision
            val updated = mutate(config)
            if (_uiState.value.config == config) {
                if (todoRevision == revision) replaceTodos(updated)
                showToast(feedback())
            }
        }
    }

    private fun mutateWorkbench(
        mutex: Mutex,
        showError: Boolean = true,
        mutate: suspend (ConnectionConfig) -> Unit,
    ) {
        val config = _uiState.value.config
        if (config.serverUrl.isBlank() || config.token.isBlank()) return
        viewModelScope.launch {
            mutex.withLock {
                if (_uiState.value.config != config) return@withLock
                try {
                    mutate(config)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    if (showError && _uiState.value.config == config) showToast(friendlyError(error))
                }
            }
        }
    }

    fun openPairing(open: Boolean) {
        _uiState.update { it.copy(showPairing = open, preferredPairingMode = null, pairingError = "") }
    }

    fun openSettings(open: Boolean) {
        _uiState.update { it.copy(showSettings = open, pairingError = "", updateError = "") }
        if (open) refreshMetaQuietly()
    }

    fun applyQrPairing(raw: String) {
        val parsed = parsePairingLink(raw)
        if (parsed == null || parsed.token.isBlank()) {
            reportInvalidPairingQr()
            return
        }
        saveAndConnect(parsed.serverUrl, parsed.token)
    }

    fun reportInvalidPairingQr() {
        _uiState.update { it.copy(pairingError = strings.invalidQr) }
        if (!_uiState.value.showPairing) showToast(strings.invalidQr)
    }

    fun checkForUpdate() {
        val cfg = _uiState.value.config
        viewModelScope.launch(safeHandler) {
            _uiState.update { it.copy(checkingUpdate = true, updateError = "") }
            try {
                val meta = fetchMeta(cfg)
                _uiState.update {
                    if (it.config == cfg) it.copy(meta = meta, checkingUpdate = false) else it.copy(checkingUpdate = false)
                }
                if (_uiState.value.config != cfg) return@launch
                val latest = meta.latestApk
                val latestCode = latest?.versionCode ?: 0
                if (latestCode > BuildConfig.VERSION_CODE) {
                    showToast(strings.foundVersion.format(latest?.versionName ?: latestCode))
                } else {
                    showToast(strings.latestVersion.format(BuildConfig.VERSION_NAME))
                }
            } catch (e: Exception) {
                val msg = friendlyError(e)
                _uiState.update { it.copy(checkingUpdate = false, updateError = msg) }
                showToast(msg)
            }
        }
    }

    fun downloadAndInstallUpdate(context: Context) {
        if (_uiState.value.updateDownloading) return
        val cfg = _uiState.value.config
        viewModelScope.launch(safeHandler) {
            _uiState.update { it.copy(updateDownloading = true, updateProgress = 0, updateError = "") }
            try {
                val file = ApkUpdater.downloadApk(
                    context = context,
                    client = gateway.httpClient,
                    config = cfg,
                    onProgress = { pct ->
                        _uiState.update { it.copy(updateProgress = pct) }
                    },
                )
                _uiState.update { it.copy(updateDownloading = false, updateProgress = 100) }
                val launched = ApkUpdater.launchInstall(context, file)
                if (!launched) {
                    showToast(strings.allowUnknownApps)
                }
            } catch (e: Exception) {
                val msg = friendlyError(e)
                _uiState.update { it.copy(updateDownloading = false, updateError = msg) }
                showToast(msg)
            }
        }
    }

    fun selectLanguage(lang: AppLanguage) {
        if (_uiState.value.language == lang) return
        prefs.saveLanguage(lang)
        _uiState.update { state ->
            val previous = resolveAppStrings(state.language)
            val next = resolveAppStrings(lang)
            val statusTranslations = mapOf(
                previous.invalidToken to next.invalidToken,
                previous.connectionTimeout to next.connectionTimeout,
                previous.gatewayNotRunning to next.gatewayNotRunning,
                previous.unreachableNetwork to next.unreachableNetwork,
                previous.gatewayUnavailable to next.gatewayUnavailable,
                previous.missingPairingDetails to next.missingPairingDetails,
                previous.disconnectedRetry to next.disconnectedRetry,
                previous.offlineRetry to next.offlineRetry,
                previous.sendDisconnectedRetry to next.sendDisconnectedRetry,
                previous.ackTimeoutRetry to next.ackTimeoutRetry,
            )
            state.copy(
                language = lang,
                toast = "",
                offlineReason = statusTranslations[state.offlineReason] ?: state.offlineReason,
                pairingError = statusTranslations[state.pairingError] ?: state.pairingError,
                updateError = statusTranslations[state.updateError] ?: state.updateError,
                messagesByChat = state.messagesByChat.mapValues { (_, messages) ->
                    messages.map { message ->
                        statusTranslations[message.failureReason]?.let { message.copy(failureReason = it) } ?: message
                    }
                },
            )
        }
    }

    fun cycleTheme() {
        val next = _theme.value.next()
        prefs.saveTheme(next)
        _theme.value = next
        _uiState.update { it.copy(theme = next) }
        showToast(strings.themeChanged.format(strings.themeName(next)))
    }

    fun selectTheme(theme: AppTheme) {
        prefs.saveTheme(theme)
        _theme.value = theme
        _uiState.update { it.copy(theme = theme) }
        showToast(strings.themeChanged.format(strings.themeName(theme)))
    }

    fun toggleSound() {
        val next = !_uiState.value.soundEnabled
        prefs.saveSoundEnabled(next)
        _uiState.update { it.copy(soundEnabled = next) }
        if (next) app.soundEffects.playSend()
        showToast(if (next) strings.soundEnabled else strings.soundDisabled)
    }

    fun toggleNotifications() {
        val next = !_uiState.value.notificationsEnabled
        prefs.saveNotificationsEnabled(next)
        _uiState.update { it.copy(notificationsEnabled = next) }
        app.syncKeepAliveService()
        showToast(if (next) strings.notificationsEnabled else strings.notificationsDisabled)
    }

    fun toggleSegmentedChat() {
        val next = !_uiState.value.segmentedChat
        prefs.saveSegmentedChat(next)
        _uiState.update { it.copy(segmentedChat = next) }
        showToast(if (next) strings.splittingEnabled else strings.splittingDisabled)
    }

    fun setReplyTo(message: ChatMessage?) {
        _uiState.update { it.copy(replyTo = message) }
    }

    fun clearPendingImage() {
        _uiState.update { it.copy(pendingImage = null) }
    }

    fun uploadSelectedImage(uri: Uri) = uploadSelectedAttachment(uri)

    fun uploadSelectedAttachment(uri: Uri) {
        val cfg = _uiState.value.config
        viewModelScope.launch(safeHandler) {
            _uiState.update { it.copy(uploadingImage = true) }
            try {
                val app = getApplication<Application>()
                val mime = app.contentResolver.getType(uri) ?: "application/octet-stream"
                val displayName = withContext(Dispatchers.IO) {
                    var found: String? = null
                    runCatching {
                        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                            ?.use { cursor ->
                                val col = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                if (col >= 0 && cursor.moveToFirst()) {
                                    found = cursor.getString(col)
                                }
                            }
                    }
                    found?.takeIf { it.isNotBlank() }
                        ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
                        ?: when {
                            mime.contains("gif", true) -> "animation.gif"
                            mime.contains("png", true) -> "image.png"
                            mime.contains("webp", true) -> "image.webp"
                            mime.startsWith("image/", true) -> "photo.jpg"
                            mime.contains("pdf", true) -> "document.pdf"
                            else -> "attachment.bin"
                        }
                }
                val bytes = withContext(Dispatchers.IO) {
                    app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException(strings.cannotReadFile)
                }
                if (bytes.isEmpty()) {
                    throw IllegalStateException(strings.emptySelectedFile)
                }
                if (bytes.size > 25 * 1024 * 1024) {
                    throw IllegalStateException(strings.fileSizeLimit)
                }
                val uploaded = gateway.uploadFileRaw(cfg, displayName, mime, bytes)
                _uiState.update {
                    it.copy(
                        uploadingImage = false,
                        pendingImage = PendingImage(
                            id = uploaded.id,
                            url = uploaded.url,
                            filename = uploaded.filename,
                            localUri = uri.toString(),
                            mimeType = uploaded.mimeType,
                            sizeBytes = if (uploaded.sizeBytes > 0L) uploaded.sizeBytes else bytes.size.toLong(),
                            isImage = uploaded.isImage,
                        ),
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(uploadingImage = false) }
                showToast(friendlyError(e))
            }
        }
    }

    fun sendMessage(
        rawText: String,
        usePendingImage: Boolean = true,
        explicitAttachment: PendingImage? = null,
        explicitReplyToId: String? = null,
    ) {
        val state = _uiState.value
        val text = rawText.trim()
        val img = explicitAttachment ?: if (usePendingImage) state.pendingImage else null
        val replyId = explicitReplyToId ?: state.replyTo?.id
        if (text.isEmpty() && img == null) return

        val chatId = state.activeChatId
        val clientMsgId = "local-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(6)}"

        if (!state.wsConnected) {
            val failedLocal = ChatMessage(
                id = clientMsgId,
                chatId = chatId,
                role = "user",
                text = text,
                imageUrl = img?.url,
                attachmentName = img?.filename,
                attachmentMime = img?.mimeType,
                attachmentSize = img?.sizeBytes,
                replyToId = replyId,
                createdAt = System.currentTimeMillis(),
                pending = false,
                failed = true,
                failureReason = strings.offlineRetry,
                retryImageId = img?.id,
            )
            _uiState.update { curr ->
                val list = curr.messagesByChat[chatId].orEmpty() + failedLocal
                curr.copy(
                    messagesByChat = curr.messagesByChat + (chatId to list),
                    animatedMessageIds = curr.animatedMessageIds + clientMsgId,
                    replyTo = null,
                    pendingImage = if (usePendingImage && explicitAttachment == null) null else curr.pendingImage,
                )
            }
            showToast(strings.offlineUndelivered)
            if (!hasBootstrapped) retryNow()
            return
        }

        val optimistic = ChatMessage(
            id = clientMsgId,
            chatId = chatId,
            role = "user",
            text = text,
            imageUrl = img?.url,
            attachmentName = img?.filename,
            attachmentMime = img?.mimeType,
            attachmentSize = img?.sizeBytes,
            replyToId = replyId,
            createdAt = System.currentTimeMillis(),
            pending = true,
            retryImageId = img?.id,
        )

        val sent = gateway.sendChat(
            chatId = chatId,
            text = text,
            clientMsgId = clientMsgId,
            imageId = img?.id,
            replyToId = replyId,
            segmented = state.segmentedChat,
        )
        if (!sent) {
            val failedLocal = optimistic.copy(
                pending = false,
                failed = true,
                failureReason = strings.sendDisconnectedRetry,
            )
            _uiState.update { curr ->
                val list = curr.messagesByChat[chatId].orEmpty() + failedLocal
                curr.copy(
                    messagesByChat = curr.messagesByChat + (chatId to list),
                    animatedMessageIds = curr.animatedMessageIds + clientMsgId,
                    replyTo = null,
                    pendingImage = if (usePendingImage && explicitAttachment == null) null else curr.pendingImage,
                )
            }
            showToast(strings.reconnectToRetry)
            return
        }
        if (state.soundEnabled) {
            app.soundEffects.playSend()
        }

        userCancelledChats.remove(chatId)
        _uiState.update { curr ->
            val list = curr.messagesByChat[chatId].orEmpty() + optimistic
            curr.copy(
                messagesByChat = curr.messagesByChat + (chatId to list),
                streamingByChat = curr.streamingByChat - chatId,
                animatedMessageIds = curr.animatedMessageIds + clientMsgId,
                chatStates = curr.chatStates + (chatId to ChatState.THINKING),
                replyTo = null,
                pendingImage = if (usePendingImage && explicitAttachment == null) null else curr.pendingImage,
            )
        }

        // Delivery receipt watchdog: if no server message_ack within 10s, surface failure + one-tap retry
        pendingAckJobs[clientMsgId]?.cancel()
        pendingAckJobs[clientMsgId] = viewModelScope.launch(safeHandler) {
            delay(10_000)
            pendingAckJobs.remove(clientMsgId)
            var markedFailed = false
            _uiState.update { curr ->
                val list = curr.messagesByChat[chatId].orEmpty()
                if (list.none { it.id == clientMsgId && it.pending }) return@update curr
                markedFailed = true
                val nextList = list.map { m ->
                    if (m.id == clientMsgId && m.pending) {
                        m.copy(
                            pending = false,
                            failed = true,
                            failureReason = strings.ackTimeoutRetry,
                        )
                    } else {
                        m
                    }
                }
                val stillBusy = curr.streamingByChat.containsKey(chatId)
                curr.copy(
                    messagesByChat = curr.messagesByChat + (chatId to nextList),
                    chatStates = if (stillBusy) curr.chatStates else curr.chatStates + (chatId to ChatState.IDLE),
                )
            }
            if (markedFailed) {
                showToast(strings.ackTimeout)
            }
        }
    }

    fun retryFailedMessage(failedMessage: ChatMessage) {
        val chatId = failedMessage.chatId
        _uiState.update { curr ->
            val filtered = curr.messagesByChat[chatId].orEmpty().filterNot { it.id == failedMessage.id }
            curr.copy(messagesByChat = curr.messagesByChat + (chatId to filtered))
        }
        val attachment = if (!failedMessage.retryImageId.isNullOrBlank() && !failedMessage.imageUrl.isNullOrBlank()) {
            PendingImage(
                id = failedMessage.retryImageId,
                url = failedMessage.imageUrl,
                filename = failedMessage.attachmentNameOrNull ?: strings.attachment,
                localUri = failedMessage.imageUrl,
                mimeType = failedMessage.attachmentMime ?: "application/octet-stream",
                sizeBytes = failedMessage.attachmentSize ?: 0L,
                isImage = failedMessage.isImageAttachment,
            )
        } else {
            null
        }
        sendMessage(
            rawText = failedMessage.text,
            usePendingImage = false,
            explicitAttachment = attachment,
            explicitReplyToId = failedMessage.replyToId,
        )
    }

    fun sendSticker(sticker: Sticker) {
        sendMessage("[表情: ${sticker.name}]", usePendingImage = false)
    }

    fun cancelActive() {
        val cid = _uiState.value.activeChatId
        userCancelledChats.add(cid)
        gateway.sendCancel(cid)
    }

    fun respondPermission(optionId: String) {
        val req = _uiState.value.permissionRequest ?: return
        gateway.sendPermissionResponse(req.requestId, optionId)
        _uiState.update { it.copy(permissionRequest = null) }
    }

    fun selectChat(chatId: String) {
        val cfg = _uiState.value.config
        _uiState.update { it.copy(activeChatId = chatId, replyTo = null) }
        if (!_uiState.value.messagesByChat.containsKey(chatId)) {
            viewModelScope.launch(safeHandler) {
                try {
                    val msgs = gateway.listMessages(cfg, chatId, 150)
                    _uiState.update { s -> s.copy(messagesByChat = s.messagesByChat + (chatId to msgs)) }
                } catch (e: Exception) {
                    showToast(friendlyError(e))
                }
            }
        }
    }

    fun createChat() {
        val cfg = _uiState.value.config
        val nextNum = _uiState.value.chats.size + 1
        viewModelScope.launch(safeHandler) {
            try {
                val created = gateway.createChat(cfg, strings.newChat.format(nextNum))
                _uiState.update { s ->
                    s.copy(
                        chats = listOf(created) + s.chats,
                        activeChatId = created.id,
                        messagesByChat = s.messagesByChat + (created.id to emptyList()),
                    )
                }
            } catch (e: Exception) {
                showToast(friendlyError(e))
            }
        }
    }

    fun deleteChat(chatId: String) {
        val cfg = _uiState.value.config
        viewModelScope.launch(safeHandler) {
            try {
                gateway.deleteChat(cfg, chatId)
                val chats = gateway.listChats(cfg)
                val nextActive = if (_uiState.value.activeChatId == chatId) {
                    chats.firstOrNull()?.id ?: "default"
                } else {
                    _uiState.value.activeChatId
                }
                _uiState.update { s ->
                    s.copy(
                        chats = chats,
                        activeChatId = nextActive,
                        messagesByChat = s.messagesByChat - chatId,
                    )
                }
                if (!_uiState.value.messagesByChat.containsKey(nextActive)) {
                    val msgs = gateway.listMessages(cfg, nextActive, 150)
                    _uiState.update { s -> s.copy(messagesByChat = s.messagesByChat + (nextActive to msgs)) }
                }
            } catch (e: Exception) {
                showToast(friendlyError(e))
            }
        }
    }

    fun resetChat(clearHistory: Boolean) {
        val cfg = _uiState.value.config
        val chatId = _uiState.value.activeChatId
        viewModelScope.launch(safeHandler) {
            try {
                gateway.resetChat(cfg, chatId, clearHistory)
                if (clearHistory) {
                    _uiState.update { s -> s.copy(messagesByChat = s.messagesByChat + (chatId to emptyList())) }
                }
                showToast(if (clearHistory) strings.chatCleared else strings.contextReset)
            } catch (e: Exception) {
                showToast(friendlyError(e))
            }
        }
    }

    fun renameChat(chatId: String, newTitle: String) {
        val title = newTitle.trim().take(MAX_CHAT_TITLE_LENGTH).trimEnd()
        if (title.isBlank()) return
        val config = _uiState.value.config
        viewModelScope.launch(safeHandler) {
            try {
                val updated = gateway.updateChat(config, chatId, title = title)
                _uiState.update { state ->
                    state.copy(chats = state.chats.map { if (it.id == chatId) it.copy(title = updated.title) else it })
                }
                showToast(strings.chatRenamed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showToast(friendlyError(e))
            }
        }
    }

    fun setChatMode(modeId: String?) {
        val state = _uiState.value
        val chatId = state.activeChat?.id ?: return
        viewModelScope.launch(safeHandler) {
            try {
                val updated = gateway.updateChat(state.config, chatId, mode = modeId, clearMode = modeId == null)
                _uiState.update { current ->
                    current.copy(chats = current.chats.map { if (it.id == chatId) it.copy(mode = updated.mode) else it })
                }
                val meta = _uiState.value.meta
                val effectiveId = updated.mode ?: meta?.defaultMode ?: "default"
                val name = meta?.modes?.firstOrNull { it.id == effectiveId }?.name
                showToast(strings.modeChanged.format(strings.modeLabel(effectiveId, name)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showToast(friendlyError(e))
            }
        }
    }

    fun setModel(modelId: String?) {
        val cfg = _uiState.value.config
        val chatId = _uiState.value.activeChatId
        viewModelScope.launch(safeHandler) {
            try {
                val updated = gateway.updateChat(cfg, chatId, model = modelId, updateModel = true)
                _uiState.update { state ->
                    state.copy(chats = state.chats.map { if (it.id == updated.id) it.copy(model = updated.model) else it })
                }
                val label = _uiState.value.meta?.models?.firstOrNull { it.id == modelId }?.name ?: strings.defaultModel
                showToast(strings.modelChanged.format(label))
            } catch (e: Exception) {
                showToast(friendlyError(e))
            }
        }
    }

    fun setThinkingLevel(level: String?) {
        val cfg = _uiState.value.config
        val chatId = _uiState.value.activeChatId
        viewModelScope.launch(safeHandler) {
            try {
                val updated = gateway.updateChat(cfg, chatId, thinkingLevel = level, updateThinking = true)
                _uiState.update { state ->
                    state.copy(chats = state.chats.map { if (it.id == updated.id) it.copy(thinkingLevel = updated.thinkingLevel) else it })
                }
                showToast(strings.thinkingLevelChanged.format(strings.thinkingLabel(level)))
            } catch (e: Exception) {
                showToast(friendlyError(e))
            }
        }
    }

    fun setChatSystemPrompt(prompt: String?) {
        val cfg = _uiState.value.config
        val chatId = _uiState.value.activeChatId
        val cleaned = prompt?.trim()?.ifBlank { null }
        viewModelScope.launch(safeHandler) {
            try {
                val updated = gateway.updateChat(
                    config = cfg,
                    chatId = chatId,
                    systemPrompt = cleaned,
                    updateSystemPrompt = true,
                )
                _uiState.update { state ->
                    state.copy(chats = state.chats.map { if (it.id == updated.id) it.copy(systemPrompt = updated.systemPrompt) else it })
                }
                showToast(if (cleaned != null) strings.systemPromptApplied else strings.systemPromptCleared)
            } catch (e: Exception) {
                showToast(friendlyError(e))
            }
        }
    }

    fun addSystemPreset(title: String, content: String) {
        val t = title.trim()
        val c = content.trim()
        if (t.isEmpty() || c.isEmpty()) {
            showToast(strings.missingPresetDetails)
            return
        }
        val next = _uiState.value.systemPresets + PromptPreset(
            id = "sys_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
            title = t.take(24),
            content = c.take(8000),
            builtIn = false,
        )
        prefs.saveSystemPresets(next)
        _uiState.update { it.copy(systemPresets = next) }
        showToast(strings.systemPresetSaved.format(t))
    }

    fun deleteSystemPreset(id: String) {
        if (id == "sys_default") return
        val next = _uiState.value.systemPresets.filterNot { it.id == id }
        prefs.saveSystemPresets(next)
        _uiState.update { it.copy(systemPresets = next) }
        showToast(strings.presetDeleted)
    }

    fun addQuickPrompt(title: String, content: String) {
        val t = title.trim()
        val c = content.trim()
        if (t.isEmpty() || c.isEmpty()) {
            showToast(strings.missingQuickPromptDetails)
            return
        }
        val next = _uiState.value.quickPrompts + PromptPreset(
            id = "qp_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
            title = t.take(24),
            content = c.take(2000),
            builtIn = false,
        )
        prefs.saveQuickPrompts(next)
        _uiState.update { it.copy(quickPrompts = next) }
        showToast(strings.quickPromptAdded.format(t))
    }

    fun deleteQuickPrompt(id: String) {
        val next = _uiState.value.quickPrompts.filterNot { it.id == id }
        prefs.saveQuickPrompts(next)
        _uiState.update { it.copy(quickPrompts = next) }
        showToast(strings.quickPromptDeleted)
    }

    fun resetQuickPrompts() {
        prefs.saveQuickPrompts(DEFAULT_QUICK_PROMPTS)
        _uiState.update { it.copy(quickPrompts = DEFAULT_QUICK_PROMPTS) }
        showToast(strings.quickPromptsReset)
    }

    suspend fun loadTextPreview(resolvedUrl: String): TextPreviewResult {
        val config = _uiState.value.config
        val url = gateway.resolveAssetUrl(config, resolvedUrl)
        return FileDownloader.fetchTextPreview(gateway.httpClient, url, strings, gateway.attachmentBearerToken(config, url))
    }

    fun downloadAttachment(
        context: Context,
        resolvedUrl: String,
        filename: String,
        mimeType: String?,
        saveToGallery: Boolean,
        openAfter: Boolean,
    ) {
        if (resolvedUrl.isBlank()) return
        val config = _uiState.value.config
        val url = gateway.resolveAssetUrl(config, resolvedUrl)
        viewModelScope.launch(safeHandler) {
            showToast(if (saveToGallery) strings.savingToGallery else strings.downloadingFile.format(filename))
            try {
                val saved = FileDownloader.downloadAndSave(
                    context = context,
                    client = gateway.httpClient,
                    url = url,
                    bearerToken = gateway.attachmentBearerToken(config, url),
                    filename = filename,
                    mimeType = mimeType,
                    saveToGallery = saveToGallery,
                    strings = strings,
                )
                val publicPath = saved.publicPath
                if (publicPath != null) {
                    showToast(strings.savedToLocation.format(publicPath))
                    if (openAfter) openAttachment(context, saved)
                } else {
                    val directory = if (saveToGallery) Environment.DIRECTORY_PICTURES else Environment.DIRECTORY_DOWNLOADS
                    _uiState.update {
                        it.copy(legacyAttachmentSaves = it.legacyAttachmentSaves + LegacyAttachmentSave(saved, directory, openAfter))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showToast(friendlyError(e))
            }
        }
    }

    fun finishLegacyAttachmentSave(context: Context, destination: Uri?) {
        val request = _uiState.value.legacyAttachmentSaves.firstOrNull() ?: return
        _uiState.update { it.copy(legacyAttachmentSaves = it.legacyAttachmentSaves.drop(1)) }
        viewModelScope.launch(safeHandler) {
            if (destination != null) {
                try {
                    withContext(Dispatchers.IO) {
                        val output = context.contentResolver.openOutputStream(destination)
                            ?: throw IOException(strings.saveFailed)
                        output.use { out -> request.attachment.cacheFile.inputStream().use { it.copyTo(out) } }
                    }
                    showToast(strings.fileSaved)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    showToast(strings.saveFailed)
                }
            }
            if (request.openAfter) openAttachment(context, request.attachment)
        }
    }

    private fun openAttachment(context: Context, attachment: DownloadedAttachment) {
        if (!FileDownloader.openFile(context, attachment.cacheFile, attachment.mimeType, strings.openFile)) {
            showToast(strings.openFileFailed)
        }
    }

    fun resolveAssetUrl(pathOrUrl: String, appendToken: Boolean = false): String =
        gateway.resolveAssetUrl(_uiState.value.config, pathOrUrl, appendToken)

    fun showToast(msg: String) {
        if (msg.isBlank()) return
        _uiState.update { it.copy(toast = msg) }
        viewModelScope.launch(safeHandler) {
            delay(2800)
            _uiState.update { if (it.toast == msg) it.copy(toast = "") else it }
        }
    }

    override fun onCleared() {
        desktopBannerJob?.cancel()
        workbenchRefreshJob?.cancel()
        bootstrapJob?.cancel()
        retryJob?.cancel()
        pendingAckJobs.values.forEach { it.cancel() }
        pendingAckJobs.clear()
        // Keep shared application-scoped gateway alive for background notifications
        super.onCleared()
    }
}
