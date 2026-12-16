package com.techfox.pixelinstaller.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import com.techfox.pixelinstaller.core.domain.AppThemePreset
import com.techfox.pixelinstaller.core.ui.theme.ExtendedColors
import com.techfox.pixelinstaller.core.ui.theme.LocalExtendedColors
import com.techfox.pixelinstaller.core.ui.theme.ExpressiveShapes

// Type alias & Forwarding for 100% backwards compatibility in app module
typealias ExtendedColors = ExtendedColors

val LocalExtendedColors = LocalExtendedColors
val ExpressiveShapes = ExpressiveShapes

@Composable
fun PixelInstallerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    amoledMode: Boolean = false,
    themePreset: AppThemePreset = AppThemePreset.Orange,
    content: @Composable () -> Unit
) {
    com.techfox.pixelinstaller.core.ui.theme.PixelInstallerTheme(
        darkTheme = darkTheme,
        dynamicColor = dynamicColor,
        amoledMode = amoledMode,
        themePreset = themePreset,
        content = content
    )
}