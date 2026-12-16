package com.akshysasi.daylog.ui

enum class DaylogThemeChoice(val label: String) {
    NOIR("Noir"),
    MIDNIGHT_BLUE("Midnight Blue"),
    FOREST("Forest"),
    WARM("Warm");

    companion object {
        fun fromName(name: String?): DaylogThemeChoice =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: NOIR
    }
}
