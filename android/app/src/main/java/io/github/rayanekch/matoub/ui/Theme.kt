package io.github.rayanekch.matoub.ui

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** The site's 13 colour schemes, mirrored as Compose palettes. */
data class AppColors(
    val id: String,
    val label: String,
    val bg: Color,
    val panel: Color,
    val elev: Color,
    val hover: Color,
    val fg: Color,
    val muted: Color,
    val dim: Color,
    val line: Color,
    val accent: Color,
    val accentHi: Color,
    val onAccent: Color,
    val isLight: Boolean = false,
) {
    val accentText: Color
        get() = when (id) {
            "catppuccin-latte" -> lerp(fg, accent, 0.60f)
            "rose-pine-dawn" -> lerp(fg, accent, 0.30f)
            "solarized-dark", "solarized-light" -> fg
            else -> accentHi
        }
    val heroTop: Color get() = lerp(panel, accent, 0.36f)
    val barTop: Color get() = lerp(panel, accent, 0.12f)
    val topBar: Color get() = lerp(panel, accent, 0.16f)
    val activeLineBg: Color get() = accent.copy(alpha = 0.16f)
    val lineInactive: Color get() = fg.copy(alpha = 0.38f)
    val linePast: Color get() = fg.copy(alpha = 0.55f)
    val lineIdle: Color get() = fg.copy(alpha = 0.55f)
    val hoverRow: Color get() = fg.copy(alpha = 0.08f)
    val softText: Color get() = fg.copy(alpha = 0.72f)
}

private fun c(hex: Long): Color = Color(0xFF000000L or hex)

val SitePalettes: List<AppColors> = listOf(
    AppColors(
        id = "", label = "Par défaut",
        bg = c(0x000000), panel = c(0x121212), elev = c(0x1A1A1A), hover = c(0x232323),
        fg = c(0xFFFFFF), muted = c(0xB3B3B3), dim = c(0xAFAFAF), line = c(0x2A2A2A),
        accent = c(0xEE6C3F), accentHi = c(0xFF8456), onAccent = c(0x140E0B),
    ),
    AppColors(
        id = "dracula", label = "Dracula",
        bg = c(0x21222C), panel = c(0x282A36), elev = c(0x343746), hover = c(0x44475A),
        fg = c(0xF8F8F2), muted = c(0xB8BCC8), dim = c(0xB4B8C4), line = c(0x44475A),
        accent = c(0xBD93F9), accentHi = c(0xFF79C6), onAccent = c(0x21222C),
    ),
    AppColors(
        id = "catppuccin", label = "Catppuccin Mocha",
        bg = c(0x11111B), panel = c(0x1E1E2E), elev = c(0x313244), hover = c(0x45475A),
        fg = c(0xCDD6F4), muted = c(0xA6ADC8), dim = c(0xA3A9C4), line = c(0x313244),
        accent = c(0xCBA6F7), accentHi = c(0xF5C2E7), onAccent = c(0x11111B),
    ),
    AppColors(
        id = "catppuccin-macchiato", label = "Catppuccin Macchiato",
        bg = c(0x181926), panel = c(0x24273A), elev = c(0x363A4F), hover = c(0x494D64),
        fg = c(0xCAD3F5), muted = c(0xA5ADCB), dim = c(0xA2AAC7), line = c(0x363A4F),
        accent = c(0xC6A0F6), accentHi = c(0xF5BDE6), onAccent = c(0x181926),
    ),
    AppColors(
        id = "catppuccin-frappe", label = "Catppuccin Frappé",
        bg = c(0x232634), panel = c(0x303446), elev = c(0x414559), hover = c(0x51576D),
        fg = c(0xC6D0F5), muted = c(0xACB4D6), dim = c(0xACB4D6), line = c(0x414559),
        accent = c(0xCA9EE6), accentHi = c(0xF4B8E4), onAccent = c(0x232634),
    ),
    AppColors(
        id = "catppuccin-latte", label = "Catppuccin Latte",
        bg = c(0xDCE0E8), panel = c(0xEFF1F5), elev = c(0xE6E9EF), hover = c(0xCCD0DA),
        fg = c(0x4C4F69), muted = c(0x5D6078), dim = c(0x5D6078), line = c(0xCCD0DA),
        accent = c(0x8839EF), accentHi = c(0xEA76CB), onAccent = c(0xFFFFFF), isLight = true,
    ),
    AppColors(
        id = "nord", label = "Nord",
        bg = c(0x242933), panel = c(0x2E3440), elev = c(0x3B4252), hover = c(0x434C5E),
        fg = c(0xECEFF4), muted = c(0xD8DEE9), dim = c(0xD4DAE5), line = c(0x434C5E),
        accent = c(0x88C0D0), accentHi = c(0x8FBCBB), onAccent = c(0x242933),
    ),
    AppColors(
        id = "rose-pine", label = "Rosé Pine",
        bg = c(0x191724), panel = c(0x1F1D2E), elev = c(0x26233A), hover = c(0x403D52),
        fg = c(0xE0DEF4), muted = c(0x908CAA), dim = c(0x908CAA), line = c(0x26233A),
        accent = c(0xC4A7E7), accentHi = c(0xEBBCBA), onAccent = c(0x191724),
    ),
    AppColors(
        id = "rose-pine-moon", label = "Rosé Pine Moon",
        bg = c(0x232136), panel = c(0x2A273F), elev = c(0x393552), hover = c(0x44415A),
        fg = c(0xE0DEF4), muted = c(0xA4A0BC), dim = c(0xA4A0BC), line = c(0x393552),
        accent = c(0xC4A7E7), accentHi = c(0xEA9A97), onAccent = c(0x232136),
    ),
    AppColors(
        id = "rose-pine-dawn", label = "Rosé Pine Dawn",
        bg = c(0xFAF4ED), panel = c(0xFFFAF3), elev = c(0xF2E9E1), hover = c(0xDFDAD9),
        fg = c(0x575279), muted = c(0x696487), dim = c(0x696487), line = c(0xF2E9E1),
        accent = c(0x907AA9), accentHi = c(0xD7827E), onAccent = c(0x000000), isLight = true,
    ),
    AppColors(
        id = "tokyo-night", label = "Tokyo Night",
        bg = c(0x1A1B26), panel = c(0x16161E), elev = c(0x292E42), hover = c(0x3B4261),
        fg = c(0xC0CAF5), muted = c(0xA9B1D6), dim = c(0xA5ADD1), line = c(0x292E42),
        accent = c(0x7AA2F7), accentHi = c(0xBB9AF7), onAccent = c(0x1A1B26),
    ),
    AppColors(
        id = "solarized-dark", label = "Solarized Dark",
        bg = c(0x002B36), panel = c(0x073642), elev = c(0x0D4B58), hover = c(0x15505F),
        fg = c(0xBDC6C6), muted = c(0xAAB6B6), dim = c(0xAAB6B6), line = c(0x073642),
        accent = c(0x268BD2), accentHi = c(0x2AA198), onAccent = c(0x000000),
    ),
    AppColors(
        id = "solarized-light", label = "Solarized Light",
        bg = c(0xFDF6E3), panel = c(0xEEE8D5), elev = c(0xE6DFCB), hover = c(0xD9D2BE),
        fg = c(0x48585E), muted = c(0x51656B), dim = c(0x51656B), line = c(0xEEE8D5),
        accent = c(0x268BD2), accentHi = c(0x6C71C4), onAccent = c(0x000000), isLight = true,
    ),
)

fun paletteFor(themeId: String): AppColors =
    SitePalettes.firstOrNull { it.id == themeId } ?: SitePalettes.first()

val LocalAppColors = staticCompositionLocalOf { SitePalettes.first() }

@Composable
fun MatoubTheme(themeId: String = "", content: @Composable () -> Unit) {
    val palette = paletteFor(themeId)
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity
            val window = activity?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = palette.isLight
                isAppearanceLightNavigationBars = palette.isLight
            }
        }
    }
    val base = if (palette.isLight) lightColorScheme() else darkColorScheme()
    val scheme = base.copy(
        primary = palette.accent,
        onPrimary = palette.onAccent,
        primaryContainer = lerp(palette.panel, palette.accent, 0.25f),
        onPrimaryContainer = palette.accentText,
        secondary = palette.accentHi,
        onSecondary = palette.onAccent,
        background = palette.bg,
        onBackground = palette.fg,
        surface = palette.panel,
        onSurface = palette.fg,
        surfaceVariant = palette.elev,
        onSurfaceVariant = palette.muted,
        surfaceContainer = palette.elev,
        surfaceContainerHigh = palette.hover,
        outline = palette.hover,
        outlineVariant = palette.line,
    )
    CompositionLocalProvider(LocalAppColors provides palette) {
        MaterialTheme(
            colorScheme = scheme,
            typography = Typography(),
            content = content,
        )
    }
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

fun songCountLabelSite(n: Int): String = if (n <= 1) "$n chanson" else "$n chansons"

fun albumCountLabel(n: Int): String = if (n <= 1) "$n album" else "$n albums"
