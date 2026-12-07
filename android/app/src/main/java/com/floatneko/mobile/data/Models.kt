package com.floatneko.mobile.data

import kotlinx.serialization.Serializable
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

enum class AppTheme(val id: String, val label: String, val isLight: Boolean) {
    DUSK("dusk", "暮紫夜空", false),
    TELEGRAM("telegram", "深海蓝夜", false),
    DAY("day", "清透白昼", true);

    fun next(): AppTheme = when (this) {
        DUSK -> TELEGRAM
        TELEGRAM -> DAY
        DAY -> DUSK
    }

    companion object {
        fun fromId(id: String?): AppTheme = entries.firstOrNull { it.id == id } ?: DUSK
    }
}

const val MAX_CHAT_TITLE_LENGTH = 80

enum class ChatState { IDLE, THINKING, STREAMING }

enum class ConnectionMode { TAILSCALE, LAN }

fun detectConnectionModeFromUrl(url: String, defaultMode: ConnectionMode = ConnectionMode.TAILSCALE): ConnectionMode {
    val host = normalizeBaseUrl(url).toHttpUrlOrNull()?.host.orEmpty()
    if (host.startsWith("fd7a:115c:a1e0:") || host.contains(".ts.net")) {
        return ConnectionMode.TAILSCALE
    }
    if (host == "localhost" || host == "127.0.0.1") return ConnectionMode.LAN

    val octets = host.split('.').mapNotNull { it.toIntOrNull()?.takeIf { octet -> octet in 0..255 } }
    if (octets.size != 4 || host.count { it == '.' } != 3) return defaultMode
    val (first, second) = octets
    return when {
        first == 100 && second in 64..127 -> ConnectionMode.TAILSCALE
        first == 10 || (first == 192 && second == 168) || (first == 172 && second in 16..31) ->
            ConnectionMode.LAN
        else -> defaultMode
    }
}

fun parsePairingLink(raw: String): ConnectionConfig? {
    val url = normalizeBaseUrl(raw).toHttpUrlOrNull() ?: return null
    val baseUrl = HttpUrl.Builder().scheme(url.scheme).host(url.host).port(url.port).build()
    return ConnectionConfig(baseUrl.toString().trimEnd('/'), url.queryParameter("token")?.trim().orEmpty())
}

@Serializable
data class Sticker(
    val id: String,
    val index: Int,
    val name: String,
    val group: String,
    val filename: String,
    val url: String,
)

@Serializable
data class StickersResponse(val stickers: List<Sticker> = emptyList())

@Serializable
data class DiscoveredModel(val id: String, val name: String)

@Serializable
data class DiscoveredMode(val id: String, val name: String, val description: String? = null)

@Serializable
data class LatestApkInfo(
    val versionCode: Int? = null,
    val versionName: String? = null,
    val sizeBytes: Long = 0L,
    val updatedAt: String? = null,
    val variant: String? = null,
)

@Serializable
data class ServerMeta(
    val botName: String = "FloatNeko",
    val avatarVersion: String? = null,
    val personaProvider: String? = null,
    val tailscaleIp: String? = null,
    val lanIp: String? = null,
    val allowLanAccess: Boolean = false,
    val port: Int = 8787,
    val agyInstalled: Boolean = false,
    val agyReady: Boolean = false,
    val defaultCwd: String = "",
    val defaultModel: String? = null,
    val defaultThinkingLevel: String? = null,
    val models: List<DiscoveredModel> = emptyList(),
    val thinkingLevels: List<String> = emptyList(),
    val latestApk: LatestApkInfo? = null,
    val defaultMode: String? = null,
    val modes: List<DiscoveredMode> = emptyList(),
)

@Serializable
data class ChatThread(
    val id: String,
    val title: String,
    val acpSessionId: String? = null,
    val cwd: String = "",
    val model: String? = null,
    val thinkingLevel: String? = null,
    val systemPrompt: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val lastMessagePreview: String = "",
    val mode: String? = null,
)

@Serializable
data class PromptPreset(
    val id: String,
    val title: String,
    val content: String,
    val builtIn: Boolean = false,
)

val DEFAULT_SYSTEM_PROMPT_PRESETS: List<PromptPreset> = listOf(
    PromptPreset(
        id = "sys_default",
        title = "默认",
        content = "",
        builtIn = true,
    ),
    PromptPreset(
        id = "sys_concise",
        title = "精简高效",
        content = "回答请直接给出结论与可执行步骤，减少客套铺垫，重点用简短要点呈现。",
        builtIn = true,
    ),
    PromptPreset(
        id = "sys_coder",
        title = "代码架构与排障",
        content = "先定位根因再给出最小精确改动方案，明确指出边界风险与验证方式，不虚构未验证的代码或结果。",
        builtIn = true,
    ),
    PromptPreset(
        id = "sys_translate",
        title = "中英自然互译",
        content = "将输入内容翻译为地道流畅、无翻译腔的目标语言，保留原意与技术术语准确性；除非被追问，否则只输出译文。",
        builtIn = true,
    ),
    PromptPreset(
        id = "sys_english",
        title = "英语口语陪练",
        content = "用自然日常英语与我对话；每次回复末尾附 1–2 条简短中文建议，指出我表达中可以更地道的地方。",
        builtIn = true,
    ),
    PromptPreset(
        id = "sys_review",
        title = "论文与文档审校",
        content = "从逻辑严谨性、结构清晰度与措辞专业度审阅内容，直接指出问题并给出改写示例。",
        builtIn = true,
    ),
)

val DEFAULT_QUICK_PROMPTS: List<PromptPreset> = listOf(
    PromptPreset(
        id = "qp_summary",
        title = "总结要点",
        content = "请用 3–5 条简洁要点总结上面的内容：",
        builtIn = true,
    ),
    PromptPreset(
        id = "qp_translate",
        title = "翻译中文",
        content = "请把下面内容翻译成自然流畅的中文：\n",
        builtIn = true,
    ),
    PromptPreset(
        id = "qp_polish",
        title = "润色表达",
        content = "请帮我把这段话润色得更清晰得体：\n",
        builtIn = true,
    ),
    PromptPreset(
        id = "qp_debug",
        title = "排查 Bug",
        content = "帮我排查这个问题的根因并给出最小修复方案：\n",
        builtIn = true,
    ),
    PromptPreset(
        id = "qp_explain",
        title = "解释代码",
        content = "请通俗解释下面代码的核心逻辑与潜在风险：\n",
        builtIn = true,
    ),
    PromptPreset(
        id = "qp_continue",
        title = "继续展开",
        content = "请基于上面的结论继续展开细节",
        builtIn = true,
    ),
)

@Serializable
data class ChatsResponse(val chats: List<ChatThread> = emptyList())

@Serializable
data class ChatSingleResponse(val chat: ChatThread)

@Serializable
data class ChatMessage(
    val id: String,
    val chatId: String,
    val role: String,
    val text: String,
    val imageUrl: String? = null,
    val attachmentName: String? = null,
    val attachmentMime: String? = null,
    val attachmentSize: Long? = null,
    val replyToId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val pending: Boolean = false,
    val failed: Boolean = false,
    val failureReason: String? = null,
    val retryImageId: String? = null,
    val isSystemNotice: Boolean = false,
) {
    val hasAttachment: Boolean
        get() = !imageUrl.isNullOrBlank()

    val isImageAttachment: Boolean
        get() {
            if (imageUrl.isNullOrBlank()) return false
            val mime = attachmentMime?.lowercase().orEmpty()
            if (mime.isNotEmpty() && mime != "application/octet-stream") return mime.startsWith("image/")
            val path = imageUrl.substringBefore('?').lowercase()
            return path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".jpeg") ||
                path.endsWith(".gif") || path.endsWith(".webp") || path.endsWith(".bmp") ||
                path.endsWith(".avif")
        }

    val isGifAttachment: Boolean
        get() {
            if (imageUrl.isNullOrBlank()) return false
            if (attachmentMime.equals("image/gif", ignoreCase = true)) return true
            return imageUrl.substringBefore('?').lowercase().endsWith(".gif")
        }

    val attachmentNameOrNull: String?
        get() = attachmentName?.takeIf { it.isNotBlank() }
            ?: imageUrl?.substringBefore('?')?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
}

fun formatFileSize(bytes: Long?): String {
    if (bytes == null || bytes <= 0L) return ""
    return when {
        bytes < 1024L -> "${bytes} B"
        bytes < 1024L * 1024L -> String.format("%.1f KB", bytes / 1024.0)
        else -> String.format("%.2f MB", bytes / (1024.0 * 1024.0))
    }
}

@Serializable
data class MessagesResponse(val messages: List<ChatMessage> = emptyList())

@Serializable
data class PermissionOption(
    val optionId: String,
    val name: String,
    val kind: String? = null,
)

@Serializable
data class PermissionRequest(
    val requestId: String,
    val chatId: String,
    val title: String,
    val kind: String? = null,
    val detail: String? = null,
    val locations: List<String> = emptyList(),
    val timeoutMs: Long? = null,
    val options: List<PermissionOption> = emptyList(),
    val toolName: String? = null,
)

@Serializable
data class UploadResponse(
    val id: String,
    val filename: String,
    val mimeType: String,
    val sizeBytes: Long = 0L,
    val isImage: Boolean = true,
    val url: String,
)

@Serializable
data class ConnectionConfig(
    val serverUrl: String,
    val token: String,
)

data class PendingImage(
    val id: String,
    val url: String,
    val filename: String,
    val localUri: String,
    val mimeType: String = "image/jpeg",
    val sizeBytes: Long = 0L,
    val isImage: Boolean = true,
)

data class ParsedStickerText(
    val cleanText: String,
    val trailingSticker: Sticker?,
    val isPureSticker: Boolean,
)

private val pureStickerRegex = Regex("""^\[表情[:：]\s*([^\]\r\n]+?)\s*\]$""")
private val trailingStickerRegex = Regex("""\n*\[表情[:：]\s*([^\]\r\n]+?)\s*\]\s*$""")

fun parseStickerText(rawText: String, stickerByName: Map<String, Sticker>): ParsedStickerText {
    val trimmed = rawText.trim()
    if (trimmed.isEmpty()) return ParsedStickerText("", null, false)

    pureStickerRegex.matchEntire(trimmed)?.let { m ->
        val found = stickerByName[m.groupValues[1].trim()]
        if (found != null) return ParsedStickerText("", found, true)
    }

    trailingStickerRegex.find(trimmed)?.let { m ->
        val found = stickerByName[m.groupValues[1].trim()]
        if (found != null) {
            val rest = trimmed.substring(0, m.range.first).trim()
            return ParsedStickerText(rest, found, rest.isEmpty())
        }
    }

    return ParsedStickerText(trimmed, null, false)
}

enum class WorkbenchTab { NOTICES, TODOS }

@Serializable
data class DesktopEvent(
    val id: String,
    val conversationId: String? = null,
    val projectName: String = "Antigravity",
    val title: String = "",
    val summary: String = "",
    val status: String = "done",
    val read: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val isError: Boolean get() = status.equals("error", ignoreCase = true)
}

@Serializable
data class DesktopEventsResponse(
    val events: List<DesktopEvent> = emptyList(),
    val unreadCount: Int = 0,
)

@Serializable
data class TodoNote(
    val id: String,
    val text: String,
    val done: Boolean = false,
    val sourceEventId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Serializable
data class TodosResponse(
    val todos: List<TodoNote> = emptyList(),
)

@Serializable
data class TodoMutationResponse(
    val todo: TodoNote? = null,
    val todos: List<TodoNote> = emptyList(),
)
