package com.techfox.pixelinstaller.presentation.reliability

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.base.BaseActivity
import com.techfox.pixelinstaller.core.presentation.adaptive.LocalAdaptiveLayoutInfo
import com.techfox.pixelinstaller.core.ui.component.EmptyStateView
import com.techfox.pixelinstaller.presentation.composable.AdaptiveNavScaffold
import com.techfox.pixelinstaller.presentation.composable.BottomBarItem
import com.techfox.pixelinstaller.presentation.reliability.model.ReliabilityRoute
import com.techfox.pixelinstaller.presentation.setting.permissions.ReliabilityPermissionsActivity
import org.koin.androidx.compose.koinViewModel

class ReliabilityActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentWithTheme {
            AdaptiveNavScaffold(currentTab = BottomBarItem.Reliability) {
                ReliabilityRootScreen(
                    onOpenPermissions = {
                        startActivity(Intent(this, ReliabilityPermissionsActivity::class.java))
                    },
                )
            }
        }
    }
}

@Composable
private fun ReliabilityRootScreen(
    onOpenPermissions: () -> Unit,
    viewModel: ReliabilityViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val aiConfig by viewModel.aiConfig.collectAsState()
    val adaptiveInfo = LocalAdaptiveLayoutInfo.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var route by remember { mutableStateOf<ReliabilityRoute>(ReliabilityRoute.Overview) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshIfStale()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Handle missing group/entry gracefully after reload / process death.
    LaunchedEffect(uiState.isLoading, uiState.groups, route) {
        if (uiState.isLoading) return@LaunchedEffect
        when (val r = route) {
            is ReliabilityRoute.AppCrashes -> {
                if (viewModel.groupFor(r.packageName) == null) {
                    route = ReliabilityRoute.Overview
                }
            }
            is ReliabilityRoute.Detail -> {
                if (viewModel.entryFor(r.packageName, r.timeMillis) == null) {
                    route = if (viewModel.groupFor(r.packageName) != null) {
                        ReliabilityRoute.AppCrashes(r.packageName)
                    } else {
                        ReliabilityRoute.Overview
                    }
                }
            }
            ReliabilityRoute.Overview -> Unit
        }
    }

    BackHandler(enabled = route !is ReliabilityRoute.Overview) {
        viewModel.dismissAiSheet()
        route = when (val r = route) {
            is ReliabilityRoute.Detail -> ReliabilityRoute.AppCrashes(r.packageName)
            is ReliabilityRoute.AppCrashes -> ReliabilityRoute.Overview
            ReliabilityRoute.Overview -> ReliabilityRoute.Overview
        }
    }

    val selectedPackage = when (val r = route) {
        is ReliabilityRoute.AppCrashes -> r.packageName
        is ReliabilityRoute.Detail -> r.packageName
        ReliabilityRoute.Overview -> null
    }

    if (adaptiveInfo.useTwoPane) {
        Row(modifier = Modifier.fillMaxSize()) {
            ReliabilityOverviewScreen(
                uiState = uiState,
                selectedPackage = selectedPackage,
                onQueryChange = viewModel::setQuery,
                onTypeSelected = viewModel::setType,
                onDateSelected = viewModel::setDateStart,
                onSystemOnlyChanged = viewModel::setSystemOnly,
                onClearFilters = viewModel::clearFilters,
                onRefresh = viewModel::reload,
                onOpenPermissions = onOpenPermissions,
                onAppClick = { group ->
                    viewModel.dismissAiSheet()
                    route = ReliabilityRoute.AppCrashes(group.packageName)
                },
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight(),
            )
            VerticalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
            Box(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight(),
            ) {
                when (val r = route) {
                    is ReliabilityRoute.Detail -> {
                        val entry = viewModel.entryFor(r.packageName, r.timeMillis)
                        if (entry != null) {
                            CrashDetailScreen(
                                entry = entry,
                                aiConfig = aiConfig,
                                aiState = uiState.aiState,
                                onAnalyzeAi = viewModel::analyzeWithAi,
                                onDismissAi = viewModel::dismissAiSheet,
                                onBack = {
                                    viewModel.dismissAiSheet()
                                    route = ReliabilityRoute.AppCrashes(r.packageName)
                                },
                            )
                        }
                    }
                    is ReliabilityRoute.AppCrashes -> {
                        val group = viewModel.groupFor(r.packageName)
                        if (group != null) {
                            CrashListScreen(
                                group = group,
                                onBack = null,
                                onCrashClick = { entry ->
                                    route = ReliabilityRoute.Detail(entry.packageName, entry.timeMillis)
                                },
                            )
                        }
                    }
                    ReliabilityRoute.Overview -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            EmptyStateView(
                                icon = Icons.Rounded.HealthAndSafety,
                                title = stringResource(R.string.reliability_title),
                                subtitle = stringResource(R.string.reliability_empty_body),
                                illustrationRes = null,
                            )
                        }
                    }
                }
            }
        }
    } else {
        when (val r = route) {
            ReliabilityRoute.Overview -> {
                ReliabilityOverviewScreen(
                    uiState = uiState,
                    selectedPackage = null,
                    onQueryChange = viewModel::setQuery,
                    onTypeSelected = viewModel::setType,
                    onDateSelected = viewModel::setDateStart,
                    onSystemOnlyChanged = viewModel::setSystemOnly,
                    onClearFilters = viewModel::clearFilters,
                    onRefresh = viewModel::reload,
                    onOpenPermissions = onOpenPermissions,
                    onAppClick = { group ->
                        route = ReliabilityRoute.AppCrashes(group.packageName)
                    },
                )
            }
            is ReliabilityRoute.AppCrashes -> {
                val group = viewModel.groupFor(r.packageName)
                if (group != null) {
                    CrashListScreen(
                        group = group,
                        onBack = { route = ReliabilityRoute.Overview },
                        onCrashClick = { entry ->
                            route = ReliabilityRoute.Detail(entry.packageName, entry.timeMillis)
                        },
                    )
                }
            }
            is ReliabilityRoute.Detail -> {
                val entry = viewModel.entryFor(r.packageName, r.timeMillis)
                if (entry != null) {
                    CrashDetailScreen(
                        entry = entry,
                        aiConfig = aiConfig,
                        aiState = uiState.aiState,
                        onAnalyzeAi = viewModel::analyzeWithAi,
                        onDismissAi = viewModel::dismissAiSheet,
                        onBack = {
                            viewModel.dismissAiSheet()
                            route = ReliabilityRoute.AppCrashes(r.packageName)
                        },
                    )
                }
            }
        }
    }
}
