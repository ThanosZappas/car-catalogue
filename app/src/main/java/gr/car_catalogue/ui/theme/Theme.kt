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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import gr.car_catalogue.data.settings.ThemeMode

/*
 * "Showroom" palette (mockup B). Placeholder colours until the final app palette is provided:
 * every colour lives here, so swapping the palette touches only this file.
 */

private val ShowroomDark = darkColorScheme(
    primary = Color(0xFFFF8F3F),
    onPrimary = Color(0xFF331400),
    primaryContainer = Color(0xFF4A2A12),
    onPrimaryContainer = Color(0xFFFFDCC4),
    secondary = Color(0xFFE2C0A6),
    onSecondary = Color(0xFF3F2C1C),
    secondaryContainer = Color(0xFF332A23),
    onSecondaryContainer = Color(0xFFF3E0D2),
    tertiary = Color(0xFF8ED3C6),
    onTertiary = Color(0xFF00382F),
    background = Color(0xFF0E0E11),
    onBackground = Color(0xFFF2F2F5),
    surface = Color(0xFF0E0E11),
    onSurface = Color(0xFFF2F2F5),
    surfaceVariant = Color(0xFF26262C),
    onSurfaceVariant = Color(0xFFABABB5),
    surfaceContainerLowest = Color(0xFF09090B),
    surfaceContainerLow = Color(0xFF141418),
    surfaceContainer = Color(0xFF18181C),
    surfaceContainerHigh = Color(0xFF212126),
    surfaceContainerHighest = Color(0xFF2B2B31),
    outline = Color(0xFF5A5A63),
    outlineVariant = Color(0xFF2E2E35),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
)

private val ShowroomLight = lightColorScheme(
    primary = Color(0xFFA14C0C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDCC4),
    onPrimaryContainer = Color(0xFF341100),
    secondary = Color(0xFF75594A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF6E1D5),
    onSecondaryContainer = Color(0xFF2B1709),
    tertiary = Color(0xFF136A5E),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFFAF7F4),
    onBackground = Color(0xFF1D1B19),
    surface = Color(0xFFFAF7F4),
    onSurface = Color(0xFF1D1B19),
    surfaceVariant = Color(0xFFEDE6E0),
    onSurfaceVariant = Color(0xFF55504B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F0EC),
    surfaceContainer = Color(0xFFF0EAE5),
    surfaceContainerHigh = Color(0xFFEAE3DE),
    surfaceContainerHighest = Color(0xFFE4DCD6),
    outline = Color(0xFF857E78),
    outlineVariant = Color(0xFFD9D1CA),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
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

@Composable
fun CarCatalogueTheme(
    darkTheme: Boolean,
    dynamicColor: Boolean,
    content: @Composable () -> Unit,
) {
    val scheme: ColorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        darkTheme -> ShowroomDark
        else -> ShowroomLight
    }
    MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
}
