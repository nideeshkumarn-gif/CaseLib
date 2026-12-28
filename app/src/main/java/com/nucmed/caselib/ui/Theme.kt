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
    CLINICAL(
        "Clinical", "Crisp white with deep teal",
        AppPalette(
            bg = Color(0xFFF5F6F8), card = Color(0xFFFFFFFF), navy = Color(0xFF0F1B2D),
            onNavy = Color(0xFFFFFFFF), subOnNavy = Color(0xFFC5CCD8), teal = Color(0xFF0B6E6E),
            tealLight = Color(0xFFDDF1F0), tealSoft = Color(0xFF7FD6D2), line = Color(0xFFE2E6EC),
            muted = Color(0xFF5B6576), ink = Color(0xFF2D3748), isDark = false
        )
    ),
    PEARL(
        "Pearl", "Soft cool white with indigo",
        AppPalette(
            bg = Color(0xFFF7F8FA), card = Color(0xFFFFFFFF), navy = Color(0xFF1E2433),
            onNavy = Color(0xFFFFFFFF), subOnNavy = Color(0xFFC3C8D4), teal = Color(0xFF4652C4),
            tealLight = Color(0xFFE9EBFB), tealSoft = Color(0xFFB3B9F3), line = Color(0xFFE6E8EE),
            muted = Color(0xFF646B7A), ink = Color(0xFF2E3440), isDark = false,
            fill = Color(0xFF4652C4)
        )
    ),
    SAGE(
        "Sage", "Fresh light green, calm and natural",
        AppPalette(
            bg = Color(0xFFF3F6F2), card = Color(0xFFFFFFFF), navy = Color(0xFF1F2D27),
            onNavy = Color(0xFFFFFFFF), subOnNavy = Color(0xFFBFCDC5), teal = Color(0xFF2F6B4F),
            tealLight = Color(0xFFE1EEE6), tealSoft = Color(0xFF9CC9B0), line = Color(0xFFDFE7E1),
            muted = Color(0xFF5E6B64), ink = Color(0xFF2A332E), isDark = false,
            fill = Color(0xFF2F6B4F)
        )
    ),
    SKY(
        "Sky", "Airy light blue, clean and bright",
        AppPalette(
            bg = Color(0xFFF2F7FB), card = Color(0xFFFFFFFF), navy = Color(0xFF12263A),
            onNavy = Color(0xFFFFFFFF), subOnNavy = Color(0xFFBCD0E3), teal = Color(0xFF1F6FB2),
            tealLight = Color(0xFFDFEEFA), tealSoft = Color(0xFF9CC8EE), line = Color(0xFFDCE7F1),
            muted = Color(0xFF5B6B7C), ink = Color(0xFF26323F), isDark = false,
            fill = Color(0xFF1F6FB2)
        )
    ),
    MIDNIGHT(
        "Midnight", "Calm dark theme for the reporting room",
        AppPalette(
            bg = Color(0xFF0D131A), card = Color(0xFF161F29), navy = Color(0xFFE7ECF2),
            onNavy = Color(0xFF0D131A), subOnNavy = Color(0xFF4A5768), teal = Color(0xFF26968F),
            tealLight = Color(0xFF15373A), tealSoft = Color(0xFF7FD6D2), line = Color(0xFF263241),
            muted = Color(0xFF94A1B2), ink = Color(0xFFC9D2DD), isDark = true
        )
    ),
    OXFORD(
        "Oxford", "Warm ivory with Oxford blue",
        AppPalette(
            bg = Color(0xFFF4F1EA), card = Color(0xFFFFFDF8), navy = Color(0xFF14213D),
            onNavy = Color(0xFFFFFFFF), subOnNavy = Color(0xFFB8C1D3), teal = Color(0xFF2B4C7E),
            tealLight = Color(0xFFE2E8F2), tealSoft = Color(0xFFA9BEDF), line = Color(0xFFE4DDCF),
            muted = Color(0xFF6B6558), ink = Color(0xFF2E2A24), isDark = false
        )
    );

    companion object {
        fun from(name: String?) = entries.firstOrNull { it.name == name } ?: CLINICAL
    }
}

/** Remembers the chosen theme on the phone. */
object ThemeStore {
    private const val PREFS = "caselib_prefs"
    private const val KEY = "theme"
    var current by mutableStateOf(AppTheme.CLINICAL)
        private set

    fun load(context: Context) {
        current = AppTheme.from(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null))
    }

    fun set(context: Context, theme: AppTheme) {
        current = theme
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, theme.name).apply()
    }
}

val LocalPalette = staticCompositionLocalOf { AppTheme.CLINICAL.palette }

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
    primary = p.teal, onPrimary = Color.White,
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
