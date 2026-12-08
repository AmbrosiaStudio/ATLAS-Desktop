package ir.mrmabrosia.atlas.ui

import java.util.prefs.Preferences

/** Small OS-local preferences store; no account, sync, or telemetry is involved. */
object AtlasPreferences {
    private val preferences = Preferences.userRoot().node("ir/mrmabrosia/atlas")
    fun isDarkMode(): Boolean = preferences.getBoolean("darkMode", false)
    fun setDarkMode(enabled: Boolean) = preferences.putBoolean("darkMode", enabled)
}
