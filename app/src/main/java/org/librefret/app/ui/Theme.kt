package org.librefret.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

// A valve amplifier in the dark: embers, wood and metal. Amber is always the root, and Spark is
// always the note sounding now.
val Amber = Color(0xFFFFAE3D)
val Ember = Color(0xFFFF5A1F)
val Spark = Color(0xFF3DF2DC)
val Wrong = Color(0xFFFF6B5E)
val Ivory = Color(0xFFF6ECDF)
val Ink = Color(0xFF120C0A)
val PanelColor = Color(0xFF211713)
val Muted = Color(0xFFB9A595)
val Metal = Color(0xFFA8978A)

private val colors = darkColorScheme(
    primary = Amber,
    onPrimary = Ink,
    secondaryContainer = Color(0xFF5C3312),
    onSecondaryContainer = Color(0xFFFFD9A0),
    background = Ink,
    onBackground = Ivory,
    surface = Ink,
    onSurface = Ivory,
    onSurfaceVariant = Muted,
    surfaceContainer = PanelColor,
    surfaceContainerHigh = Color(0xFF2D201A),
    surfaceContainerHighest = Color(0xFF3A2A22),
    outline = Color(0xFF80695A),
    outlineVariant = Color(0xFF4A372D),
)

/** Condensed type like the lettering on an amp. It comes with Android, so nothing is bundled. */
val Condensed = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.Bold).map {
        Font(DeviceFontFamilyName("sans-serif-condensed"), weight = it)
    }
)

private val typography = Typography().run {
    copy(
        displaySmall = displaySmall.copy(fontFamily = Condensed, fontWeight = FontWeight.Bold),
        headlineSmall = headlineSmall.copy(fontFamily = Condensed, fontWeight = FontWeight.Bold),
        titleLarge = titleLarge.copy(fontFamily = Condensed, fontWeight = FontWeight.Bold),
        titleMedium = titleMedium.copy(fontFamily = Condensed, fontWeight = FontWeight.Bold),
        bodyLarge = bodyLarge.copy(fontFamily = Condensed),
        bodyMedium = bodyMedium.copy(fontFamily = Condensed),
        labelLarge = labelLarge.copy(fontFamily = Condensed, fontWeight = FontWeight.Bold),
        labelMedium = labelMedium.copy(fontFamily = Condensed),
    )
}

@Composable
fun LibreFretTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
