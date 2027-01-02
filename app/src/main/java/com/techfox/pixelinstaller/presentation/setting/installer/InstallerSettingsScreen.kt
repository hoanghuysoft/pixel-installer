package com.techfox.pixelinstaller.presentation.setting.installer

import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.presentation.adaptive.MaxWidthContainer
import com.techfox.pixelinstaller.core.ui.component.ExpressiveIconButton
import com.techfox.pixelinstaller.presentation.setting.SettingViewModel
import com.techfox.pixelinstaller.presentation.setting.components.SettingsCardGroup
import com.techfox.pixelinstaller.presentation.setting.components.SettingsNavRow
import com.techfox.pixelinstaller.presentation.setting.components.SettingsSegmentedCard
import com.techfox.pixelinstaller.presentation.setting.components.SettingsSwitchRow
import org.koin.androidx.compose.koinViewModel

@Composable
fun InstallerSettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingViewModel = koinViewModel(),
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val uiState by viewModel.uiState.collectAsState()
    val downloadMaxConnections by viewModel.downloadMaxConnections.collectAsState()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var showDefaultInstallerGuideSheet by remember { mutableStateOf(false) }
    var defaultInstallerStatus by remember { mutableStateOf(resolveDefaultInstallerStatus(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                defaultInstallerStatus = resolveDefaultInstallerStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { resId ->
            Toast.makeText(context, resources.getString(resId), Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.setting_installer_settings_title),
                    )
                },
                navigationIcon = {
                    ExpressiveIconButton(
                        onClick = { (context as? Activity)?.finish() },
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back_cd),
                        containerColor = Color.Transparent,
                    )
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        MaxWidthContainer(
            maxWidth = 720.dp,
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item {
                    SettingsCardGroup(
                        title = stringResource(R.string.setting_group_after_install),
                        items = listOf(
                            {
                                SettingsSwitchRow(
                                    title = stringResource(R.string.setting_delete_apk_title),
                                    icon = Icons.Rounded.DeleteOutline,
                                    checked = uiState.deleteApkAfterInstall,
                                    onCheckedChange = viewModel::setDeleteApkAfterInstall,
                                )
                            },
                            {
                                SettingsSwitchRow(
                                    title = stringResource(R.string.setting_auto_open_title),
                                    subtitle = stringResource(R.string.setting_auto_open_subtitle),
                                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                    checked = uiState.autoOpenAfterInstall,
                                    onCheckedChange = viewModel::setAutoOpenAfterInstall,
                                )
                            },
                        ),
                    )
                }

                item {
                    SettingsCardGroup(
                        title = stringResource(R.string.setting_group_downloads),
                        items = listOf(
                            {
                                DownloadConnectionsRow(
                                    selectedConnections = downloadMaxConnections,
                                    onSelect = viewModel::setDownloadMaxConnections,
                                )
                            },
                        ),
                    )
                }

                item {
                    SettingsCardGroup(
                        title = stringResource(R.string.setting_group_defaults),
                        items = listOf(
                            {
                                val status = defaultInstallerStatus
                                SettingsNavRow(
                                    title = stringResource(R.string.setting_default_installer_title),
                                    subtitle = when (status) {
                                        DefaultInstallerStatus.AlreadyDefault ->
                                            stringResource(R.string.setting_default_installer_already_subtitle)
                                        is DefaultInstallerStatus.OtherAppDefault ->
                                            stringResource(R.string.setting_default_installer_current_subtitle, status.appLabel)
                                        DefaultInstallerStatus.NoDefaultSet ->
                                            stringResource(R.string.setting_default_installer_not_set_subtitle)
                                    },
                                    icon = Icons.Rounded.InstallMobile,
                                    onClick = { showDefaultInstallerGuideSheet = true },
                                )
                            },
                        ),
                    )
                }
            }
        }
    }

    if (showDefaultInstallerGuideSheet) {
        DefaultInstallerGuideSheet(
            status = defaultInstallerStatus,
            onOpenAppSettings = { pkg ->
                openAppDetailsSettings(context, pkg)
            },
            onDismiss = { showDefaultInstallerGuideSheet = false },
        )
    }
}

private val DOWNLOAD_THREAD_OPTIONS = listOf(1, 2, 4, 8)

@Composable
private fun DownloadConnectionsRow(
    selectedConnections: Int,
    onSelect: (Int) -> Unit,
) {
    SettingsSegmentedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.setting_download_threads_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.setting_download_threads_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 38.dp),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                DOWNLOAD_THREAD_OPTIONS.forEachIndexed { index, count ->
                    ToggleButton(
                        checked = selectedConnections == count,
                        onCheckedChange = { onSelect(count) },
                        colors = ToggleButtonDefaults.colors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ),
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            DOWNLOAD_THREAD_OPTIONS.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .semantics { role = Role.RadioButton },
                    ) {
                        Text(
                            text = "${count}x",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}
