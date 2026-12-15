package com.kova.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

internal enum class AppLanguage(val nativeName: String, val locale: Locale) {
    ENGLISH("English", Locale.ENGLISH),
    SPANISH("Español", Locale.forLanguageTag("es-ES"));

    companion object {
        fun fromLocale(locale: Locale) = if (locale.language == "es") SPANISH else ENGLISH
    }
}

// Device-local preference, independent of workout backups and user-authored text.
private const val LANGUAGE_PREFERENCES = "kova_language"
private const val LANGUAGE_KEY = "language"
internal var appLanguage by mutableStateOf(AppLanguage.ENGLISH)
    private set

val appLocale: Locale get() = appLanguage.locale

fun tr(en: String, es: String): String = if (appLanguage == AppLanguage.SPANISH) es else en

internal fun Context.loadAppLanguage() {
    val code = getSharedPreferences(LANGUAGE_PREFERENCES, Context.MODE_PRIVATE).getString(LANGUAGE_KEY, null)
    appLanguage = AppLanguage.entries.firstOrNull { it.locale.language == code }
        ?: AppLanguage.fromLocale(resources.configuration.locales[0])
}

internal fun Context.selectAppLanguage(language: AppLanguage) {
    getSharedPreferences(LANGUAGE_PREFERENCES, Context.MODE_PRIVATE)
        .edit().putString(LANGUAGE_KEY, language.locale.language).apply()
    appLanguage = language
}
