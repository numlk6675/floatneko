package com.floatneko.mobile.data

import android.content.Context
import com.floatneko.mobile.ui.i18n.AppLanguage
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class PreferencesStore(context: Context) {
    private val prefs = context.getSharedPreferences("floatneko_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    companion object {
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_TAILSCALE_URL = "tailscale_url"
        private const val KEY_LAN_URL = "lan_url"
        private const val KEY_CONNECTION_MODE = "connection_mode"
        private const val KEY_TOKEN = "pair_token"
        private const val KEY_LANGUAGE = "app_language"
        private const val KEY_THEME = "app_theme"
        private const val KEY_SOUND_ENABLED = "sound_enabled"
        private const val KEY_NOTIF_ENABLED = "notifications_enabled"
        private const val KEY_SEGMENTED_CHAT = "segmented_chat"
        private const val KEY_SYSTEM_PRESETS = "system_prompt_presets_v1"
        private const val KEY_QUICK_PROMPTS = "quick_prompts_v1"

        // Blank by default for public/open-source builds: first launch opens QR pairing
        const val DEFAULT_SERVER_URL = ""
        const val DEFAULT_TOKEN = ""
    }

    fun loadConnection(): ConnectionConfig {
        val url = prefs.getString(KEY_SERVER_URL, DEFAULT_SERVER_URL)?.trim().orEmpty()
            .ifEmpty { DEFAULT_SERVER_URL }
        val token = prefs.getString(KEY_TOKEN, DEFAULT_TOKEN)?.trim().orEmpty()
            .ifEmpty { DEFAULT_TOKEN }
        return ConnectionConfig(normalizeBaseUrl(url), token)
    }

    fun saveConnection(config: ConnectionConfig, mode: ConnectionMode = detectConnectionModeFromUrl(config.serverUrl)) {
        val url = normalizeBaseUrl(config.serverUrl)
        val token = config.token.trim()
        val editor = prefs.edit()
        if (loadConnection().token != token) {
            editor.remove(KEY_TAILSCALE_URL).remove(KEY_LAN_URL)
        }
        editor.putString(KEY_SERVER_URL, url)
            .putString(KEY_TOKEN, token)
            .putString(KEY_CONNECTION_MODE, mode.name)
            .putString(if (mode == ConnectionMode.LAN) KEY_LAN_URL else KEY_TAILSCALE_URL, url)
            .apply()
    }

    fun loadTailscaleUrl(): String = prefs.getString(KEY_TAILSCALE_URL, "").orEmpty()

    fun saveTailscaleUrl(url: String) {
        prefs.edit().putString(KEY_TAILSCALE_URL, normalizeBaseUrl(url)).apply()
    }

    fun loadLanUrl(): String = prefs.getString(KEY_LAN_URL, "").orEmpty()

    fun saveLanUrl(url: String) {
        prefs.edit().putString(KEY_LAN_URL, normalizeBaseUrl(url)).apply()
    }

    fun loadConnectionMode(serverUrl: String): ConnectionMode {
        val saved = prefs.getString(KEY_CONNECTION_MODE, null)
        return ConnectionMode.entries.firstOrNull { it.name == saved } ?: detectConnectionModeFromUrl(serverUrl)
    }

    fun loadLanguage(): AppLanguage {
        val id = prefs.getString(KEY_LANGUAGE, null)
        return AppLanguage.entries.firstOrNull { it.id == id } ?: AppLanguage.SYSTEM
    }

    fun saveLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.id).apply()
    }

    fun loadTheme(): AppTheme = AppTheme.fromId(prefs.getString(KEY_THEME, AppTheme.DUSK.id))

    fun saveTheme(theme: AppTheme) {
        prefs.edit().putString(KEY_THEME, theme.id).apply()
    }

    fun loadSoundEnabled(): Boolean = prefs.getBoolean(KEY_SOUND_ENABLED, true)

    fun saveSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SOUND_ENABLED, enabled).apply()
    }

    fun loadNotificationsEnabled(): Boolean = prefs.getBoolean(KEY_NOTIF_ENABLED, true)

    fun saveNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIF_ENABLED, enabled).apply()
    }

    fun loadSegmentedChat(): Boolean = prefs.getBoolean(KEY_SEGMENTED_CHAT, true)

    fun saveSegmentedChat(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SEGMENTED_CHAT, enabled).apply()
    }

    fun loadSystemPresets(): List<PromptPreset> {
        val raw = prefs.getString(KEY_SYSTEM_PRESETS, null) ?: return DEFAULT_SYSTEM_PROMPT_PRESETS
        return runCatching {
            val decoded = json.decodeFromString<List<PromptPreset>>(raw)
            if (decoded.any { it.id == "sys_default" }) decoded else listOf(DEFAULT_SYSTEM_PROMPT_PRESETS.first()) + decoded
        }.getOrDefault(DEFAULT_SYSTEM_PROMPT_PRESETS)
    }

    fun saveSystemPresets(presets: List<PromptPreset>) {
        prefs.edit().putString(KEY_SYSTEM_PRESETS, json.encodeToString(presets)).apply()
    }

    fun loadQuickPrompts(): List<PromptPreset> {
        val raw = prefs.getString(KEY_QUICK_PROMPTS, null) ?: return DEFAULT_QUICK_PROMPTS
        return runCatching { json.decodeFromString<List<PromptPreset>>(raw) }.getOrDefault(DEFAULT_QUICK_PROMPTS)
    }

    fun saveQuickPrompts(presets: List<PromptPreset>) {
        prefs.edit().putString(KEY_QUICK_PROMPTS, json.encodeToString(presets)).apply()
    }
}

fun normalizeBaseUrl(raw: String): String {
    val trimmed = raw.trim().trimEnd('/')
    if (trimmed.isEmpty()) return ""
    return if (trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    ) {
        trimmed
    } else {
        "http://$trimmed"
    }
}
