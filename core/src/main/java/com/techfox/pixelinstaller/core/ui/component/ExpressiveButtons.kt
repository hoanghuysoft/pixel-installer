package com.techfox.pixelinstaller.core.ui.component

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    contentDescription: String?,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    size: Dp = 44.dp,
    enabled: Boolean = true
) {
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(size),
        shapes = IconButtonDefaults.shapes(),
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor.copy(alpha = 0.38f),
            disabledContentColor = contentColor.copy(alpha = 0.38f)
        )
    ) {
        val iconSize = when {
            size < 32.dp -> 14.dp
            size < 36.dp -> 16.dp
            size <= 40.dp -> 18.dp
            else -> 22.dp
        }
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(iconSize)
        )
    }
}

enum class ButtonMode {
    Normal,
    Outline,
    FilledTonal
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveButton(
    onClick: () -> Unit,
    text: String,
    modifier: Modifier = Modifier,
    mode: ButtonMode = ButtonMode.Normal,
    icon: ImageVector? = null,
    containerColor: Color? = null,
    contentColor: Color? = null,
    enabled: Boolean = true,
    height: Dp = 44.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
    maxLines: Int = 1,
    shapes: androidx.compose.material3.ButtonShapes = ButtonDefaults.shapes(),
) {
    // Resolve dynamic defaults based on the chosen ButtonMode
    val resolvedContainerColor = containerColor ?: when (mode) {
        ButtonMode.Normal -> MaterialTheme.colorScheme.primary
        ButtonMode.Outline -> Color.Transparent
        ButtonMode.FilledTonal -> MaterialTheme.colorScheme.secondaryContainer
    }

    val resolvedContentColor = contentColor ?: when (mode) {
        ButtonMode.Normal -> MaterialTheme.colorScheme.onPrimary
        ButtonMode.Outline -> MaterialTheme.colorScheme.primary
        ButtonMode.FilledTonal -> MaterialTheme.colorScheme.onSecondaryContainer
    }

    val buttonColors = ButtonDefaults.buttonColors(
        containerColor = resolvedContainerColor,
        contentColor = resolvedContentColor,
        disabledContainerColor = if (mode == ButtonMode.Outline) Color.Transparent else resolvedContainerColor.copy(alpha = 0.12f),
        disabledContentColor = resolvedContentColor.copy(alpha = 0.38f)
    )

    // Shared internal content structure
    val buttonContent: @Composable () -> Unit = {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.size(8.dp))
        }
        Text(
            text = text,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelLarge,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }

    // Render corresponding M3 component depending on the mode
    when (mode) {
        ButtonMode.Normal -> {
            Button(
                onClick = onClick,
                modifier = modifier.heightIn(min = height),
                shapes = shapes,
                enabled = enabled,
                colors = buttonColors,
                contentPadding = contentPadding
            ) { buttonContent() }
        }
        ButtonMode.Outline -> {
            OutlinedButton(
                onClick = onClick,
                modifier = modifier.heightIn(min = height),
                shapes = shapes,
                enabled = enabled,
                colors = buttonColors,
                border = ButtonDefaults.outlinedButtonBorder(enabled),
                contentPadding = contentPadding
            ) { buttonContent() }
        }
        ButtonMode.FilledTonal -> {
            FilledTonalButton(
                onClick = onClick,
                modifier = modifier.heightIn(min = height),
                shapes = shapes,
                enabled = enabled,
                colors = buttonColors,
                contentPadding = contentPadding
            ) { buttonContent() }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun expressiveConnectedLeadingShapes(
    innerCorner: Dp = 8.dp,
    pressedCorner: Dp = 14.dp,
): androidx.compose.material3.ButtonShapes = androidx.compose.material3.ButtonShapes(
    shape = androidx.compose.foundation.shape.RoundedCornerShape(
        topStart = androidx.compose.foundation.shape.CornerSize(50),
        bottomStart = androidx.compose.foundation.shape.CornerSize(50),
        topEnd = androidx.compose.foundation.shape.CornerSize(innerCorner),
        bottomEnd = androidx.compose.foundation.shape.CornerSize(innerCorner),
    ),
    pressedShape = androidx.compose.foundation.shape.RoundedCornerShape(pressedCorner),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun expressiveConnectedTrailingShapes(
    innerCorner: Dp = 8.dp,
    pressedCorner: Dp = 14.dp,
): androidx.compose.material3.ButtonShapes = androidx.compose.material3.ButtonShapes(
    shape = androidx.compose.foundation.shape.RoundedCornerShape(
        topStart = androidx.compose.foundation.shape.CornerSize(innerCorner),
        bottomStart = androidx.compose.foundation.shape.CornerSize(innerCorner),
        topEnd = androidx.compose.foundation.shape.CornerSize(50),
        bottomEnd = androidx.compose.foundation.shape.CornerSize(50),
    ),
    pressedShape = androidx.compose.foundation.shape.RoundedCornerShape(pressedCorner),
)
