@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.techfox.pixelinstaller.presentation.manage.sheets

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.ui.component.GlobalBottomSheet
import com.techfox.pixelinstaller.presentation.manage.AppFilter
import com.techfox.pixelinstaller.presentation.manage.GroupBy
import com.techfox.pixelinstaller.presentation.manage.SortDirection
import com.techfox.pixelinstaller.presentation.manage.TechFilter
import com.techfox.pixelinstaller.presentation.manage.UninstallSortBy
import com.techfox.pixelinstaller.presentation.manage.UnusedFilter

@Composable
internal fun FilterSheet(
    sortBy: UninstallSortBy,
    direction: SortDirection,
    groupBy: GroupBy,
    appFilter: Set<AppFilter>,
    unusedFilter: UnusedFilter,
    techFilters: Set<TechFilter>,
    usageGranted: Boolean,
    onSortChange: (UninstallSortBy) -> Unit,
    onGroupByChange: (GroupBy) -> Unit,
    onUnusedFilterChange: (UnusedFilter) -> Unit,
    onToggleTechFilter: (TechFilter) -> Unit,
    onRequestUsageAccess: () -> Unit,
    onResetFilters: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val resource = LocalResources.current

    val isDefaultState = sortBy == UninstallSortBy.Name &&
        direction == SortDirection.Asc &&
        groupBy == GroupBy.None &&
        appFilter == setOf(AppFilter.User) &&
        unusedFilter == UnusedFilter.Off &&
        techFilters.isEmpty()

    GlobalBottomSheet(
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.uninstall_filter_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onResetFilters, enabled = !isDefaultState) {
                    Text(stringResource(R.string.uninstall_filter_reset))
                }
            }
            Spacer(Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.uninstall_filter_sort_section),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(8.dp))
            val sortOptions = listOf(
                UninstallSortBy.Name to stringResource(R.string.uninstall_sort_name),
                UninstallSortBy.Size to stringResource(R.string.uninstall_sort_size),
                UninstallSortBy.InstalledAt to stringResource(R.string.uninstall_sort_installed),
                UninstallSortBy.LastUpdated to stringResource(R.string.uninstall_sort_last_updated),
                UninstallSortBy.LastUsed to stringResource(R.string.uninstall_sort_last_used),
            )
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                sortOptions.forEachIndexed { index, (option, label) ->
                    val isSelected = sortBy == option
                    val arrow = if (isSelected) {
                        if (direction == SortDirection.Asc) " ↑" else " ↓"
                    } else ""
                    ToggleButton(
                        checked = isSelected,
                        onCheckedChange = {
                            if (option == UninstallSortBy.LastUsed && !usageGranted) {
                                Toast.makeText(
                                    context,
                                    resource.getString(R.string.uninstall_sort_usage_toast),
                                    Toast.LENGTH_LONG,
                                ).show()
                                onRequestUsageAccess()
                            } else {
                                onSortChange(option)
                            }
                        },
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            sortOptions.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        modifier = Modifier.semantics { role = Role.RadioButton },
                    ) {
                        Text(text = "$label$arrow", maxLines = 1)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.manage_filter_unused_section),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(8.dp))
            val unusedOptions = UnusedFilter.entries
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                unusedOptions.forEachIndexed { index, option ->
                    ToggleButton(
                        checked = unusedFilter == option,
                        onCheckedChange = {
                            if (option != UnusedFilter.Off && !usageGranted) {
                                Toast.makeText(
                                    context,
                                    resource.getString(R.string.uninstall_sort_usage_toast),
                                    Toast.LENGTH_LONG,
                                ).show()
                                onRequestUsageAccess()
                            } else {
                                onUnusedFilterChange(option)
                            }
                        },
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            unusedOptions.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        modifier = Modifier.semantics { role = Role.RadioButton },
                    ) {
                        Text(text = unusedFilterLabel(option), maxLines = 1)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.manage_filter_tech_section),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(8.dp))
            val techOptions = TechFilter.entries
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                techOptions.forEachIndexed { index, filter ->
                    ToggleButton(
                        checked = filter in techFilters,
                        onCheckedChange = { onToggleTechFilter(filter) },
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            techOptions.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                    ) {
                        Text(text = techFilterLabel(filter), maxLines = 1)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onGroupByChange(if (groupBy == GroupBy.Installer) GroupBy.None else GroupBy.Installer)
                    }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.manage_group_label),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = groupBy == GroupBy.Installer,
                    onCheckedChange = {
                        onGroupByChange(if (it) GroupBy.Installer else GroupBy.None)
                    },
                )
            }
        }
    }
}

@Composable
private fun unusedFilterLabel(option: UnusedFilter): String = when (option) {
    UnusedFilter.Off -> stringResource(R.string.manage_unused_off)
    UnusedFilter.Days30 -> stringResource(R.string.manage_unused_days, 30)
    UnusedFilter.Days60 -> stringResource(R.string.manage_unused_days, 60)
    UnusedFilter.Days90 -> stringResource(R.string.manage_unused_days, 90)
}

@Composable
private fun techFilterLabel(filter: TechFilter): String = when (filter) {
    TechFilter.SplitApk -> stringResource(R.string.manage_tech_split)
    TechFilter.Sideloaded -> stringResource(R.string.manage_tech_sideloaded)
    TechFilter.OldTargetSdk -> stringResource(R.string.manage_tech_old_sdk)
    TechFilter.Bit32Only -> stringResource(R.string.manage_tech_32bit)
}
