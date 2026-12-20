package com.techfox.pixelinstaller.presentation.install.components

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.ui.theme.Spacing
import com.techfox.pixelinstaller.data.local.InstallHistoryEntity
import com.techfox.pixelinstaller.presentation.composable.EmptyStateView
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class TimelineFilter {
    All,
    Success,
    Failed,
}

private data class TimelineDayGroup(
    val dayKey: Long,
    val label: String,
    val isToday: Boolean,
    val entries: List<InstallHistoryEntity>,
)

@Composable
internal fun InstallationTimeline(
    history: List<InstallHistoryEntity>,
    onClearHistory: () -> Unit,
    onReinstall: (File) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (history.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(Spacing.XXL),
            contentAlignment = Alignment.Center,
        ) {
            EmptyStateView(
                icon = Icons.Rounded.History,
                title = stringResource(R.string.install_history_empty_title),
                subtitle = stringResource(R.string.install_history_empty_subtitle),
            )
        }
        return
    }

    val locale = LocalConfiguration.current.locales[0]
    var activeFilter by rememberSaveable { mutableStateOf(TimelineFilter.All) }

    val successCount = remember(history) { history.count { it.success } }
    val failedCount = remember(history) { history.count { !it.success } }

    val filteredHistory = remember(history, activeFilter) {
        when (activeFilter) {
            TimelineFilter.All -> history
            TimelineFilter.Success -> history.filter { it.success }
            TimelineFilter.Failed -> history.filter { !it.success }
        }
    }

    val dayGroups = remember(filteredHistory, locale) {
        groupHistoryByDay(filteredHistory, locale)
    }
    val timeFormat = remember(locale) {
        SimpleDateFormat("HH:mm", locale)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item(key = "timeline_header") {
            TimelineHeader(
                totalCount = history.size,
                successCount = successCount,
                failedCount = failedCount,
                activeFilter = activeFilter,
                onFilterChange = { activeFilter = it },
                onClearHistory = onClearHistory,
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        if (dayGroups.isEmpty()) {
            item(key = "timeline_filter_empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.install_history_empty_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            dayGroups.forEachIndexed { groupIndex, group ->
                item(key = "day_header_${group.dayKey}") {
                    if (groupIndex > 0) {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                    TimelineDayHeader(
                        label = group.label,
                        count = group.entries.size,
                        isToday = group.isToday,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                itemsIndexed(
                    items = group.entries,
                    key = { _, entry -> "timeline_${entry.id}" },
                ) { index, entry ->
                    TimelineEntryRow(
                        entry = entry,
                        timeText = timeFormat.format(Date(entry.installedAt)),
                        index = index,
                        count = group.entries.size,
                        onReinstall = onReinstall,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TimelineHeader(
    totalCount: Int,
    successCount: Int,
    failedCount: Int,
    activeFilter: TimelineFilter,
    onFilterChange: (TimelineFilter) -> Unit,
    onClearHistory: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.install_history_header),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = totalCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }

            TextButton(onClick = onClearHistory) {
                Icon(
                    imageVector = Icons.Rounded.DeleteSweep,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.install_history_clear),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        val filters = listOf(
            Triple(TimelineFilter.All, stringResource(R.string.found_filter_all), totalCount),
            Triple(TimelineFilter.Success, stringResource(R.string.status_success), successCount),
            Triple(TimelineFilter.Failed, stringResource(R.string.status_failed), failedCount),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            filters.forEachIndexed { index, (filter, label, count) ->
                ToggleButton(
                    checked = activeFilter == filter,
                    onCheckedChange = { onFilterChange(filter) },
                    shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        filters.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .semantics { role = Role.RadioButton },
                ) {
                    Text(
                        text = "$label ($count)",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineDayHeader(
    label: String,
    count: Int,
    isToday: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun groupHistoryByDay(
    entries: List<InstallHistoryEntity>,
    locale: Locale,
): List<TimelineDayGroup> {
    if (entries.isEmpty()) return emptyList()
    val now = System.currentTimeMillis()
    val dateFormat = SimpleDateFormat("EEEE, MMM d", locale)
    val grouped = LinkedHashMap<Long, MutableList<InstallHistoryEntity>>()

    val cal = Calendar.getInstance()
    entries.sortedByDescending { it.installedAt }.forEach { entry ->
        cal.timeInMillis = entry.installedAt
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val dayKey = cal.timeInMillis
        grouped.getOrPut(dayKey) { mutableListOf() }.add(entry)
    }

    return grouped.map { (dayKey, dayEntries) ->
        val isToday = DateUtils.isToday(dayKey)
        val isYesterday = DateUtils.isToday(dayKey + DateUtils.DAY_IN_MILLIS)
        val label = when {
            isToday || isYesterday -> DateUtils.getRelativeTimeSpanString(
                dayKey,
                now,
                DateUtils.DAY_IN_MILLIS,
                DateUtils.FORMAT_ABBREV_RELATIVE,
            ).toString().replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
            else -> dateFormat.format(Date(dayKey))
        }
        TimelineDayGroup(
            dayKey = dayKey,
            label = label,
            isToday = isToday,
            entries = dayEntries,
        )
    }
}
