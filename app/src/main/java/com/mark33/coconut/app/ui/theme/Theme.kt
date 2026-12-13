package com.mark33.coconut.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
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
import androidx.compose.ui.unit.dp
import com.mark33.coconut.core.CoconutThemeMode

@Immutable
data class CoconutSemanticColors(
    val ready: Color,
    val readyContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val planned: Color,
    val plannedContainer: Color,
    val cardBorder: Color,
    val heroScrimStart: Color,
    val heroScrimEnd: Color,
    val qrInk: Color,
    val qrPaper: Color
)

val LocalCoconutSemanticColors = staticCompositionLocalOf {
    TactileDarkSemantics
}

// 1. Tactile Dark (Default signature utility theme)
private val TactileDarkColorScheme = darkColorScheme(
    primary = Color(0xFF2EE59D),
    onPrimary = Color(0xFF062116),
    primaryContainer = Color(0xFF103828),
    onPrimaryContainer = Color(0xFFB5F9DA),
    secondary = Color(0xFF69C6FF),
    onSecondary = Color(0xFF042235),
    secondaryContainer = Color(0xFF123044),
    onSecondaryContainer = Color(0xFFCDEAFF),
    tertiary = Color(0xFFF5B041),
    onTertiary = Color(0xFF281900),
    tertiaryContainer = Color(0xFF3A290D),
    onTertiaryContainer = Color(0xFFFFDFAD),
    background = Color(0xFF0B0F14),
    onBackground = Color(0xFFE6EDF3),
    surface = Color(0xFF0B0F14),
    onSurface = Color(0xFFE6EDF3),
    surfaceVariant = Color(0xFF131A22),
    onSurfaceVariant = Color(0xFF93A4B8),
    surfaceContainerLowest = Color(0xFF080B0F),
    surfaceContainerLow = Color(0xFF10161D),
    surfaceContainer = Color(0xFF131A22),
    surfaceContainerHigh = Color(0xFF1A232E),
    surfaceContainerHighest = Color(0xFF222E3C),
    outline = Color(0xFF324154),
    outlineVariant = Color(0xFF232F3E),
    error = Color(0xFFF26B6B),
    onError = Color(0xFF330606),
    errorContainer = Color(0xFF3D171A),
    onErrorContainer = Color(0xFFFFD6D6)
)

private val TactileDarkSemantics = CoconutSemanticColors(
    ready = Color(0xFF2EE59D),
    readyContainer = Color(0xFF103828),
    warning = Color(0xFFF5B041),
    warningContainer = Color(0xFF38270C),
    danger = Color(0xFFF26B6B),
    dangerContainer = Color(0xFF3D171A),
    planned = Color(0xFF8AA2BE),
    plannedContainer = Color(0xFF1A2431),
    cardBorder = Color(0xFF263342),
    heroScrimStart = Color(0xE80B0F14),
    heroScrimEnd = Color(0x880B0F14),
    qrInk = Color(0xFF090D12),
    qrPaper = Color(0xFFF3F7FA)
)

// 2. Material You Fallback (used on Android < 12 or previews)
private val MaterialYouLightFallback = lightColorScheme(
    primary = Color(0xFF006C51),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF83F8CF),
    onPrimaryContainer = Color(0xFF002116),
    secondary = Color(0xFF1E6385),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC8E6FF),
    onSecondaryContainer = Color(0xFF001E2E),
    background = Color(0xFFF5F8FA),
    onBackground = Color(0xFF141B22),
    surface = Color(0xFFF5F8FA),
    onSurface = Color(0xFF141B22),
    surfaceVariant = Color(0xFFE7EEF3),
    onSurfaceVariant = Color(0xFF475666),
    surfaceContainer = Color(0xFFEDF2F7),
    surfaceContainerHigh = Color(0xFFE3EBF2),
    outline = Color(0xFF778799),
    outlineVariant = Color(0xFFCCD6E0),
    error = Color(0xFFC62828),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val MaterialYouLightSemantics = CoconutSemanticColors(
    ready = Color(0xFF006C51),
    readyContainer = Color(0xFFD0F7E8),
    warning = Color(0xFF9A5B00),
    warningContainer = Color(0xFFFFE9C4),
    danger = Color(0xFFBA1A1A),
    dangerContainer = Color(0xFFFFDAD6),
    planned = Color(0xFF4E5E71),
    plannedContainer = Color(0xFFE2E9F0),
    cardBorder = Color(0xFFCBD5E1),
    heroScrimStart = Color(0xEB0E151D),
    heroScrimEnd = Color(0x9A0E151D),
    qrInk = Color(0xFF0B0F14),
    qrPaper = Color(0xFFFFFFFF)
)

// 3. Monochrome Console (Minimal high-contrast technical mode)
private val MonochromeConsoleColorScheme = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF262626),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFD4D4D4),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF1E1E1E),
    onSecondaryContainer = Color(0xFFF2F2F2),
    tertiary = Color(0xFFB3B3B3),
    onTertiary = Color(0xFF000000),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF121212),
    onSurfaceVariant = Color(0xFFA8A8A8),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF121212),
    surfaceContainerHigh = Color(0xFF1B1B1B),
    surfaceContainerHighest = Color(0xFF262626),
    outline = Color(0xFF525252),
    outlineVariant = Color(0xFF2E2E2E),
    error = Color(0xFFFFFFFF),
    onError = Color(0xFF000000),
    errorContainer = Color(0xFF292929),
    onErrorContainer = Color(0xFFFFFFFF)
)

private val MonochromeConsoleSemantics = CoconutSemanticColors(
    ready = Color(0xFFFFFFFF),
    readyContainer = Color(0xFF242424),
    warning = Color(0xFFD6D6D6),
    warningContainer = Color(0xFF1E1E1E),
    danger = Color(0xFFFFFFFF),
    dangerContainer = Color(0xFF2C2C2C),
    planned = Color(0xFFA6A6A6),
    plannedContainer = Color(0xFF171717),
    cardBorder = Color(0xFF383838),
    heroScrimStart = Color(0xF2000000),
    heroScrimEnd = Color(0xAA000000),
    qrInk = Color(0xFF000000),
    qrPaper = Color(0xFFFFFFFF)
)

val CoconutShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun CoconutTheme(
    themeMode: CoconutThemeMode,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()

    val colorScheme: ColorScheme
    val semantics: CoconutSemanticColors

    when (themeMode) {
        CoconutThemeMode.TACTILE_DARK -> {
            colorScheme = TactileDarkColorScheme
            semantics = TactileDarkSemantics
        }
        CoconutThemeMode.MATERIAL_YOU -> {
            val useDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            colorScheme = when {
                useDynamic && systemDark -> dynamicDarkColorScheme(context)
                useDynamic && !systemDark -> dynamicLightColorScheme(context)
                systemDark -> TactileDarkColorScheme
                else -> MaterialYouLightFallback
            }
            semantics = if (systemDark) TactileDarkSemantics else MaterialYouLightSemantics
        }
        CoconutThemeMode.MONOCHROME_CONSOLE -> {
            colorScheme = MonochromeConsoleColorScheme
            semantics = MonochromeConsoleSemantics
        }
    }

    CompositionLocalProvider(LocalCoconutSemanticColors provides semantics) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CoconutTypography,
            shapes = CoconutShapes,
            content = content
        )
    }
}
