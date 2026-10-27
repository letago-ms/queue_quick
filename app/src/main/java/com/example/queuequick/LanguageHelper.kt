package com.example.queuequick

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

object LanguageHelper {

    fun setAppLanguage(languageCode: String) {
        AppCompatDelegate.setApplicationLocales(
            LocaleListCompat.forLanguageTags(languageCode)
        )
    }

    fun getAppLanguage(): String {
        return AppCompatDelegate.getApplicationLocales()
            .toLanguageTags()
            .substringBefore('-')
            .ifEmpty { "en" }
    }
}
