package com.example.gymtracker.data

/**
 * The appearance setting. Match system is the default (no stored choice, or an unknown one), so
 * the app opens in the same theme as the splash, which can only follow the phone.
 */
enum class ThemeMode(val displayName: String) {
    System("Match system"),
    Light("Light"),
    Dark("Dark");

    companion object {
        fun fromName(name: String?): ThemeMode = entries.firstOrNull { it.name == name } ?: System
    }
}
