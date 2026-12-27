package com.techfox.pixelinstaller.presentation.manage.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.domain.model.InstalledApp
import com.techfox.pixelinstaller.presentation.composable.EmptyStateView
import com.techfox.pixelinstaller.presentation.composable.UniversalSearchBar
import com.techfox.pixelinstaller.presentation.manage.AppFilter
import com.techfox.pixelinstaller.presentation.manage.GroupBy
import com.techfox.pixelinstaller.presentation.manage.ManageUiState
import com.techfox.pixelinstaller.presentation.manage.UninstallSortBy
import com.techfox.pixelinstaller.presentation.manage.UnusedFilter
import com.techfox.pixelinstaller.presentation.manage.appFilterLabel

@Composable
internal fun ManageScreenContent(
    modifier: Modifier = Modifier,
    uiState: ManageUiState,
    searchActive: Boolean,
    searchFocusRequester: FocusRequester,
    blockedPackages: Set<String>,
    listState: LazyListState,
    onSearchQueryChanged: (String) -> Unit,
    onToggleSearchActive: (Boolean) -> Unit,
    onToggleAppFilter: (AppFilter) -> Unit,
    onRefreshUsageAccess: () -> Unit,
    onRequestUsageAccess: () -> Unit = {},
    onResetFilters: () -> Unit,
    onRefresh: () -> Unit,
    onShowActions: (InstalledApp) -> Unit,
    onToggleSelection: (String) -> Unit,
    onSelectAllFiltered: () -> Unit = {},
    onOpenFilter: () -> Unit = {},
    activePackageName: String? = null,
) {
    Column(
        modifier = modifier.fillMaxSize()
    ) {
        if (!uiState.isSelectionMode) {
            val hasActiveFilters = uiState.sortBy != UninstallSortBy.Name ||
                uiState.sortDirection != com.techfox.pixelinstaller.presentation.manage.SortDirection.Asc ||
                uiState.groupBy != GroupBy.None ||
                uiState.unusedFilter != UnusedFilter.Off ||
                uiState.techFilters.isNotEmpty()
            StatsBanner(
                apps = uiState.filteredApps,
                sortBy = uiState.sortBy,
                direction = uiState.sortDirection,
                hasActiveFilters = hasActiveFilters,
                onOpenFilter = onOpenFilter,
            )
        }

        UniversalSearchBar(
            query = uiState.searchQuery,
            onQueryChange = onSearchQueryChanged,
            active = !uiState.isSelectionMode && searchActive,
            onActiveChange = onToggleSearchActive,
            placeholder = stringResource(R.string.uninstall_search_hint),
            focusRequester = searchFocusRequester,
        )

        if (!uiState.isSelectionMode) {
            val entries = AppFilter.entries
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                entries.forEachIndexed { index, filter ->
                    val selected = filter in uiState.appFilter
                    val (checkedIcon, uncheckedIcon) = when (filter) {
                        AppFilter.User -> Icons.Filled.Person to Icons.Outlined.Person
                        AppFilter.System -> Icons.Filled.Android to Icons.Outlined.Android
                        AppFilter.Disabled -> Icons.Filled.VisibilityOff to Icons.Outlined.VisibilityOff
                        AppFilter.Blocked -> Icons.Filled.Block to Icons.Outlined.Block
                    }
                    ToggleButton(
                        checked = selected,
                        onCheckedChange = { onToggleAppFilter(filter) },
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                    ) {
                        Icon(
                            imageVector = if (selected) checkedIcon else uncheckedIcon,
                            contentDescription = null,
                            modifier = Modifier.size(ToggleButtonDefaults.IconSize),
                        )
                        Spacer(Modifier.size(ToggleButtonDefaults.IconSpacing))
                        Text(
                            text = stringResource(appFilterLabel(filter)),
                            maxLines = 1,
                        )
                    }
                }
            }

            if (!uiState.usageAccessGranted && !uiState.isLoading) {
                Surface(
                    onClick = onRequestUsageAccess,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.manage_usage_full_size_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onRequestUsageAccess) {
                            Text(stringResource(R.string.manage_usage_grant_action))
                        }
                    }
                }
            }

            UnusedCleanupBanner(
                apps = uiState.filteredApps,
                unusedFilter = uiState.unusedFilter,
                onSelectAllUnused = onSelectAllFiltered,
            )
        }

        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) onRefreshUsageAccess()
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        when {
            uiState.isLoading -> ManageSkeleton()
            uiState.filteredApps.isEmpty() -> {
                val filtersActive = uiState.searchQuery.isNotBlank() ||
                    uiState.appFilter != setOf(AppFilter.User) ||
                    uiState.sortBy != UninstallSortBy.Name ||
                    uiState.groupBy != GroupBy.None ||
                    uiState.unusedFilter != UnusedFilter.Off ||
                    uiState.techFilters.isNotEmpty()
                EmptyStateView(
                    icon = Icons.Rounded.SearchOff,
                    title = stringResource(R.string.uninstall_no_apps_found),
                    subtitle = if (uiState.searchQuery.isNotBlank())
                        stringResource(R.string.uninstall_no_match, uiState.searchQuery)
                    else stringResource(R.string.uninstall_no_user_apps),
                    actionLabel = if (filtersActive) stringResource(R.string.uninstall_clear_filters) else null,
                    onAction = if (filtersActive) {
                        {
                            onSearchQueryChanged("")
                            onResetFilters()
                        }
                    } else null,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp)
                )
            }
            else -> {
                LaunchedEffect(
                    uiState.sortBy,
                    uiState.sortDirection,
                    uiState.searchQuery,
                    uiState.appFilter,
                ) {
                    if (listState.firstVisibleItemIndex != 0 ||
                        listState.firstVisibleItemScrollOffset != 0
                    ) {
                        listState.scrollToItem(0)
                    }
                }
                AppListLayout(
                    filteredApps = uiState.filteredApps,
                    isSelectionMode = uiState.isSelectionMode,
                    selectedPackages = uiState.selectedPackages,
                    blockedPackages = blockedPackages,
                    groupBy = uiState.groupBy,
                    sortBy = uiState.sortBy,
                    isRefreshing = uiState.isRefreshing,
                    listState = listState,
                    onRefresh = onRefresh,
                    onShowActions = onShowActions,
                    onToggleSelection = onToggleSelection,
                    activePackageName = activePackageName,
                )
            }
        }
    }
}
