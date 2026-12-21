package com.kutlusoy.tvsig.models

/** The languages of the app. The order is the order of the choice in the settings. */
enum class AppLanguage(val id: Int, val tag: String) {
    AUTO(0, ""),
    ENGLISH(1, "en"),
    GERMAN(2, "de"),
    TURKISH(3, "tr"),
    PORTUGUESE_BR(4, "pt-BR"),
    SPANISH(5, "es"),
    FRENCH(6, "fr"),
    ITALIAN(7, "it"),
    DUTCH(8, "nl"),
    POLISH(9, "pl"),
    RUSSIAN(10, "ru"),
    CROATIAN(11, "hr"),
    SERBIAN_LATIN(12, "sr-Latn"),
    BOSNIAN(13, "bs"),
    BULGARIAN(14, "bg"),
    GREEK(15, "el"),
    ROMANIAN(16, "ro"),
    ALBANIAN(17, "sq"),
    SLOVENIAN(18, "sl");

    companion object {
        val DEFAULT = AUTO

        fun fromId(id: Int): AppLanguage = values().firstOrNull { it.id == id } ?: DEFAULT
    }
}
