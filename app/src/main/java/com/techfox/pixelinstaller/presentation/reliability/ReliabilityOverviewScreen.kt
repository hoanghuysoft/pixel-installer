package com.techfox.pixelinstaller.presentation.reliability

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.ui.component.ButtonMode
import com.techfox.pixelinstaller.core.ui.component.EmptyStateView
import com.techfox.pixelinstaller.core.ui.component.ExpressiveButton
import com.techfox.pixelinstaller.core.ui.component.ExpressiveIconButton
import com.techfox.pixelinstaller.core.ui.component.PrimaryTextTabs
import com.techfox.pixelinstaller.presentation.composable.UniversalSearchBar
import com.techfox.pixelinstaller.presentation.reliability.components.CrashAppIcon
import com.techfox.pixelinstaller.presentation.reliability.components.CrashFilterSheet
import com.techfox.pixelinstaller.presentation.reliability.components.ReliabilityLoadingList
import com.techfox.pixelinstaller.presentation.reliability.components.SystemAppBadge
import com.techfox.pixelinstaller.presentation.reliability.model.AppCrashGroup
import com.techfox.pixelinstaller.presentation.reliability.model.CrashType
import com.techfox.pixelinstaller.presentation.reliability.util.CrashTimeFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ReliabilityOverviewScreen(
    uiState: ReliabilityUiState,
    selectedPackage: String?,
    onQueryChange: (String) -> Unit,
    onTypeSelected: (CrashType?) -> Unit,
    onDateSelected: (Long?) -> Unit,
    onSystemOnlyChanged: (Boolean) -> Unit,
    onClearFilters: () -> Unit,
    onRefresh: () -> Unit,
    onOpenPermissions: () -> Unit,
    onAppClick: (AppCrashGroup) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val pullRefreshState = rememberPullToRefreshState()

    LaunchedEffect(searchActive) {
        if (searchActive) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    val tabTypes = remember { listOf(null, CrashType.JAVA, CrashType.NATIVE, CrashType.ANR) }
    val tabTitles = listOf(
        "${stringResource(R.string.reliability_tab_all)} (${uiState.totalCrashCount})",
        "${stringResource(R.string.reliability_tab_java)} (${uiState.javaCount})",
        "${stringResource(R.string.reliability_tab_native)} (${uiState.nativeCount})",
        "${stringResource(R.string.reliability_tab_anr)} (${uiState.anrCount})",
    )
    val selectedTabIndex = tabTypes.indexOf(uiState.filters.type).coerceAtLeast(0)
    val missingPerms = uiState.grantedPermissionCount < uiState.totalPermissionCount

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(stringResource(R.string.reliability_title)) },
                    actions = {
                        ExpressiveIconButton(
                            onClick = {
                                if (searchActive && uiState.filters.query.isNotEmpty()) {
                                    onQueryChange("")
                                }
                                searchActive = !searchActive
                            },
                            icon = if (searchActive) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.reliability_search_hint),
                            containerColor = Color.Transparent,
                        )
                        ExpressiveIconButton(
                            onClick = { showFilterSheet = true },
                            icon = Icons.Rounded.FilterList,
                            contentDescription = stringResource(R.string.reliability_filter_title),
                            containerColor = if (uiState.filters.isActive) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                Color.Transparent
                            },
                            contentColor = if (uiState.filters.isActive) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                        BadgedBox(
                            badge = {
                                if (missingPerms) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(end = 6.dp, top = 6.dp),
                                    )
                                }
                            },
                        ) {
                            ExpressiveIconButton(
                                onClick = onOpenPermissions,
                                icon = if (missingPerms) Icons.Rounded.Security else Icons.Rounded.Shield,
                                contentDescription = stringResource(R.string.reliability_open_permissions),
                                containerColor = Color.Transparent,
                                contentColor = if (missingPerms) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    },
                    scrollBehavior = scrollBehavior,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        scrolledContainerColor = MaterialTheme.colorScheme.background,
                    ),
                )
                UniversalSearchBar(
                    query = uiState.filters.query,
                    onQueryChange = onQueryChange,
                    active = searchActive,
                    onActiveChange = { searchActive = it },
                    placeholder = stringResource(R.string.reliability_search_hint),
                    focusRequester = focusRequester,
                )
            }
        },
    ) { innerPadding ->
        PrimaryTextTabs(
            titles = tabTitles,
            selectedTabIndex = selectedTabIndex,
            onTabSelected = { idx -> onTypeSelected(tabTypes[idx]) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) { page ->
            val pageType = tabTypes[page]
            val pageGroups = uiState.groupsByType[pageType] ?: emptyList()
            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = onRefresh,
                state = pullRefreshState,
                indicator = {
                    PullToRefreshDefaults.LoadingIndicator(
                        state = pullRefreshState,
                        isRefreshing = uiState.isRefreshing,
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    uiState.isLoading -> ReliabilityLoadingList()
                    uiState.error != null -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            EmptyStateView(
                                icon = if (uiState.isPermissionError) Icons.Rounded.Security else Icons.Rounded.HealthAndSafety,
                                title = stringResource(R.string.reliability_empty_title),
                                subtitle = uiState.error,
                                illustrationRes = null,
                                actionLabel = if (uiState.isPermissionError) {
                                    stringResource(R.string.reliability_open_permissions)
                                } else {
                                    stringResource(R.string.reliability_retry)
                                },
                                onAction = if (uiState.isPermissionError) onOpenPermissions else onRefresh,
                            )
                            if (uiState.isPermissionError) {
                                Spacer(Modifier.size(12.dp))
                                ExpressiveButton(
                                    onClick = onRefresh,
                                    text = stringResource(R.string.reliability_retry),
                                    mode = ButtonMode.Outline,
                                )
                            }
                        }
                    }
                    pageGroups.isEmpty() -> {
                        val hasActiveFilters = uiState.filters.dateStart != null ||
                            uiState.filters.systemOnly ||
                            uiState.filters.query.isNotBlank() ||
                            pageType != null
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            EmptyStateView(
                                icon = if (hasActiveFilters) Icons.Rounded.SearchOff else Icons.Rounded.HealthAndSafety,
                                title = stringResource(
                                    if (hasActiveFilters) R.string.reliability_empty_filtered_title
                                    else R.string.reliability_empty_title,
                                ),
                                subtitle = stringResource(
                                    if (hasActiveFilters) R.string.reliability_empty_filtered_body
                                    else R.string.reliability_empty_body,
                                ),
                                illustrationRes = if (hasActiveFilters) null else com.techfox.pixelinstaller.core.R.drawable.ic_empty_not_found,
                                actionLabel = if (hasActiveFilters) {
                                    stringResource(R.string.reliability_filter_clear_all)
                                } else {
                                    stringResource(R.string.reliability_open_permissions)
                                },
                                onAction = if (hasActiveFilters) onClearFilters else onOpenPermissions,
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                        ) {
                            itemsIndexed(
                                items = pageGroups,
                                key = { _, group -> "${pageType?.name ?: "ALL"}_${group.packageName}" },
                            ) { index, group ->
                                AppCrashGroupRow(
                                    group = group,
                                    index = index,
                                    count = pageGroups.size,
                                    selected = group.packageName == selectedPackage,
                                    onClick = { onAppClick(group) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        CrashFilterSheet(
            filters = uiState.filters,
            onDateSelected = onDateSelected,
            onSystemOnlyChanged = onSystemOnlyChanged,
            onClearFilters = onClearFilters,
            onDismiss = { showFilterSheet = false },
        )
    }
}

@Composable
private fun AppCrashGroupRow(
    group: AppCrashGroup,
    index: Int,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    SegmentedListItem(
        selected = selected,
        onClick = onClick,
        colors = ListItemDefaults.colors(containerColor = containerColor),
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CrashAppIcon(
                packageName = group.packageName,
                contentDescription = group.appName,
                size = 44.dp,
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = group.appName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (group.isSystemApp) {
                        SystemAppBadge()
                    }
                }
                Text(
                    text = group.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val countText = if (group.count == 1) {
                    stringResource(R.string.reliability_crash_count_one, group.count)
                } else {
                    stringResource(R.string.reliability_crash_count, group.count)
                }
                Text(
                    text = "$countText · ${CrashTimeFormatter.relative(group.lastCrashTime)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
