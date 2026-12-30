package com.nucmed.caselib.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.nucmed.caselib.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** One set of colours per theme. Screens read them through the tokens below (Navy, Teal, Bg …). */
data class AppPalette(
    val bg: Color,          // screen background
    val card: Color,        // cards, fields, sheets
    val navy: Color,        // main text and strong fills
    val onNavy: Color,      // text on a strong fill
    val subOnNavy: Color,   // secondary text on a strong fill
    val teal: Color,        // accent (buttons, highlights)
    val tealLight: Color,   // soft accent background
    val tealSoft: Color,    // accent on dark areas
    val line: Color,        // borders and dividers
    val muted: Color,       // secondary text
    val ink: Color,         // body text
    val isDark: Boolean,
    val fill: Color = navy  // strong fills: selected tile, main buttons (accent on the airy themes)
)

enum class AppTheme(val label: String, val blurb: String, val palette: AppPalette) {
    SUNSHINE(
        "Sunshine", "Warm cream with sunny orange",
        AppPalette(
            bg = Color(0xFFFFF7EC), card = Color(0xFFFFFFFF), navy = Color(0xFF3A2A1A),
            onNavy = Color(0xFFFFFFFF), subOnNavy = Color(0xFFFFE3C8), teal = Color(0xFFD35F12),
            tealLight = Color(0xFFFFE6D2), tealSoft = Color(0xFFFFB27A), line = Color(0xFFF2E3D2),
            muted = Color(0xFF7A6553), ink = Color(0xFF3F3125), isDark = false,
            fill = Color(0xFFD35F12)
        )
    ),
    CORAL(
        "Coral", "Soft blush pink with coral",
        AppPalette(
            bg = Color(0xFFFFF3F3), card = Color(0xFFFFFFFF), navy = Color(0xFF3B1F25),
            onNavy = Color(0xFFFFFFFF), subOnNavy = Color(0xFFFFD6DC), teal = Color(0xFFD6435A),
            tealLight = Color(0xFFFFE0E5), tealSoft = Color(0xFFFFA3B0), line = Color(0xFFF4DDE0),
            muted = Color(0xFF7D5F64), ink = Color(0xFF40292E), isDark = false,
            fill = Color(0xFFD6435A)
        )
    ),
    MINT(
        "Mint", "Fresh, cheerful mint green",
        AppPalette(
            bg = Color(0xFFEFFAF4), card = Color(0xFFFFFFFF), navy = Color(0xFF163A2C),
            onNavy = Color(0xFFFFFFFF), subOnNavy = Color(0xFFC8EEDC), teal = Color(0xFF1A8F62),
            tealLight = Color(0xFFD3F2E3), tealSoft = Color(0xFF86D9B4), line = Color(0xFFD8EDE2),
            muted = Color(0xFF587366), ink = Color(0xFF22392F), isDark = false,
            fill = Color(0xFF1A8F62)
        )
    ),
    LAVENDER(
        "Lavender", "Gentle lilac with purple",
        AppPalette(
            bg = Color(0xFFF7F3FD), card = Color(0xFFFFFFFF), navy = Color(0xFF2A2140),
            onNavy = Color(0xFFFFFFFF), subOnNavy = Color(0xFFE0D6F7), teal = Color(0xFF7649CC),
            tealLight = Color(0xFFECE4FC), tealSoft = Color(0xFFC2ACF5), line = Color(0xFFE6DFF5),
            muted = Color(0xFF6C6385), ink = Color(0xFF302845), isDark = false,
            fill = Color(0xFF7649CC)
        )
    ),
    OCEAN(
        "Ocean", "Bright aqua and sky blue",
        AppPalette(
            bg = Color(0xFFEEF8FC), card = Color(0xFFFFFFFF), navy = Color(0xFF10324A),
            onNavy = Color(0xFFFFFFFF), subOnNavy = Color(0xFFC6E8F7), teal = Color(0xFF0A7FB8),
            tealLight = Color(0xFFD6EEFA), tealSoft = Color(0xFF8ED0F0), line = Color(0xFFD7EAF4),
            muted = Color(0xFF557082), ink = Color(0xFF1E3545), isDark = false,
            fill = Color(0xFF0A7FB8)
        )
    ),
    STARRY(
        "Starry night", "Cosy dark purple with warm gold",
        AppPalette(
            bg = Color(0xFF1B1727), card = Color(0xFF262037), navy = Color(0xFFF3EFFA),
            onNavy = Color(0xFF1B1727), subOnNavy = Color(0xFF5E5675), teal = Color(0xFFF2A93B),
            tealLight = Color(0xFF3A2F2A), tealSoft = Color(0xFFFFD08A), line = Color(0xFF362E4B),
            muted = Color(0xFFAAA2C0), ink = Color(0xFFDDD7EB), isDark = true,
            fill = Color(0xFFF2A93B)
        )
    );

    companion object {
        fun from(name: String?) = entries.firstOrNull { it.name == name } ?: SUNSHINE
    }
}

/** Remembers the chosen theme on the phone. */
object ThemeStore {
    private const val PREFS = "caselib_prefs"
    private const val KEY = "theme"
    var current by mutableStateOf(AppTheme.SUNSHINE)
        private set

    fun load(context: Context) {
        current = AppTheme.from(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null))
    }

    fun set(context: Context, theme: AppTheme) {
        current = theme
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, theme.name).apply()
    }
}

val LocalPalette = staticCompositionLocalOf { AppTheme.SUNSHINE.palette }

val Bg: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.bg
val CardBg: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.card
val Navy: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.navy
val Fill: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.fill
val OnNavy: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.onNavy
val SubOnNavy: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.subOnNavy
val Teal: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.teal
val TealLight: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.tealLight
val TealSoft: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.tealSoft
val Line: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.line
val Muted: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.muted
val Ink: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.ink

/** Accent that reads well on a strong (Navy) fill in every theme. */
val AccentOnNavy: Color @Composable @ReadOnlyComposable get() =
    if (LocalPalette.current.isDark) LocalPalette.current.teal else LocalPalette.current.tealSoft

// Fixed colours for the dark image tools (camera, annotation, viewer) – same in every theme
val Dark = Color(0xFF0A0F17)
val Amber = Color(0xFFF7C56B)
val ToolTeal = Color(0xFF0B6E6E)
val ToolTealSoft = Color(0xFF7FD6D2)

private fun schemeFor(p: AppPalette) = if (p.isDark) darkColorScheme(
    primary = p.teal, onPrimary = p.onNavy,
    primaryContainer = p.tealLight, onPrimaryContainer = p.tealSoft,
    secondary = p.navy, onSecondary = p.onNavy,
    secondaryContainer = p.navy, onSecondaryContainer = p.onNavy,
    background = p.bg, onBackground = p.navy,
    surface = p.card, onSurface = p.navy,
    surfaceVariant = p.line, onSurfaceVariant = p.muted,
    surfaceContainerHigh = p.card, surfaceContainerHighest = p.card, surfaceContainer = p.card,
    outline = p.line, outlineVariant = p.line
) else lightColorScheme(
    primary = p.teal, onPrimary = Color.White,
    primaryContainer = p.tealLight, onPrimaryContainer = p.navy,
    secondary = p.navy, onSecondary = p.onNavy,
    secondaryContainer = p.navy, onSecondaryContainer = p.onNavy,
    background = p.bg, onBackground = p.navy,
    surface = p.card, onSurface = p.navy,
    surfaceVariant = p.line, onSurfaceVariant = p.muted,
    surfaceContainerHigh = p.card, surfaceContainerHighest = p.card, surfaceContainer = p.card,
    outline = p.line, outlineVariant = p.line
)

/** Inter – a clean, highly legible typeface (bundled, SIL Open Font License). */
val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold)
)

private fun TextStyle.inter() = copy(fontFamily = Inter)

private val base = Typography()
private val typography = Typography(
    displayLarge = base.displayLarge.inter(),
    displayMedium = base.displayMedium.inter(),
    displaySmall = base.displaySmall.inter(),
    headlineLarge = base.headlineLarge.inter(),
    headlineMedium = base.headlineMedium.inter().copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineSmall = base.headlineSmall.inter().copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    titleLarge = base.titleLarge.inter().copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleMedium = base.titleMedium.inter().copy(fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.inter(),
    bodyLarge = base.bodyLarge.inter().copy(letterSpacing = 0.sp),
    bodyMedium = base.bodyMedium.inter().copy(letterSpacing = 0.sp),
    bodySmall = base.bodySmall.inter().copy(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = base.labelLarge.inter(),
    labelMedium = base.labelMedium.inter(),
    labelSmall = base.labelSmall.inter().copy(fontSize = 12.sp)
)

val LabelCaps: TextStyle
    @Composable @ReadOnlyComposable
    get() = TextStyle(fontFamily = Inter, fontSize = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.6.sp, color = Muted)

@Composable
fun CaseLibTheme(content: @Composable () -> Unit) {
    val p = ThemeStore.current.palette
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = schemeFor(p), typography = typography, content = content)
    }
}
