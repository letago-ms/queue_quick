package com.example.queuequick

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

object LanguageHelper {

    fun setAppLanguage(languageCode: String) {
        val tag = when (languageCode.lowercase()) {
            "zu" -> "zu"
            "af" -> "af"
            "st" -> "st"
            else -> "en"
        }
        val localeList = LocaleListCompat.forLanguageTags(tag)
        AppCompatDelegate.setApplicationLocales(localeList)
    }

    fun getAppLanguage(): String {
        val locales = AppCompatDelegate.getApplicationLocales()
        if (!locales.isEmpty) {
            val tag = locales[0]?.language.orEmpty().lowercase()
            if (tag in listOf("zu", "af", "st", "en")) {
                return tag
            }
        }
        return "en"
    }
}