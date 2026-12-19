package com.techfox.pixelinstaller.updater.presentation.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.core.R
import com.techfox.pixelinstaller.core.ui.component.PrimaryTextTabRow
import com.techfox.pixelinstaller.core.ui.theme.Spacing
import com.techfox.pixelinstaller.updater.presentation.UpdatesUiState

@Composable
fun UpdatesFilterBar(
    uiState: UpdatesUiState,
    onCategorySelected: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (uiState.trackedApps.isNotEmpty()) {
            val allLabel = stringResource(R.string.updates_filter_all)
            val installedLabel = stringResource(R.string.updates_filter_installed)
            val updatesLabel = stringResource(R.string.updates_filter_updates)

            // Tabs mirror the old filter chips one-to-one: All / Installed /
            // Updates, plus any custom categories the user created. The tab and
            // the filter share one source of truth (selectedCategory), so a
            // custom category always maps to exactly one tab.
            val titles = remember(allLabel, installedLabel, updatesLabel, uiState.installedCount, uiState.updateCount, uiState.categories) {
                buildList {
                    add(allLabel)
                    add(if (uiState.installedCount > 0) "$installedLabel (${uiState.installedCount})" else installedLabel)
                    add(if (uiState.updateCount > 0) "$updatesLabel (${uiState.updateCount})" else updatesLabel)
                    addAll(uiState.categories)
                }
            }
            val values = remember(uiState.categories) {
                buildList<String?> {
                    add(null)
                    add(UpdatesUiState.CATEGORY_INSTALLED)
                    add(UpdatesUiState.CATEGORY_UPDATES)
                    addAll(uiState.categories)
                }
            }
            val selectedTabIndex = values.indexOf(uiState.selectedCategory).takeIf { it >= 0 } ?: 0

            PrimaryTextTabRow(
                titles = titles,
                selectedTabIndex = selectedTabIndex,
                onTabSelected = { index ->
                    val value = values.getOrNull(index)
                    // Tapping the active tab toggles back to All, like the old chips.
                    onCategorySelected(if (value == uiState.selectedCategory) null else value)
                },
                modifier = Modifier.padding(horizontal = Spacing.L),
            )
        }

        if (uiState.isChecking && uiState.checkingProgress != null) {
            val (current, total) = uiState.checkingProgress
            val progress = if (total > 0) current.toFloat() / total.toFloat() else 0f
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.L, vertical = Spacing.XS),
            ) {
                Text(
                    text = stringResource(R.string.updates_checking_progress, current, total),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(Spacing.XS))
                val animatedProgress by animateFloatAsState(
                    targetValue = progress.coerceIn(0f, 1f),
                    animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec,
                    label = "CheckingProgress",
                )
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(MaterialTheme.shapes.small),
                )
            }
        }
    }
}
