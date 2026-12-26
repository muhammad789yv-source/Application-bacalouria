package com.example.utils

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeModePreference(val key: String, val labelAr: String) {
    SYSTEM("system", "تلقائي"),
    LIGHT("light", "فاتح"),
    DARK("dark", "داكن");

    companion object {
        fun fromKey(raw: String?): ThemeModePreference =
            entries.firstOrNull { it.key == raw } ?: SYSTEM
    }
}

enum class VoiceQualityPreference(
    val key: String,
    val labelAr: String,
    val bitRate: Int,
    val sampleRate: Int,
) {
    STANDARD("standard", "قياسية (توفير البيانات)", 32_000, 22_050),
    HIGH("high", "عالية الوضوح (48 kbps)", 48_000, 32_000);

    companion object {
        fun fromKey(raw: String?): VoiceQualityPreference =
            entries.firstOrNull { it.key == raw } ?: HIGH
    }
}

data class AppSettingsState(
    val themeMode: ThemeModePreference = ThemeModePreference.SYSTEM,
    val largeTextComfort: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val voiceQuality: VoiceQualityPreference = VoiceQualityPreference.HIGH,
    val autoDownloadForumMedia: Boolean = true,
    val keepScreenOnWhileReading: Boolean = true,
    val screenPrivacyEnabled: Boolean = false,
)

class AppPreferences private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(readState())
    val state: StateFlow<AppSettingsState> = _state.asStateFlow()

    private fun readState(): AppSettingsState = AppSettingsState(
        themeMode = ThemeModePreference.fromKey(prefs.getString(KEY_THEME_MODE, ThemeModePreference.SYSTEM.key)),
        largeTextComfort = prefs.getBoolean(KEY_LARGE_TEXT, false),
        hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, true),
        voiceQuality = VoiceQualityPreference.fromKey(prefs.getString(KEY_VOICE_QUALITY, VoiceQualityPreference.HIGH.key)),
        autoDownloadForumMedia = prefs.getBoolean(KEY_AUTO_DOWNLOAD_MEDIA, true),
        keepScreenOnWhileReading = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true),
        screenPrivacyEnabled = prefs.getBoolean(KEY_SCREEN_PRIVACY, false),
    )

    fun setThemeMode(mode: ThemeModePreference) {
        prefs.edit().putString(KEY_THEME_MODE, mode.key).apply()
        _state.value = _state.value.copy(themeMode = mode)
    }

    fun setLargeTextComfort(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LARGE_TEXT, enabled).apply()
        _state.value = _state.value.copy(largeTextComfort = enabled)
    }

    fun setHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTICS, enabled).apply()
        _state.value = _state.value.copy(hapticsEnabled = enabled)
    }

    fun setVoiceQuality(quality: VoiceQualityPreference) {
        prefs.edit().putString(KEY_VOICE_QUALITY, quality.key).apply()
        _state.value = _state.value.copy(voiceQuality = quality)
    }

    fun setAutoDownloadForumMedia(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_DOWNLOAD_MEDIA, enabled).apply()
        _state.value = _state.value.copy(autoDownloadForumMedia = enabled)
    }

    fun setKeepScreenOnWhileReading(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, enabled).apply()
        _state.value = _state.value.copy(keepScreenOnWhileReading = enabled)
    }

    fun setScreenPrivacyEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SCREEN_PRIVACY, enabled).apply()
        _state.value = _state.value.copy(screenPrivacyEnabled = enabled)
    }

    companion object {
        private const val PREFS_NAME = "baccalaureate_app_settings"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_LARGE_TEXT = "large_text_comfort"
        private const val KEY_HAPTICS = "haptics_enabled"
        private const val KEY_VOICE_QUALITY = "voice_quality"
        private const val KEY_AUTO_DOWNLOAD_MEDIA = "auto_download_forum_media"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on_reading"
        private const val KEY_SCREEN_PRIVACY = "screen_privacy_enabled"

        @Volatile
        private var instance: AppPreferences? = null

        fun get(context: Context): AppPreferences =
            instance ?: synchronized(this) {
                instance ?: AppPreferences(context).also { instance = it }
            }
    }
}
