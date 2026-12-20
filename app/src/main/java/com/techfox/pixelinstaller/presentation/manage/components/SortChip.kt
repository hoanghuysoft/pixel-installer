package com.techfox.pixelinstaller.presentation.manage.components



import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.presentation.manage.SortDirection
import com.techfox.pixelinstaller.presentation.manage.UninstallSortBy


@Composable
internal fun Modifier.combinedClickableRow(onClick: () -> Unit): Modifier =
    this.then(Modifier.clickable(onClick = onClick))

@Composable
internal fun sortLabelRes(sortBy: UninstallSortBy): Int = when (sortBy) {
    UninstallSortBy.Name -> R.string.uninstall_sort_name
    UninstallSortBy.Size -> R.string.uninstall_sort_size
    UninstallSortBy.InstalledAt -> R.string.uninstall_sort_installed
    UninstallSortBy.LastUpdated -> R.string.uninstall_sort_last_updated
    UninstallSortBy.LastUsed -> R.string.uninstall_sort_last_used
}

@Composable
internal fun SortChip(
    axis: UninstallSortBy,
    current: UninstallSortBy,
    direction: SortDirection,
    label: String,
    onClick: () -> Unit,
) {
    val selected = axis == current
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        trailingIcon = if (selected) {
            {
                Icon(
                    imageVector = if (direction == SortDirection.Asc)
                        Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
        } else null,
        colors = FilterChipDefaults.filterChipColors(),
    )
}

/**
 * Loading placeholder for the app list — six shimmer rows that mirror [AppCard]'s
 * layout (48dp icon + two text lines) so the swap to real content doesn't jump.
 */
