package com.akshysasi.daylog.data

/**
 * Optional daily mood stored on a journal entry as its enum [name].
 * Entries recorded before mood tracking (or saved without one) keep a null mood.
 */
enum class Mood(val label: String) {
    GREAT("Great"),
    GOOD("Good"),
    OKAY("Okay"),
    LOW("Low"),
    DIFFICULT("Difficult");

    companion object {
        fun fromName(name: String?): Mood? = entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}
