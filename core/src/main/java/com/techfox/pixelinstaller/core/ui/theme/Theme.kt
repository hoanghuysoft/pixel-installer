package com.techfox.pixelinstaller.core.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.materialkolor.PaletteStyle
import com.materialkolor.material3.rememberDynamicColorScheme
import com.techfox.pixelinstaller.core.domain.AppThemePreset

@Composable
fun getPresetColorScheme(
    darkTheme: Boolean,
    preset: AppThemePreset,
    isAmoled: Boolean = false,
    paletteStyle: PaletteStyle = PaletteStyle.TonalSpot,
): ColorScheme {
    val seedColor = Color(preset.seedColorHex)
    return rememberDynamicColorScheme(
        seedColor = seedColor,
        isDark = darkTheme,
        isAmoled = darkTheme && isAmoled,
        primary = seedColor,
        neutral = Color(0xFF808080),
        style = paletteStyle,
    )
}

// M3 Expressive shapes: generous corner radii
val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

// ── Extended colors not covered by Material 3 ──────────
@Immutable
data class ExtendedColors(
    val warning: Color = Color.Unspecified,
    val onWarning: Color = Color.Unspecified,
    val warningContainer: Color = Color.Unspecified,
    val success: Color = Color.Unspecified,
)

val LocalExtendedColors = staticCompositionLocalOf { ExtendedColors() }

val LightExtendedColors = ExtendedColors(
    warning = WarningLight,
    onWarning = Color(0xFFFFFFFF),
    warningContainer = Color(0xFFFFF3E0),
    success = SuccessLight,
)

val DarkExtendedColors = ExtendedColors(
    warning = WarningDark,
    onWarning = Color(0xFF3E2700),
    warningContainer = Color(0xFF4E3600),
    success = SuccessDark,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PixelInstallerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    amoledMode: Boolean = false,
    themePreset: AppThemePreset = AppThemePreset.Green,
    paletteStyle: PaletteStyle = PaletteStyle.TonalSpot,
    content: @Composable () -> Unit,
) {
    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            remember(context, darkTheme) {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
        }
        else -> {
            getPresetColorScheme(
                darkTheme = darkTheme,
                preset = themePreset,
                isAmoled = darkTheme && amoledMode,
                paletteStyle = paletteStyle,
            )
        }
    }
    val colorScheme = remember(baseScheme, darkTheme, amoledMode) {
        if (darkTheme && amoledMode) {
            baseScheme.copy(
                background = Color.Black,
                surface = Color.Black,
                surfaceContainerLowest = Color.Black,
                surfaceContainerLow = Color(0xFF0F0F0F),
                surfaceContainer = Color(0xFF141414),
                surfaceContainerHigh = Color(0xFF1C1C1C),
                surfaceContainerHighest = Color(0xFF262626),
            )
        } else {
            baseScheme
        }
    }

    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors
    val currentDensity = LocalDensity.current
    val customDensity = remember(currentDensity) {
        object : Density by currentDensity {
            override val fontScale: Float
                get() = currentDensity.fontScale.coerceAtMost(1.15f)
        }
    }

    CompositionLocalProvider(
        LocalExtendedColors provides extendedColors,
        LocalDensity provides customDensity,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = ExpressiveShapes,
            content = content,
        )
    }
}
