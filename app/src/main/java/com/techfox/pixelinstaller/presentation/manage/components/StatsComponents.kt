package com.techfox.pixelinstaller.presentation.manage.components



import android.content.Context
import android.text.format.Formatter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.domain.model.InstalledApp
import com.techfox.pixelinstaller.presentation.manage.SortDirection
import com.techfox.pixelinstaller.presentation.manage.UninstallSortBy
import com.techfox.pixelinstaller.presentation.manage.UsageBucket


@Composable
internal fun RowScope.StorageChip(
    label: String,
    value: String,
    weight: Float,
) {
    Column(
        modifier = Modifier
            .weight(weight)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * Compact summary for the active filter set: count · total size · disabled count, plus the
 * current sort indicator pinned to the trailing edge. Reads `apps` directly so the banner
 * updates instantly when chips toggle.
 */
@Composable
internal fun StatsBanner(
    apps: List<InstalledApp>,
    sortBy: UninstallSortBy,
    direction: SortDirection,
    hasActiveFilters: Boolean = false,
    onOpenFilter: () -> Unit = {},
) {
    val context = LocalContext.current
    val totalBytes = remember(apps) { apps.sumOf { it.displaySizeBytes } }
    val disabled = remember(apps) { apps.count { !it.enabled } }
    val filterTint = if (hasActiveFilters) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.manage_stats_apps, apps.size),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = "·", color = MaterialTheme.colorScheme.outline)
        Text(
            text = Formatter.formatShortFileSize(context, totalBytes),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (disabled > 0) {
            Text(text = "·", color = MaterialTheme.colorScheme.outline)
            Text(
                text = stringResource(R.string.manage_stats_disabled, disabled),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.weight(1f))
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onOpenFilter)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(
                    R.string.uninstall_current_sort_summary,
                    stringResource(sortLabelRes(sortBy)),
                    if (direction == SortDirection.Asc) "↑" else "↓",
                ),
                style = MaterialTheme.typography.labelSmall,
                color = filterTint,
            )
            Icon(
                imageVector = Icons.Rounded.FilterList,
                contentDescription = stringResource(R.string.uninstall_filter_cd),
                tint = filterTint,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
internal fun GroupHeader(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

/**
 * 7-bar daily usage chart. Bars are drawn relative to the largest bucket so a single
 * heavy day doesn't squash the rest into invisibility. Today is rightmost; bar opacity
 * dims for zero-time days so they read as "no usage" rather than "missing data".
 */
@Composable
internal fun UsageChart(
    buckets: List<UsageBucket>,
    totalMillis: Long,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val maxBucket = remember(buckets) { (buckets.maxOfOrNull { it.foregroundMillis } ?: 0L).coerceAtLeast(1L) }
    val barColor = MaterialTheme.colorScheme.primary
    val emptyColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    Column(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.manage_usage_title),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(
                    R.string.manage_usage_total,
                    formatDuration(context, totalMillis),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
        ) {
            val barCount = buckets.size.coerceAtLeast(1)
            // Total horizontal padding between bars: barCount-1 gaps × 4dp. Remaining
            // space is split evenly so the chart adapts to any sheet width.
            val gapPx = 4.dp.toPx()
            val totalGap = gapPx * (barCount - 1)
            val barWidth = (size.width - totalGap) / barCount
            buckets.forEachIndexed { i, bucket ->
                val ratio = bucket.foregroundMillis.toFloat() / maxBucket
                val barHeight = size.height * ratio
                val x = i * (barWidth + gapPx)
                val y = size.height - barHeight
                drawRoundRect(
                    color = if (bucket.foregroundMillis == 0L) emptyColor else barColor,
                    topLeft = Offset(x, y),
                    size = Size(
                        width = barWidth,
                        height = barHeight.coerceAtLeast(2f),
                    ),
                    cornerRadius = CornerRadius(barWidth / 4f),
                )
            }
        }
    }
}

internal fun formatDuration(context: Context, millis: Long): String {
    val totalSec = millis / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m"
        else -> "<1m"
    }
}
