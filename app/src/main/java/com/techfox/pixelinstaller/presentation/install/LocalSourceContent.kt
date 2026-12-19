package com.techfox.pixelinstaller.presentation.install

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.R

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LocalSourceContent(
    isParsing: Boolean,
    onSkipParse: (() -> Unit)?,
    onFindAutomatic: () -> Unit,
    onBrowsePackages: () -> Unit,
    onBrowseAll: () -> Unit,
) {
    val actions = listOf(
        Triple(
            Icons.Rounded.Search,
            stringResource(R.string.source_action_find_automatic),
            stringResource(R.string.source_action_find_automatic_sub) to onFindAutomatic,
        ),
        Triple(
            Icons.Rounded.FolderZip,
            stringResource(R.string.source_action_browse_packages),
            stringResource(R.string.source_action_browse_packages_sub) to onBrowsePackages,
        ),
        Triple(
            Icons.Rounded.FolderOpen,
            stringResource(R.string.source_action_browse_all),
            stringResource(R.string.source_action_browse_all_sub) to onBrowseAll,
        ),
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.source_local_header),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (isParsing) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Text(
                        text = stringResource(R.string.file_picker_parsing),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (onSkipParse != null) {
                    androidx.compose.material3.TextButton(onClick = onSkipParse) {
                        Text(stringResource(R.string.dialog_menu_skip_analysis, "Skip & Install"))
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            actions.forEachIndexed { index, (icon, title, subtitleAndAction) ->
                LocalSourceAction(
                    icon = icon,
                    title = title,
                    subtitle = subtitleAndAction.first,
                    enabled = !isParsing,
                    index = index,
                    count = actions.size,
                    onClick = subtitleAndAction.second,
                )
            }
        }
    }
}

/**
 * List-style action row backed by [SegmentedListItem]: leading icon · title over subtitle · chevron.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LocalSourceAction(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    index: Int,
    count: Int,
    onClick: () -> Unit,
) {
    SegmentedListItem(
        selected = false,
        onClick = onClick,
        enabled = enabled,
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.size(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
