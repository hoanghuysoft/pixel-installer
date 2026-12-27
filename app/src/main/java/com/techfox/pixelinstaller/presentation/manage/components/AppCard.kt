package com.techfox.pixelinstaller.presentation.manage.components



import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.domain.model.InstalledApp
import com.techfox.pixelinstaller.presentation.manage.UninstallSortBy
import com.techfox.pixelinstaller.util.AppIconData


@Composable
internal fun AppCard(
    app: InstalledApp,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    isBlocked: Boolean,
    onShowActions: () -> Unit,
    onLongClick: () -> Unit,
    onToggleSelect: () -> Unit,
    modifier: Modifier = Modifier,
    isActiveDetail: Boolean = false,
    sortBy: UninstallSortBy = UninstallSortBy.Name,
    index: Int = 0,
    count: Int = 1,
) {
    val context = LocalContext.current
    val selectedState = isSelected || isActiveDetail

    SegmentedListItem(
        selected = selectedState,
        onClick = {
            if (isSelectionMode) onToggleSelect() else onShowActions()
        },
        onLongClick = onLongClick,
        modifier = modifier
            .fillMaxWidth()
            .let { if (count == 1 && !selectedState) it.clip(RoundedCornerShape(20.dp)) else it },
        colors = ListItemDefaults.segmentedColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            selectedContainerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            },
        ),
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Selection indicator
            if (isSelectionMode) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckCircle
                        else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }

            val imageRequest = remember(app.packageName) {
                ImageRequest.Builder(context)
                    .data(AppIconData(app.packageName))
                    .build()
            }
            val fallbackPainter = rememberVectorPainter(Icons.Rounded.Android)
            AsyncImage(
                model = imageRequest,
                contentDescription = app.appName,
                placeholder = fallbackPainter,
                error = fallbackPainter,
                modifier = Modifier
                    .size(44.dp)
                    .clip(MaterialTheme.shapes.medium),
            )

            // App info
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    // Error colours, unlike the neutral System/Split badges: this one means
                    // "installing this is blocked", which is a state the user chose and should
                    // be able to spot without opening the row.
                    if (isBlocked) {
                        Text(
                            text = stringResource(R.string.manage_blocked_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .background(MaterialTheme.colorScheme.errorContainer)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    if (app.isSystemApp) {
                        Text(
                            text = stringResource(R.string.uninstall_system_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .background(MaterialTheme.colorScheme.tertiaryContainer)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    if (app.hasSplits) {
                        Text(
                            text = stringResource(R.string.manage_split_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    if (!app.enabled) {
                        // Reuse the error palette so disabled apps stand out the same way
                        // as the destructive Uninstall icon does at the row's trailing edge.
                        Text(
                            text = stringResource(R.string.manage_disabled_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .background(MaterialTheme.colorScheme.errorContainer)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // Single smart metadata line: version + the most relevant date for the current sort.
                val dateResAndValue: Pair<Int, String>? = when (sortBy) {
                    UninstallSortBy.LastUsed -> if (app.lastUsedAt > 0) {
                        val rel = remember(app.lastUsedAt) {
                            DateUtils.getRelativeTimeSpanString(
                                app.lastUsedAt,
                                System.currentTimeMillis(),
                                DateUtils.MINUTE_IN_MILLIS,
                                DateUtils.FORMAT_ABBREV_RELATIVE,
                            ).toString()
                        }
                        R.string.uninstall_row_used to rel
                    } else null
                    UninstallSortBy.InstalledAt -> if (app.installedAt > 0) {
                        val date = remember(app.installedAt) {
                            DateUtils.formatDateTime(
                                context,
                                app.installedAt,
                                DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH,
                            )
                        }
                        R.string.uninstall_row_installed to date
                    } else null
                    else -> when {
                        app.lastUpdatedAt > 0 && app.lastUpdatedAt != app.installedAt -> {
                            val date = remember(app.lastUpdatedAt) {
                                DateUtils.formatDateTime(
                                    context,
                                    app.lastUpdatedAt,
                                    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH,
                                )
                            }
                            R.string.uninstall_row_updated to date
                        }
                        app.installedAt > 0 -> {
                            val date = remember(app.installedAt) {
                                DateUtils.formatDateTime(
                                    context,
                                    app.installedAt,
                                    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH,
                                )
                            }
                            R.string.uninstall_row_installed to date
                        }
                        else -> null
                    }
                }
                val dateLabel = dateResAndValue?.let { (resId, value) -> stringResource(resId, value) }
                val metaLine = remember(app.versionName, dateLabel) {
                    buildList {
                        if (app.versionName.isNotBlank()) add("v${app.versionName}")
                        if (!dateLabel.isNullOrBlank()) add(dateLabel)
                    }.joinToString(" · ")
                }
                if (metaLine.isNotEmpty()) {
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            val shownSizeBytes = app.displaySizeBytes
            if (shownSizeBytes > 0) {
                val sizeLabel = remember(shownSizeBytes) {
                    Formatter.formatShortFileSize(context, shownSizeBytes)
                }
                Text(
                    text = sizeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }

        }
    }
}

// ── System-app dialog ────────────────────────────────────────────────────────

