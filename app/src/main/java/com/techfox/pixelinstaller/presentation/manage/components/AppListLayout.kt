package com.techfox.pixelinstaller.presentation.manage.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.domain.model.InstalledApp
import com.techfox.pixelinstaller.presentation.manage.GroupBy
import com.techfox.pixelinstaller.presentation.manage.UninstallSortBy
import com.techfox.pixelinstaller.presentation.manage.resolveInstallerInfo
import com.techfox.pixelinstaller.presentation.pro.components.TrialExpiredBanner

@OptIn(
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
internal fun AppListLayout(
    filteredApps: List<InstalledApp>,
    isSelectionMode: Boolean,
    selectedPackages: Set<String>,
    blockedPackages: Set<String>,
    groupBy: GroupBy,
    sortBy: UninstallSortBy = UninstallSortBy.Name,
    isRefreshing: Boolean,
    listState: LazyListState,
    onRefresh: () -> Unit,
    onShowActions: (InstalledApp) -> Unit,
    onToggleSelection: (String) -> Unit,
    modifier: Modifier = Modifier,
    activePackageName: String? = null,
) {
    val sideloadLabel = stringResource(R.string.manage_group_other)
    val groupedApps = remember(filteredApps, groupBy, sideloadLabel) {
        if (groupBy == GroupBy.Installer) {
            filteredApps.groupBy { app ->
                resolveInstallerInfo(app.installerPackage, app.packageName)
                    ?.displayName ?: sideloadLabel
            }.toSortedMap()
        } else {
            emptyMap()
        }
    }
    val pullRefreshState = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = pullRefreshState,
        indicator = {
            PullToRefreshDefaults.LoadingIndicator(
                state = pullRefreshState,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        },
        modifier = modifier,
    ) {
        LazyColumn(
            state = listState,
            // Extra bottom space so the FAB doesn't overlap the last card's
            // Uninstall button — 56dp FAB + 16dp inset + breathing room.
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            item(key = "trial_expired_banner") {
                TrialExpiredBanner()
            }
            if (groupBy == GroupBy.Installer) {
                groupedApps.entries.forEachIndexed { groupIndex, (groupName, apps) ->
                    if (groupIndex > 0) {
                        item(key = "spacer:$groupName") {
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                    stickyHeader(key = "h:$groupName") {
                        GroupHeader(
                            title = groupName,
                            count = apps.size,
                        )
                    }
                    itemsIndexed(
                        items = apps,
                        key = { _, app -> app.packageName },
                    ) { index, app ->
                        AppCard(
                            app = app,
                            isSelectionMode = isSelectionMode,
                            isSelected = app.packageName in selectedPackages,
                            isBlocked = app.packageName in blockedPackages,
                            isActiveDetail = activePackageName != null && app.packageName == activePackageName,
                            onShowActions = { onShowActions(app) },
                            onLongClick = { onToggleSelection(app.packageName) },
                            onToggleSelect = { onToggleSelection(app.packageName) },
                            modifier = Modifier.animateItem(),
                            sortBy = sortBy,
                            index = index,
                            count = apps.size,
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = filteredApps,
                    key = { _, app -> app.packageName },
                ) { index, app ->
                    AppCard(
                        app = app,
                        isSelectionMode = isSelectionMode,
                        isSelected = app.packageName in selectedPackages,
                        isBlocked = app.packageName in blockedPackages,
                        isActiveDetail = activePackageName != null && app.packageName == activePackageName,
                        onShowActions = { onShowActions(app) },
                        onLongClick = { onToggleSelection(app.packageName) },
                        onToggleSelect = { onToggleSelection(app.packageName) },
                        modifier = Modifier.animateItem(),
                        sortBy = sortBy,
                        index = index,
                        count = filteredApps.size,
                    )
                }
            }
            item {
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
