package com.encondata.harbormaster.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** The HSL Suite palette (web/src/hsl-ui), as the HackSpaceLabs Android app uses it. */
object Brand {
    val Navy = Color(0xFF01355D)
    val Ink = Color(0xFF0B3560)
    val Orange = Color(0xFFFE6A18)
    val Amber = Color(0xFFFCAC24)
    val Cyan = Color(0xFF00ABD0)
    val Sky = Color(0xFF74D6ED)
    val Red = Color(0xFFEC1F24)
    val Paper = Color(0xFFF7F9FB)
    val Night = Color(0xFF07182A)
}

private val Light = lightColorScheme(
    primary = Brand.Navy, onPrimary = Color.White,
    primaryContainer = Color(0xFFD3E6F5), onPrimaryContainer = Brand.Navy,
    secondary = Brand.Orange, onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE2D1), onSecondaryContainer = Color(0xFF5A2100),
    tertiary = Brand.Cyan, onTertiary = Color.White,
    background = Brand.Paper, onBackground = Color(0xFF0E1B26),
    surface = Brand.Paper, onSurface = Color(0xFF0E1B26),
    surfaceVariant = Color(0xFFE3E9EF), onSurfaceVariant = Color(0xFF46535E),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF1F4F7),
    surfaceContainer = Color(0xFFEBEFF3), surfaceContainerHigh = Color(0xFFE5EAEF),
    surfaceContainerHighest = Color(0xFFDFE5EB),
    outline = Color(0xFF76838E), outlineVariant = Color(0xFFC5CED6),
    error = Color(0xFFC4161C),
)

private val Dark = darkColorScheme(
    primary = Brand.Sky, onPrimary = Color(0xFF00303D),
    primaryContainer = Color(0xFF0E3A55), onPrimaryContainer = Color(0xFFCDEFF8),
    secondary = Brand.Amber, onSecondary = Color(0xFF3A2400),
    secondaryContainer = Color(0xFF4A3000), onSecondaryContainer = Color(0xFFFFDDB0),
    tertiary = Brand.Orange, onTertiary = Color.White,
    background = Brand.Night, onBackground = Color(0xFFE4ECF3),
    surface = Brand.Night, onSurface = Color(0xFFE4ECF3),
    surfaceVariant = Color(0xFF1C3044), onSurfaceVariant = Color(0xFFB4C3D0),
    surfaceContainerLowest = Color(0xFF041120), surfaceContainerLow = Color(0xFF0B1F33),
    surfaceContainer = Color(0xFF10253A), surfaceContainerHigh = Color(0xFF152B41),
    surfaceContainerHighest = Color(0xFF1B3249),
    outline = Color(0xFF7E8F9E), outlineVariant = Color(0xFF2A4157),
    error = Color(0xFFFF6B6E),
)

/** Light unless the person turns dark on in the app (never follows the system setting, like the web app). */
@Composable
fun HarborTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}

/** Column colours by name, as web/src/styles.css defines them (--c-*). */
fun columnColor(name: String, dark: Boolean): Color = when (name) {
    "slate" -> if (dark) Color(0xFF8395A6) else Color(0xFF6F8192)
    "blue" -> if (dark) Color(0xFF22A9D6) else Color(0xFF0088B1)
    "teal" -> Color(0xFF00A5A8)
    "green" -> Color(0xFF2F8A4F)
    "amber" -> Color(0xFFF0A01A)
    "orange" -> Color(0xFFFD6A17)
    "red" -> if (dark) Color(0xFFFF4B4F) else Color(0xFFEC1F24)
    "violet" -> Color(0xFF7A58C2)
    else -> Color(0xFF9AA3AD)
}

fun priorityColor(p: String?): Color = when (p) {
    "critical" -> Color(0xFFEC1F24)
    "high" -> Color(0xFFFD6A17)
    "medium" -> Color(0xFFF0A01A)
    "low" -> Color(0xFF6F8192)
    else -> Color(0xFF9AA3AD)
}
