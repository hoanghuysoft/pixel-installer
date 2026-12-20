package com.techfox.pixelinstaller.updater.presentation

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.techfox.pixelinstaller.core.data.local.SharedPrefsKeys
import com.techfox.pixelinstaller.core.data.local.dataStore
import com.techfox.pixelinstaller.core.domain.AppThemePreset
import com.techfox.pixelinstaller.core.domain.ThemeMode
import com.techfox.pixelinstaller.core.presentation.adaptive.ProvideAdaptiveLayoutInfo
import com.techfox.pixelinstaller.core.ui.theme.PixelInstallerTheme
import com.techfox.pixelinstaller.core.util.disableSceneTransition
import com.techfox.pixelinstaller.presentation.composable.AdaptiveNavScaffold
import com.techfox.pixelinstaller.presentation.composable.BottomBarItem
import com.techfox.pixelinstaller.updater.presentation.add.AddAppScreen
import com.techfox.pixelinstaller.updater.presentation.deeplink.UpdaterDeepLinkAction
import com.techfox.pixelinstaller.updater.presentation.deeplink.UpdaterDeepLinkParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.koin.androidx.viewmodel.ext.android.viewModel

enum class UpdaterScreenRoute {
    UPDATES_LIST,
    ADD_APP,
}

class UpdatesActivity : ComponentActivity() {

    private val viewModel: UpdatesViewModel by viewModel()
    private val pendingDeepLink = MutableStateFlow<UpdaterDeepLinkAction?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        disableSceneTransition()
        enableEdgeToEdge()
        pendingDeepLink.value = UpdaterDeepLinkParser.parse(intent)

        setContent {
            var currentRoute by rememberSaveable { mutableStateOf(UpdaterScreenRoute.UPDATES_LIST) }
            var prefillAddApp by remember { mutableStateOf<UpdaterDeepLinkAction.PreFillAddApp?>(null) }
            var pendingDetailPkg by rememberSaveable { mutableStateOf<String?>(null) }
            val incomingDeepLink by pendingDeepLink.collectAsState()

            val themeFlow = remember {
                dataStore.data.map { prefs ->
                    val modeName = prefs[SharedPrefsKeys.THEME_MODE] ?: ThemeMode.System.name
                    val themeMode = runCatching { ThemeMode.valueOf(modeName) }.getOrDefault(ThemeMode.System)
                    val presetName = prefs[SharedPrefsKeys.THEME_PRESET] ?: AppThemePreset.Green.name
                    val themePreset = runCatching { AppThemePreset.valueOf(presetName) }.getOrDefault(AppThemePreset.Green)
                    val dynamicColor = prefs[SharedPrefsKeys.DYNAMIC_COLOR] ?: false
                    val amoledMode = prefs[SharedPrefsKeys.AMOLED_MODE] ?: false
                    ThemeConfig(themeMode, themePreset, dynamicColor, amoledMode)
                }
            }
            val themeConfig by themeFlow.collectAsState(initial = ThemeConfig())

            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (themeConfig.mode) {
                ThemeMode.System -> systemDark
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }

            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT,
                        )
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT,
                        )
                    },
                )
                onDispose {}
            }

            BackHandler(enabled = currentRoute == UpdaterScreenRoute.ADD_APP) {
                currentRoute = UpdaterScreenRoute.UPDATES_LIST
            }

            PixelInstallerTheme(
                darkTheme = darkTheme,
                dynamicColor = themeConfig.dynamicColor,
                amoledMode = themeConfig.amoledMode,
                themePreset = themeConfig.preset,
            ) {
                ProvideAdaptiveLayoutInfo(activity = this@UpdatesActivity) {
                    val uiState by viewModel.uiState.collectAsState()

                    LaunchedEffect(incomingDeepLink) {
                        val action = incomingDeepLink ?: return@LaunchedEffect
                        when (action) {
                            UpdaterDeepLinkAction.OpenList -> {
                                currentRoute = UpdaterScreenRoute.UPDATES_LIST
                            }
                            UpdaterDeepLinkAction.CheckAllUpdates -> {
                                currentRoute = UpdaterScreenRoute.UPDATES_LIST
                                viewModel.checkAllUpdates()
                            }
                            is UpdaterDeepLinkAction.OpenAppDetail -> {
                                currentRoute = UpdaterScreenRoute.UPDATES_LIST
                                pendingDetailPkg = action.packageName
                            }
                            is UpdaterDeepLinkAction.PreFillAddApp -> {
                                prefillAddApp = action
                                currentRoute = UpdaterScreenRoute.ADD_APP
                            }
                        }
                        pendingDeepLink.value = null
                    }

                    LaunchedEffect(pendingDetailPkg, uiState.trackedApps) {
                        val targetPkg = pendingDetailPkg ?: return@LaunchedEffect
                        val matched = uiState.trackedApps.firstOrNull { it.packageName == targetPkg }
                        if (matched != null) {
                            viewModel.selectAppForDetail(matched)
                            pendingDetailPkg = null
                        }
                    }

                    AnimatedContent(
                        targetState = currentRoute,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "UpdaterScreenTransition",
                    ) { route ->
                        when (route) {
                            UpdaterScreenRoute.UPDATES_LIST -> {
                                AdaptiveNavScaffold(currentTab = BottomBarItem.Updates) {
                                    UpdatesScreen(
                                        viewModel = viewModel,
                                        onNavigateToAddApp = {
                                            currentRoute = UpdaterScreenRoute.ADD_APP
                                        },
                                        onBackClick = null,
                                        bottomBar = {},
                                    )
                                }
                            }
                            UpdaterScreenRoute.ADD_APP -> {
                                val prefill = prefillAddApp
                                AddAppScreen(
                                    viewModel = viewModel,
                                    initialUrl = prefill?.url.orEmpty(),
                                    initialCategory = prefill?.category.orEmpty(),
                                    initialIncludePrereleases = prefill?.includePrereleases == true,
                                    initialTargetPackageName = prefill?.targetPackageName,
                                    onBackClick = {
                                        prefillAddApp = null
                                        currentRoute = UpdaterScreenRoute.UPDATES_LIST
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshInstalledVersions()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingDeepLink.value = UpdaterDeepLinkParser.parse(intent)
        disableSceneTransition()
    }

    override fun finish() {
        super.finish()
        disableSceneTransition()
    }

    private data class ThemeConfig(
        val mode: ThemeMode = ThemeMode.System,
        val preset: AppThemePreset = AppThemePreset.Green,
        val dynamicColor: Boolean = false,
        val amoledMode: Boolean = false,
    )
}
