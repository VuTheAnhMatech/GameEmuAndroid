package com.vutheanh.gameemuandroid.core.locale

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import javax.inject.Inject
import javax.inject.Singleton

enum class AppLanguage(val tag: String?) {
    System(null),
    English("en"),
    Vietnamese("vi")
}

/**
 * Per-app language backed by the platform (system settings on Android 13+,
 * AppCompat storage below). The platform is the single source of truth.
 */
@Singleton
class LanguageSettings @Inject constructor() {
    val current: AppLanguage
        get() {
            val tag = AppCompatDelegate.getApplicationLocales().toLanguageTags()
            return AppLanguage.entries.firstOrNull { it.tag == tag } ?: AppLanguage.System
        }

    /** Applying a language recreates started activities. */
    fun set(language: AppLanguage) {
        AppCompatDelegate.setApplicationLocales(
            language.tag?.let(LocaleListCompat::forLanguageTags) ?: LocaleListCompat.getEmptyLocaleList()
        )
    }
}
