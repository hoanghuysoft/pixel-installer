package com.techfox.pixelinstaller.presentation.install.dialog

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/**
 * Shared motion specifications for the installation dialog/sheet.
 * Uses linear tween transitions with zero bounce for crisp, predictable motion.
 */
object DialogMotion {
    private const val DURATION_MS = 180

    val ContentSpring = tween<IntSize>(
        durationMillis = DURATION_MS,
        easing = LinearEasing,
    )

    val GenericSpring = tween<Float>(
        durationMillis = DURATION_MS,
        easing = LinearEasing,
    )

    val SlideTween = tween<IntOffset>(
        durationMillis = DURATION_MS,
        easing = LinearEasing,
    )

    val FadeTween = tween<Float>(
        durationMillis = DURATION_MS,
        easing = LinearEasing,
    )
}
