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
