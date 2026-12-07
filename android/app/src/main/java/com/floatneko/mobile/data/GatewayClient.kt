package com.floatneko.mobile.data

import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.min
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

sealed interface GatewayEvent {
    data class Connected(val connected: Boolean) : GatewayEvent
    data class Status(val chatId: String, val state: ChatState) : GatewayEvent
    data class MessageAck(val chatId: String, val clientMsgId: String?, val message: ChatMessage) : GatewayEvent
    data class AssistantStart(val chatId: String, val messageId: String) : GatewayEvent
    data class AssistantDelta(val chatId: String, val messageId: String, val delta: String) : GatewayEvent
    data class AssistantDone(val chatId: String, val message: ChatMessage) : GatewayEvent
    data class PersonaUpdated(val botName: String, val avatarVersion: String, val provider: String?) : GatewayEvent
    data class Permission(val request: PermissionRequest) : GatewayEvent
    data class PermissionResolved(val requestId: String, val chatId: String) : GatewayEvent
    data class DesktopEventReceived(val event: DesktopEvent) : GatewayEvent {
        // Both alert consumers use the foreground state captured before fan-out.
        internal var receivedInForeground: Boolean = false
    }
    data object DesktopEventsRead : GatewayEvent
    data class DesktopEventDeleted(val id: String) : GatewayEvent
    data object DesktopEventsCleared : GatewayEvent
    data class TodosUpdated(val todos: List<TodoNote>) : GatewayEvent
    data class Error(val chatId: String?, val message: String) : GatewayEvent
}

private const val TOKEN_ROTATED_CLOSE_CODE = 4001

class GatewayClient(
    private val scope: CoroutineScope,
    private val isAppForeground: () -> Boolean,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val safeHandler = CoroutineExceptionHandler { _, _ -> }

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()

    private val uploadClient: OkHttpClient = httpClient.newBuilder()
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(75, TimeUnit.SECONDS)
        .build()

    private val _events = MutableSharedFlow<GatewayEvent>(extraBufferCapacity = 256)
    val events: SharedFlow<GatewayEvent> = _events.asSharedFlow()

    @Volatile
    private var activeConfig: ConnectionConfig? = null

    @Volatile
    private var socket: WebSocket? = null

    private var reconnectJob: Job? = null
    private var heartbeatJob: Job? = null
    private var attempt = 0

    @Volatile
    private var disposed = false

    fun resolveAssetUrl(config: ConnectionConfig, pathOrUrl: String, appendToken: Boolean = false): String {
        if (pathOrUrl.isBlank()) return ""
        val base = normalizeBaseUrl(config.serverUrl)
        val full = if (pathOrUrl.startsWith("http://", true) || pathOrUrl.startsWith("https://", true)) {
            pathOrUrl
        } else {
            val slash = if (pathOrUrl.startsWith("/")) "" else "/"
            "$base$slash$pathOrUrl"
        }
        if (!appendToken || config.token.isBlank()) return full
        val url = full.toHttpUrlOrNull() ?: return full
        val gateway = normalizeBaseUrl(config.serverUrl).toHttpUrlOrNull() ?: return full
        if (!url.sharesOriginWith(gateway) || !url.queryParameter("token").isNullOrBlank()) return full
        return url.newBuilder().setQueryParameter("token", config.token).build().toString()
    }

    private fun HttpUrl.sharesOriginWith(other: HttpUrl): Boolean =
        scheme == other.scheme && host == other.host && port == other.port

    fun attachmentBearerToken(config: ConnectionConfig, resolvedUrl: String): String? {
        val url = resolvedUrl.toHttpUrlOrNull() ?: return null
        val gateway = normalizeBaseUrl(config.serverUrl).toHttpUrlOrNull() ?: return null
        val gatewayUploads = gateway.encodedPath.trimEnd('/') + "/api/uploads/"
        return config.token.takeIf {
            it.isNotBlank() && url.sharesOriginWith(gateway) &&
                (url.encodedPath.startsWith(gatewayUploads) || url.encodedPath.startsWith("/api/uploads/")) &&
                url.queryParameter("token").isNullOrBlank()
        }
    }

    private fun buildWsUrl(config: ConnectionConfig): String {
        val base = normalizeBaseUrl(config.serverUrl)
        val wsBase = when {
            base.startsWith("https://", true) -> "wss://" + base.substring(8)
            base.startsWith("http://", true) -> "ws://" + base.substring(7)
            else -> "ws://$base"
        }
        val encoded = URLEncoder.encode(config.token, "UTF-8")
        return "$wsBase/ws?token=$encoded"
    }

    fun connectWebSocket(config: ConnectionConfig) {
        disposed = false
        activeConfig = config
        attempt = 0
        reconnectJob?.cancel()
        closeCurrentSocket()
        openSocket(config)
    }

    private fun closeCurrentSocket() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        val old = socket
        socket = null
        runCatching { old?.close(1000, "reconnect") }
    }

    private fun openSocket(config: ConnectionConfig) {
        if (disposed || config.serverUrl.isBlank() || config.token.isBlank()) return
        val request = runCatching {
            Request.Builder()
                .url(buildWsUrl(config))
                .build()
        }.getOrElse {
            scheduleReconnect(config)
            return
        }

        socket = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                attempt = 0
                _events.tryEmit(GatewayEvent.Connected(true))
                heartbeatJob?.cancel()
                heartbeatJob = scope.launch(Dispatchers.IO + safeHandler) {
                    while (isActive) {
                        delay(25_000)
                        runCatching { webSocket.send("""{"type":"ping"}""") }
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                parseWsEvent(text)?.let { _events.tryEmit(it) }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                if (code == TOKEN_ROTATED_CLOSE_CODE) handleDisconnect(webSocket, code)
                runCatching { webSocket.close(1000, null) }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                handleDisconnect(webSocket, code)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                handleDisconnect(webSocket)
            }
        })
    }

    private fun handleDisconnect(failedSocket: WebSocket, closeCode: Int? = null) {
        if (socket !== failedSocket) return
        socket = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        _events.tryEmit(GatewayEvent.Connected(false))
        if (closeCode == TOKEN_ROTATED_CLOSE_CODE) {
            _events.tryEmit(GatewayEvent.Error(null, "电脑端配对令牌已重置，请重新扫码配对"))
            return
        }
        if (disposed) return
        val cfg = activeConfig ?: return
        scheduleReconnect(cfg)
    }

    private fun scheduleReconnect(cfg: ConnectionConfig) {
        if (disposed) return
        reconnectJob?.cancel()
        reconnectJob = scope.launch(Dispatchers.IO + safeHandler) {
            val backoff = min(1500L * (1L shl min(attempt, 3)), 8000L)
            attempt++
            delay(backoff)
            if (!disposed && activeConfig == cfg) {
                openSocket(cfg)
            }
        }
    }

    private fun parseWsEvent(raw: String): GatewayEvent? {
        return try {
            val obj = json.parseToJsonElement(raw).jsonObject
            when (obj["type"]?.jsonPrimitive?.contentOrNull) {
                "pong" -> null
                "status" -> {
                    val chatId = obj["chatId"]?.jsonPrimitive?.contentOrNull ?: return null
                    val state = when (obj["state"]?.jsonPrimitive?.contentOrNull) {
                        "thinking" -> ChatState.THINKING
                        "streaming" -> ChatState.STREAMING
                        else -> ChatState.IDLE
                    }
                    GatewayEvent.Status(chatId, state)
                }
                "message_ack" -> {
                    val chatId = obj["chatId"]?.jsonPrimitive?.contentOrNull ?: return null
                    val clientMsgId = obj["clientMsgId"]?.jsonPrimitive?.contentOrNull
                    val msgEl = obj["message"] ?: return null
                    GatewayEvent.MessageAck(chatId, clientMsgId, json.decodeFromJsonElement(msgEl))
                }
                "assistant_start" -> {
                    val chatId = obj["chatId"]?.jsonPrimitive?.contentOrNull ?: return null
                    val messageId = obj["messageId"]?.jsonPrimitive?.contentOrNull ?: return null
                    GatewayEvent.AssistantStart(chatId, messageId)
                }
                "assistant_delta" -> {
                    val chatId = obj["chatId"]?.jsonPrimitive?.contentOrNull ?: return null
                    val messageId = obj["messageId"]?.jsonPrimitive?.contentOrNull ?: return null
                    val delta = obj["delta"]?.jsonPrimitive?.contentOrNull ?: ""
                    GatewayEvent.AssistantDelta(chatId, messageId, delta)
                }
                "assistant_done" -> {
                    val chatId = obj["chatId"]?.jsonPrimitive?.contentOrNull ?: return null
                    val msgEl = obj["message"] ?: return null
                    GatewayEvent.AssistantDone(chatId, json.decodeFromJsonElement(msgEl))
                }
                "persona_updated" -> {
                    val botName = obj["botName"]?.jsonPrimitive?.contentOrNull ?: "FloatNeko"
                    val avatarVersion = obj["avatarVersion"]?.jsonPrimitive?.contentOrNull ?: ""
                    val provider = obj["provider"]?.jsonPrimitive?.contentOrNull
                    GatewayEvent.PersonaUpdated(botName, avatarVersion, provider)
                }
                "permission_request" -> {
                    GatewayEvent.Permission(json.decodeFromJsonElement(obj))
                }
                "permission_resolved" -> {
                    val requestId = obj["requestId"]?.jsonPrimitive?.contentOrNull ?: return null
                    val chatId = obj["chatId"]?.jsonPrimitive?.contentOrNull ?: return null
                    GatewayEvent.PermissionResolved(requestId, chatId)
                }
                "desktop_event" -> {
                    val event = obj["event"] ?: return null
                    GatewayEvent.DesktopEventReceived(json.decodeFromJsonElement(event)).apply {
                        receivedInForeground = isAppForeground()
                    }
                }
                "desktop_events_read" -> GatewayEvent.DesktopEventsRead
                "desktop_events_deleted" -> {
                    val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return null
                    GatewayEvent.DesktopEventDeleted(id)
                }
                "desktop_events_cleared" -> GatewayEvent.DesktopEventsCleared
                "todos_updated" -> {
                    val todos = obj["todos"] ?: return null
                    GatewayEvent.TodosUpdated(json.decodeFromJsonElement(todos))
                }
                "error" -> {
                    val chatId = obj["chatId"]?.jsonPrimitive?.contentOrNull
                    val message = obj["message"]?.jsonPrimitive?.contentOrNull ?: "发生未知错误"
                    GatewayEvent.Error(chatId, message)
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun sendChat(
        chatId: String,
        text: String,
        clientMsgId: String,
        imageId: String? = null,
        replyToId: String? = null,
        segmented: Boolean = true,
    ): Boolean {
        val ws = socket ?: return false
        val payload = buildJsonObject {
            put("type", JsonPrimitive("send"))
            put("chatId", JsonPrimitive(chatId))
            put("text", JsonPrimitive(text))
            put("clientMsgId", JsonPrimitive(clientMsgId))
            put("segmented", JsonPrimitive(segmented))
            if (!imageId.isNullOrBlank()) {
                put("imageId", JsonPrimitive(imageId))
                put("fileId", JsonPrimitive(imageId))
            }
            if (!replyToId.isNullOrBlank()) put("replyToId", JsonPrimitive(replyToId))
        }
        return runCatching { ws.send(payload.toString()) }.getOrDefault(false)
    }

    fun sendCancel(chatId: String): Boolean {
        val ws = socket ?: return false
        val payload = buildJsonObject {
            put("type", JsonPrimitive("cancel"))
            put("chatId", JsonPrimitive(chatId))
        }
        return runCatching { ws.send(payload.toString()) }.getOrDefault(false)
    }

    fun sendPermissionResponse(requestId: String, optionId: String): Boolean {
        val ws = socket ?: return false
        val payload = buildJsonObject {
            put("type", JsonPrimitive("permission_response"))
            put("requestId", JsonPrimitive(requestId))
            put("optionId", JsonPrimitive(optionId))
        }
        return runCatching { ws.send(payload.toString()) }.getOrDefault(false)
    }

    fun dispose() {
        disposed = true
        reconnectJob?.cancel()
        closeCurrentSocket()
    }

    private suspend fun executeJson(
        config: ConnectionConfig,
        method: String,
        path: String,
        body: JsonObject? = null,
    ): String = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(config.serverUrl)
        if (base.isBlank()) throw IOException("未配置电脑网关地址")
        val url = "$base$path"
        val builder = try {
            Request.Builder()
                .url(url)
                .header("Authorization", "Bearer ${config.token}")
        } catch (e: IllegalArgumentException) {
            throw IOException("网关地址格式无效：$url", e)
        }

        val jsonMedia = "application/json; charset=utf-8".toMediaType()
        when (method) {
            "GET" -> builder.get()
            "DELETE" -> builder.delete()
            "POST" -> builder.post((body?.toString() ?: "{}").toRequestBody(jsonMedia))
            "PATCH" -> builder.patch((body?.toString() ?: "{}").toRequestBody(jsonMedia))
            else -> error("Unsupported method $method")
        }

        httpClient.newCall(builder.build()).execute().use { response ->
            val responseText = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val errMsg = try {
                    val obj = json.parseToJsonElement(responseText).jsonObject
                    obj["error"]?.jsonPrimitive?.contentOrNull
                        ?: obj["message"]?.jsonPrimitive?.contentOrNull
                        ?: "HTTP ${response.code}"
                } catch (_: Exception) {
                    if (responseText.isNotBlank()) responseText.take(120) else "HTTP ${response.code}"
                }
                throw IOException(errMsg)
            }
            responseText
        }
    }

    suspend fun getMeta(config: ConnectionConfig): ServerMeta =
        json.decodeFromString(executeJson(config, "GET", "/api/meta"))

    suspend fun getStickers(config: ConnectionConfig): List<Sticker> =
        json.decodeFromString<StickersResponse>(executeJson(config, "GET", "/api/stickers")).stickers

    suspend fun listChats(config: ConnectionConfig): List<ChatThread> =
        json.decodeFromString<ChatsResponse>(executeJson(config, "GET", "/api/chats")).chats

    suspend fun listDesktopEvents(config: ConnectionConfig): DesktopEventsResponse =
        json.decodeFromString(executeJson(config, "GET", "/api/desktop-events"))

    suspend fun markAllDesktopEventsRead(config: ConnectionConfig) {
        executeJson(config, "POST", "/api/desktop-events/read-all")
    }

    suspend fun deleteDesktopEvent(config: ConnectionConfig, id: String) {
        val encoded = URLEncoder.encode(id, "UTF-8").replace("+", "%20")
        executeJson(config, "DELETE", "/api/desktop-events/$encoded")
    }

    suspend fun clearDesktopEvents(config: ConnectionConfig) {
        executeJson(config, "DELETE", "/api/desktop-events")
    }

    suspend fun listTodos(config: ConnectionConfig): List<TodoNote> =
        json.decodeFromString<TodosResponse>(executeJson(config, "GET", "/api/todos")).todos

    suspend fun addTodo(
        config: ConnectionConfig,
        text: String,
        sourceEventId: String? = null,
    ): List<TodoNote> {
        val body = buildJsonObject {
            put("text", JsonPrimitive(text))
            if (sourceEventId != null) put("sourceEventId", JsonPrimitive(sourceEventId))
        }
        return json.decodeFromString<TodoMutationResponse>(
            executeJson(config, "POST", "/api/todos", body),
        ).todos
    }

    suspend fun updateTodo(
        config: ConnectionConfig,
        id: String,
        text: String? = null,
        done: Boolean? = null,
    ): List<TodoNote> {
        val encoded = URLEncoder.encode(id, "UTF-8").replace("+", "%20")
        val body = buildJsonObject {
            if (text != null) put("text", JsonPrimitive(text))
            if (done != null) put("done", JsonPrimitive(done))
        }
        return json.decodeFromString<TodoMutationResponse>(
            executeJson(config, "PATCH", "/api/todos/$encoded", body),
        ).todos
    }

    suspend fun deleteTodo(config: ConnectionConfig, id: String): List<TodoNote> {
        val encoded = URLEncoder.encode(id, "UTF-8").replace("+", "%20")
        return json.decodeFromString<TodoMutationResponse>(
            executeJson(config, "DELETE", "/api/todos/$encoded"),
        ).todos
    }

    suspend fun createChat(config: ConnectionConfig, title: String): ChatThread {
        val body = buildJsonObject { put("title", JsonPrimitive(title)) }
        return json.decodeFromString<ChatSingleResponse>(
            executeJson(config, "POST", "/api/chats", body),
        ).chat
    }

    suspend fun updateChat(
        config: ConnectionConfig,
        chatId: String,
        model: String? = null,
        updateModel: Boolean = false,
        thinkingLevel: String? = null,
        updateThinking: Boolean = false,
        systemPrompt: String? = null,
        updateSystemPrompt: Boolean = false,
        mode: String? = null,
        clearMode: Boolean = false,
        title: String? = null,
    ): ChatThread {
        val body = buildJsonObject {
            if (title != null) put("title", JsonPrimitive(title))
            if (clearMode) put("mode", JsonNull) else if (mode != null) put("mode", JsonPrimitive(mode))
            if (updateModel) put("model", if (model.isNullOrBlank()) JsonNull else JsonPrimitive(model))
            if (updateThinking) put("thinkingLevel", if (thinkingLevel.isNullOrBlank()) JsonNull else JsonPrimitive(thinkingLevel))
            if (updateSystemPrompt) {
                put("systemPrompt", if (systemPrompt.isNullOrBlank()) JsonNull else JsonPrimitive(systemPrompt))
            }
        }
        val encoded = URLEncoder.encode(chatId, "UTF-8")
        return json.decodeFromString<ChatSingleResponse>(
            executeJson(config, "PATCH", "/api/chats/$encoded", body),
        ).chat
    }

    suspend fun deleteChat(config: ConnectionConfig, chatId: String) {
        val encoded = URLEncoder.encode(chatId, "UTF-8")
        executeJson(config, "DELETE", "/api/chats/$encoded")
    }

    suspend fun listMessages(config: ConnectionConfig, chatId: String, limit: Int = 150): List<ChatMessage> {
        val encoded = URLEncoder.encode(chatId, "UTF-8")
        return json.decodeFromString<MessagesResponse>(
            executeJson(config, "GET", "/api/chats/$encoded/messages?limit=$limit"),
        ).messages
    }

    suspend fun resetChat(config: ConnectionConfig, chatId: String, clearHistory: Boolean) {
        val encoded = URLEncoder.encode(chatId, "UTF-8")
        val body = buildJsonObject { put("clearHistory", JsonPrimitive(clearHistory)) }
        executeJson(config, "POST", "/api/chats/$encoded/reset", body)
    }

    suspend fun uploadFileRaw(
        config: ConnectionConfig,
        filename: String,
        mimeType: String,
        bytes: ByteArray,
    ): UploadResponse = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(config.serverUrl)
        if (base.isBlank()) throw IOException("未配置电脑网关地址")
        val safeMime = mimeType.ifBlank { "application/octet-stream" }
        val mediaType = runCatching { safeMime.toMediaType() }.getOrElse { "application/octet-stream".toMediaType() }
        val encodedName = URLEncoder.encode(filename.ifBlank { "file.bin" }, "UTF-8").replace("+", "%20")
        val request = Request.Builder()
            .url("$base/api/upload-raw")
            .header("Authorization", "Bearer ${config.token}")
            .header("X-File-Name", encodedName)
            .post(bytes.toRequestBody(mediaType))
            .build()

        uploadClient.newCall(request).execute().use { response ->
            val responseText = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val errMsg = try {
                    val obj = json.parseToJsonElement(responseText).jsonObject
                    obj["error"]?.jsonPrimitive?.contentOrNull
                        ?: obj["message"]?.jsonPrimitive?.contentOrNull
                        ?: "HTTP ${response.code}"
                } catch (_: Exception) {
                    if (responseText.isNotBlank()) responseText.take(120) else "HTTP ${response.code}"
                }
                throw IOException(errMsg)
            }
            json.decodeFromString(responseText)
        }
    }
}
