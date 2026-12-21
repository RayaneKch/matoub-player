package io.github.rayanekch.matoub.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Accent = Color(0xFFEE6C3F)
val AccentHi = Color(0xFFFF8456)
val Ink = Color(0xFF000000)
val SurfaceDark = Color(0xFF121212)
val SurfaceRaised = Color(0xFF1E1E1E)
val TextMuted = Color(0xFFB3B3B3)
val Divider = Color(0xFF2A2A2A)

private val MatoubColors = darkColorScheme(
    primary = Accent,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF4A2113),
    onPrimaryContainer = AccentHi,
    secondary = AccentHi,
    onSecondary = Color.Black,
    background = Ink,
    onBackground = Color.White,
    surface = SurfaceDark,
    onSurface = Color.White,
    surfaceVariant = SurfaceRaised,
    onSurfaceVariant = TextMuted,
    surfaceContainer = SurfaceRaised,
    surfaceContainerHigh = Color(0xFF242424),
    outline = Color(0xFF3A3A3A),
    outlineVariant = Divider,
)

@Composable
fun MatoubTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MatoubColors,
        typography = Typography(),
        content = content,
    )
}

fun fmtTime(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000L)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun fmtTimeSec(seconds: Int): String = fmtTime(seconds * 1000L)

fun fmtTotal(seconds: Int): String {
    val minutes = seconds / 60
    val h = minutes / 60
    val m = minutes % 60
    return if (h > 0) "%d h %02d min".format(h, m) else "$m min"
}

fun songCountLabel(n: Int): String = if (n <= 1) "$n titre" else "$n titres"
