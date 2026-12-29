package com.techfox.pixelinstaller.updater.presentation.add

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.core.R
import com.techfox.pixelinstaller.core.ui.theme.Spacing

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AddAppConfigSection(
    categoryText: String,
    onCategoryChange: (String) -> Unit,
    categories: List<String>,
    includePrereleases: Boolean,
    onIncludePrereleasesChange: (Boolean) -> Unit,
    customRegexText: String,
    onCustomRegexChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        Text(
            text = "App Configuration",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            SegmentedListItem(
                selected = false,
                onClick = {},
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = Spacing.XS),
                    verticalArrangement = Arrangement.spacedBy(Spacing.S),
                ) {
                    OutlinedTextField(
                        value = categoryText,
                        onValueChange = onCategoryChange,
                        label = { Text("Category (Optional)") },
                        placeholder = { Text("e.g. Tools, Games, Social") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (categories.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(Spacing.S),
                            verticalArrangement = Arrangement.spacedBy(Spacing.XS),
                        ) {
                            categories.take(5).forEach { cat ->
                                SuggestionChip(
                                    onClick = { onCategoryChange(cat) },
                                    label = { Text(cat) },
                                )
                            }
                        }
                    }
                }
            }

            SegmentedListItem(
                checked = includePrereleases,
                onCheckedChange = onIncludePrereleasesChange,
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = Spacing.XS),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.updates_dialog_prerelease),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Include alpha/beta/RC versions in update checks",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(Spacing.M))
                    Switch(
                        checked = includePrereleases,
                        onCheckedChange = onIncludePrereleasesChange,
                    )
                }
            }

            SegmentedListItem(
                selected = false,
                onClick = {},
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
            ) {
                OutlinedTextField(
                    value = customRegexText,
                    onValueChange = onCustomRegexChange,
                    label = { Text("Asset Regex Filter (Optional)") },
                    placeholder = { Text("e.g. .*-arm64-v8a.*\\.apk") },
                    leadingIcon = {
                        Icon(Icons.Rounded.FilterAlt, contentDescription = null)
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = Spacing.XS),
                )
            }
        }
    }
}
