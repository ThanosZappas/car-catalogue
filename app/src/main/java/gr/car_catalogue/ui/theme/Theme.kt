package gr.car_catalogue.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import gr.car_catalogue.data.settings.AppPalette
import gr.car_catalogue.data.settings.ThemeMode

/*
 * Two palettes chosen by Kostas (2026-12-02), each with a light and a dark scheme:
 *  - Sport: asphalt/carbon greys, steel, chalk and racing yellow (#FFC20E). In light mode, yellow
 *    stays on buttons and tiles, but yellow *text* becomes dark gold so it is readable.
 *  - Grape: coffee bean, midnight violet, deep purple, grape soda and lilac (#EDE4F5).
 * Every colour of the app lives in this file.
 */

/** Colours Material's scheme has no role for. */
@Immutable
data class ExtraColors(
    /** Main call to action ("Find used", the filter button): filled with this. */
    val cta: Color,
    val onCta: Color,
    /** Soft glow behind hero headers. */
    val glow: Color,
)

val LocalExtraColors = staticCompositionLocalOf { ExtraColors(Color.Unspecified, Color.Unspecified, Color.Unspecified) }

// --- Sport ------------------------------------------------------------------------------------------

private object Sport {
    val Asphalt = Color(0xFF0C0D0F)
    val Carbon = Color(0xFF16181C)
    val Carbon2 = Color(0xFF202328)
    val Gunmetal = Color(0xFF2B2E34)
    val Steel = Color(0xFFA3A8B0)
    val Chalk = Color(0xFFF4F2EC)
    val Yellow = Color(0xFFFFC20E)
    val Gold = Color(0xFF7A5A00) // yellow for text on light backgrounds
}

private val SportDark = darkColorScheme(
    primary = Sport.Yellow,
    onPrimary = Sport.Asphalt,
    primaryContainer = Sport.Yellow,
    onPrimaryContainer = Sport.Asphalt,
    secondary = Sport.Steel,
    onSecondary = Sport.Asphalt,
    secondaryContainer = Sport.Yellow,
    onSecondaryContainer = Sport.Asphalt,
    tertiary = Color(0xFFFFD866),
    onTertiary = Sport.Asphalt,
    background = Sport.Asphalt,
    onBackground = Sport.Chalk,
    surface = Sport.Asphalt,
    onSurface = Sport.Chalk,
    surfaceVariant = Sport.Gunmetal,
    onSurfaceVariant = Sport.Steel,
    surfaceContainerLowest = Color(0xFF070809),
    surfaceContainerLow = Color(0xFF121417),
    surfaceContainer = Sport.Carbon,
    surfaceContainerHigh = Sport.Carbon2,
    surfaceContainerHighest = Sport.Gunmetal,
    outline = Color(0xFF5F646C),
    outlineVariant = Color(0xFF2E3137),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
)

private val SportLight = lightColorScheme(
    primary = Sport.Gold,
    onPrimary = Color.White,
    primaryContainer = Sport.Yellow,
    onPrimaryContainer = Sport.Asphalt,
    secondary = Color(0xFF4D5158),
    onSecondary = Color.White,
    secondaryContainer = Sport.Yellow,
    onSecondaryContainer = Sport.Asphalt,
    tertiary = Color(0xFF5C4300),
    onTertiary = Color.White,
    background = Sport.Chalk,
    onBackground = Sport.Asphalt,
    surface = Sport.Chalk,
    onSurface = Sport.Asphalt,
    surfaceVariant = Color(0xFFE8E5DD),
    onSurfaceVariant = Color(0xFF4D5158),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAF8F3),
    surfaceContainer = Color(0xFFEFECE5),
    surfaceContainerHigh = Color(0xFFE8E5DD),
    surfaceContainerHighest = Color(0xFFDDD9CF),
    outline = Color(0xFF7D7F84),
    outlineVariant = Color(0xFFD3CFC5),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
)

// --- Grape --------------------------------------------------------------------------------------------

private object Grape {
    val CoffeeBean = Color(0xFF170F11)
    val Coffee2 = Color(0xFF241A1E)
    val MidnightViolet = Color(0xFF402039)
    val Violet2 = Color(0xFF4B2A44)
    val DeepPurple = Color(0xFF5C164E)
    val GrapeSoda = Color(0xFF9B287B)
    val GrapeLight = Color(0xFFDB86C4) // grape for text on dark backgrounds
    val Lilac = Color(0xFFEDE4F5)
    val LilacMuted = Color(0xFFBFB4C6)
}

private val GrapeDark = darkColorScheme(
    primary = Grape.GrapeLight,
    onPrimary = Color(0xFF2A0D22),
    primaryContainer = Grape.DeepPurple,
    onPrimaryContainer = Grape.Lilac,
    secondary = Grape.LilacMuted,
    onSecondary = Grape.CoffeeBean,
    secondaryContainer = Grape.DeepPurple,
    onSecondaryContainer = Grape.Lilac,
    tertiary = Color(0xFFE8B4DA),
    onTertiary = Grape.CoffeeBean,
    background = Grape.CoffeeBean,
    onBackground = Grape.Lilac,
    surface = Grape.CoffeeBean,
    onSurface = Grape.Lilac,
    surfaceVariant = Grape.MidnightViolet,
    onSurfaceVariant = Grape.LilacMuted,
    surfaceContainerLowest = Color(0xFF110B0D),
    surfaceContainerLow = Color(0xFF1D1418),
    surfaceContainer = Grape.Coffee2,
    surfaceContainerHigh = Color(0xFF32202E),
    surfaceContainerHighest = Grape.MidnightViolet,
    outline = Color(0xFF7E6A7A),
    outlineVariant = Grape.Violet2,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
)

private val GrapeLight = lightColorScheme(
    primary = Grape.GrapeSoda,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEFD5EA),
    onPrimaryContainer = Grape.DeepPurple,
    secondary = Color(0xFF5A4652),
    onSecondary = Color.White,
    secondaryContainer = Grape.Lilac,
    onSecondaryContainer = Grape.DeepPurple,
    tertiary = Grape.DeepPurple,
    onTertiary = Color.White,
    background = Color(0xFFF7F2FA),
    onBackground = Grape.CoffeeBean,
    surface = Color(0xFFF7F2FA),
    onSurface = Grape.CoffeeBean,
    surfaceVariant = Grape.Lilac,
    onSurfaceVariant = Color(0xFF5A4652),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBF8FD),
    surfaceContainer = Color(0xFFF2ECF7),
    surfaceContainerHigh = Grape.Lilac,
    surfaceContainerHighest = Color(0xFFE2D6EC),
    outline = Color(0xFF85738A),
    outlineVariant = Color(0xFFDCCFE4),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
)

private val AppTypography = Typography().run {
    copy(
        displaySmall = displaySmall.copy(fontWeight = FontWeight.Bold),
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.Bold),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

@Composable
fun isDarkTheme(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

private fun extras(palette: AppPalette, dark: Boolean): ExtraColors = when (palette) {
    AppPalette.SPORT -> ExtraColors(Sport.Yellow, Sport.Asphalt, if (dark) Sport.Yellow.copy(alpha = 0.20f) else Sport.Yellow.copy(alpha = 0.45f))
    AppPalette.GRAPE -> ExtraColors(Grape.GrapeSoda, Color.White, if (dark) Grape.DeepPurple.copy(alpha = 0.85f) else Grape.Lilac)
}

@Composable
fun CarCatalogueTheme(
    darkTheme: Boolean,
    palette: AppPalette,
    dynamicColor: Boolean,
    content: @Composable () -> Unit,
) {
    val useDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val scheme: ColorScheme = when {
        useDynamic -> {
            val ctx = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        palette == AppPalette.GRAPE -> if (darkTheme) GrapeDark else GrapeLight
        else -> if (darkTheme) SportDark else SportLight
    }
    val extra = if (useDynamic) ExtraColors(scheme.primary, scheme.onPrimary, scheme.primaryContainer) else extras(palette, darkTheme)
    CompositionLocalProvider(LocalExtraColors provides extra) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
    }
}
