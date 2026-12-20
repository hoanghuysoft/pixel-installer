@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.techfox.pixelinstaller.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow

/**
 * Item descriptor for [ExpressiveButtonGroup] and [ExpressiveSegmentedTabs].
 */
data class ExpressiveButtonGroupItem(
    val label: String,
    val icon: ImageVector? = null,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * Global Material 3 Expressive [ButtonGroup] with automatic overflow menu indicator.
 * Items that don't fit horizontally automatically collapse into the trailing overflow menu.
 */
@Composable
fun ExpressiveButtonGroup(
    items: List<ExpressiveButtonGroupItem>,
    modifier: Modifier = Modifier,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
) {
    if (items.isEmpty()) return
    // Wrap in Box so minWidth is relaxed to 0: M3 1.5.0 ButtonGroupMeasurePolicy crashes with
    // IllegalArgumentException (maxWidth < minWidth) when given a fillMaxWidth() constraint.
    Box(
        modifier = modifier,
        contentAlignment = Alignment.CenterStart,
    ) {
        ButtonGroup(
            overflowIndicator = { menuState ->
                ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
            },
            verticalAlignment = verticalAlignment,
        ) {
            items.forEach { item ->
                clickableItem(
                    onClick = item.onClick,
                    label = item.label,
                    enabled = item.enabled,
                    icon = item.icon?.let { iconVector ->
                        {
                            Icon(
                                imageVector = iconVector,
                                contentDescription = item.label,
                            )
                        }
                    },
                )
            }
        }
    }
}

/**
 * Equal-width connected [ToggleButton] group for compact single-choice switchers
 * (e.g. Overview / Settings inside bottom sheets).
 */
@Composable
fun ExpressiveSegmentedTabs(
    items: List<ExpressiveButtonGroupItem>,
    selectedIndex: Int,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, item ->
            val selected = index == selectedIndex
            ToggleButton(
                checked = selected,
                onCheckedChange = { if (!selected) item.onClick() },
                enabled = item.enabled,
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    items.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                modifier = Modifier
                    .weight(1f)
                    .semantics { role = Role.RadioButton },
            ) {
                if (item.icon != null) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        modifier = Modifier.size(ToggleButtonDefaults.IconSize),
                    )
                    Spacer(Modifier.size(ToggleButtonDefaults.IconSpacing))
                }
                Text(
                    text = item.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
