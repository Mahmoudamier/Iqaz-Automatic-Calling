package com.ranna.callingassistant.domain.model

import java.util.Locale

/** In-app UI language. Persisted in DataStore and applied without restarting the app. */
enum class AppLanguage(val code: String) {
    ENGLISH("en"),
    ARABIC("ar");

    val isRtl: Boolean
        get() = this == ARABIC

    fun toLocale(): Locale = when (this) {
        ENGLISH -> Locale.US
        ARABIC -> Locale("ar")
    }

    companion object {
        fun fromCode(code: String?): AppLanguage? = entries.firstOrNull { it.code == code }

        /** Language used before the user has saved a preference. */
        fun systemDefault(): AppLanguage =
            if (Locale.getDefault().language == "ar") ARABIC else ENGLISH
    }
}
