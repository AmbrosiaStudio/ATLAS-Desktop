package ir.mrmabrosia.atlas.ui

import java.util.prefs.Preferences

/** Small OS-local preferences store; no account, sync, or telemetry is involved. */
object AtlasPreferences {
    private val preferences = Preferences.userRoot().node("ir/mrmabrosia/atlas")
    fun isDarkMode(): Boolean = preferences.getBoolean("darkMode", false)
    fun setDarkMode(enabled: Boolean) = preferences.putBoolean("darkMode", enabled)

    fun readingTheme(): String = preferences.get("readingTheme", "PAPER")
    fun setReadingTheme(theme: String) = preferences.put("readingTheme", theme)

    fun readerFontSize(): Int = preferences.getInt("readerFontSize", 18).coerceIn(14, 28)
    fun setReaderFontSize(size: Int) = preferences.putInt("readerFontSize", size.coerceIn(14, 28))
}
