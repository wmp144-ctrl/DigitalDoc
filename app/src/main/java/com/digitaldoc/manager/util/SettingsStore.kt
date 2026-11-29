package com.digitaldoc.manager.util

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class SettingsStore(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences("app_settings", Context.MODE_PRIVATE)

    private val _theme = MutableStateFlow(
        preferences.getString(KEY_THEME, THEME_SYSTEM) ?: THEME_SYSTEM
    )
    val theme: StateFlow<String> = _theme.asStateFlow()

    private val _notificationsEnabled = MutableStateFlow(
        preferences.getBoolean(KEY_NOTIFICATIONS, true)
    )
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    private val _reminderDays = MutableStateFlow(
        preferences.getInt(KEY_REMINDER_DAYS, 7)
    )
    val reminderDays: StateFlow<Int> = _reminderDays.asStateFlow()

    private val _ocrLanguage = MutableStateFlow(
        preferences.getString(KEY_OCR_LANGUAGE, OCR_FAS_ENG) ?: OCR_FAS_ENG
    )
    val ocrLanguage: StateFlow<String> = _ocrLanguage.asStateFlow()

    fun setTheme(value: String) {
        if (value !in setOf(THEME_SYSTEM, THEME_LIGHT, THEME_DARK)) return
        preferences.edit().putString(KEY_THEME, value).apply()
        _theme.value = value
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_NOTIFICATIONS, enabled).apply()
        _notificationsEnabled.value = enabled
    }

    fun setReminderDays(days: Int) {
        val safe = days.coerceIn(1, 60)
        preferences.edit().putInt(KEY_REMINDER_DAYS, safe).apply()
        _reminderDays.value = safe
    }

    fun setOcrLanguage(value: String) {
        preferences.edit().putString(KEY_OCR_LANGUAGE, value).apply()
        _ocrLanguage.value = value
    }

    fun currentLanguage(): String {
        val tags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        if (tags.isNotBlank()) return tags.substringBefore(',').substringBefore('-')
        return if (Locale.getDefault().language == "fa") "fa" else "en"
    }

    fun setLanguage(tag: String) {
        if (tag !in setOf("fa", "en")) return
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
    }

    companion object {
        const val THEME_SYSTEM = "system"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"

        const val OCR_FAS_ENG = "fas+eng"
        const val OCR_ENG = "eng"

        private const val KEY_THEME = "theme"
        private const val KEY_NOTIFICATIONS = "notifications_enabled"
        private const val KEY_REMINDER_DAYS = "reminder_days"
        private const val KEY_OCR_LANGUAGE = "ocr_language"
    }
}
