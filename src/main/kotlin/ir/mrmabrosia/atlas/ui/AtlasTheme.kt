package ir.mrmabrosia.atlas.ui

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/** Shared ATLAS monochrome tokens. Keep values aligned with the Android design system. */
object AtlasPalette {
    val lightBackground = Color(0xFFF5F5F2)
    val lightSurface = Color(0xFFFFFFFF)
    val lightPrimary = Color(0xFF111111)
    val lightSecondary = Color(0xFF777777)
    val lightDivider = Color(0xFFE6E6E2)
    val darkBackground = Color(0xFF111111)
    val darkSurface = Color(0xFF1B1B1B)
    val darkPrimary = Color(0xFFF5F5F2)
    val darkSecondary = Color(0xFF999999)
    val darkDivider = Color(0xFF303030)
}

data class AtlasReaderPalette(
    val background: Color,
    val surface: Color,
    val text: Color,
    val secondary: Color
)

enum class AtlasReadingTheme(
    val label: String,
    val palette: AtlasReaderPalette
) {
    PAPER("Paper", AtlasReaderPalette(Color(0xFFF7F4EC), Color(0xFFFFFCF5), Color(0xFF292821), Color(0xFF777164))),
    SEPIA("Sepia", AtlasReaderPalette(Color(0xFFF1E5D2), Color(0xFFFAF1E3), Color(0xFF382D22), Color(0xFF796A58))),
    SAGE("Sage Mist", AtlasReaderPalette(Color(0xFFEAF0E8), Color(0xFFF4F7F1), Color(0xFF26342C), Color(0xFF607267))),
    CHARCOAL("Charcoal", AtlasReaderPalette(Color(0xFF20262B), Color(0xFF293138), Color(0xFFE9ECE9), Color(0xFFADB8B0))),
    DUSK("Dusk Blue", AtlasReaderPalette(Color(0xFF172431), Color(0xFF202F3D), Color(0xFFE7EEF4), Color(0xFFA8B8C6))),
    AMOLED("AMOLED", AtlasReaderPalette(Color(0xFF000000), Color(0xFF101010), Color(0xFFF5F5F5), Color(0xFFA3A3A3)));

    companion object {
        fun fromKey(key: String): AtlasReadingTheme =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: PAPER
    }
}

val AtlasLight = lightColorScheme(
    primary = AtlasPalette.lightPrimary, onPrimary = Color.White,
    background = AtlasPalette.lightBackground, onBackground = AtlasPalette.lightPrimary,
    surface = AtlasPalette.lightSurface, onSurface = AtlasPalette.lightPrimary,
    secondary = AtlasPalette.lightSecondary, outline = AtlasPalette.lightDivider
)

val AtlasDark = darkColorScheme(
    primary = AtlasPalette.darkPrimary, onPrimary = AtlasPalette.darkBackground,
    background = AtlasPalette.darkBackground, onBackground = AtlasPalette.darkPrimary,
    surface = AtlasPalette.darkSurface, onSurface = AtlasPalette.darkPrimary,
    secondary = AtlasPalette.darkSecondary, outline = AtlasPalette.darkDivider
)
