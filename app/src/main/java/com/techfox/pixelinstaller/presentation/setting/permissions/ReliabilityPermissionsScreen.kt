package com.techfox.pixelinstaller.presentation.setting.permissions

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.data.local.dataStore
import com.techfox.pixelinstaller.core.network.ai.AiProviderConfig
import com.techfox.pixelinstaller.core.presentation.adaptive.MaxWidthContainer
import com.techfox.pixelinstaller.core.ui.component.ButtonMode
import com.techfox.pixelinstaller.core.ui.component.ExpressiveButton
import com.techfox.pixelinstaller.core.ui.component.ExpressiveIconButton
import com.techfox.pixelinstaller.presentation.reliability.util.CrashPermissionsHelper
import com.techfox.pixelinstaller.presentation.setting.ai.AiSettingActivity
import com.techfox.pixelinstaller.presentation.setting.components.SettingsCardGroup
import com.techfox.pixelinstaller.presentation.setting.components.SettingsNavRow
import com.techfox.pixelinstaller.presentation.setting.components.SettingsSegmentedCard
import kotlinx.coroutines.flow.map

@Composable
fun ReliabilityPermissionsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var statuses by remember { mutableStateOf(CrashPermissionsHelper.getStatuses(context)) }
    var showGuide by remember { mutableStateOf(false) }

    val aiConfig by remember(context) {
        context.dataStore.data.map { AiProviderConfig.fromPreferences(it) }
    }.collectAsState(initial = AiProviderConfig())

    fun recheck() {
        statuses = CrashPermissionsHelper.getStatuses(context)
    }

    fun copy(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, R.string.reliability_copied, Toast.LENGTH_SHORT).show()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) recheck()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val allGranted = statuses.all { it.granted }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.reliability_perms_title)) },
                navigationIcon = {
                    ExpressiveIconButton(
                        onClick = onBack,
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back_cd),
                        containerColor = Color.Transparent,
                    )
                },
                actions = {
                    ExpressiveIconButton(
                        onClick = ::recheck,
                        icon = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.reliability_perms_recheck),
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
            maxWidth = 680.dp,
            modifier = Modifier
                .padding(innerPadding)
                .navigationBarsPadding()
                .fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // Status summary banner
                item {
                    val container = if (allGranted) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    }
                    val onContainer = if (allGranted) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    }
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = container,
                        contentColor = onContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = if (allGranted) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                )
                                Text(
                                    text = stringResource(
                                        if (allGranted) R.string.reliability_perms_all_ok
                                        else R.string.reliability_perms_need_grant,
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ExpressiveButton(
                                    onClick = ::recheck,
                                    text = stringResource(R.string.reliability_perms_recheck),
                                    icon = Icons.Rounded.Refresh,
                                    mode = ButtonMode.Normal,
                                    containerColor = onContainer,
                                    contentColor = container,
                                )
                                ExpressiveButton(
                                    onClick = { showGuide = true },
                                    text = stringResource(R.string.reliability_how_to_grant),
                                    icon = Icons.AutoMirrored.Rounded.HelpOutline,
                                    mode = ButtonMode.FilledTonal,
                                )
                            }
                        }
                    }
                }

                // Individual permission rows
                item {
                    SettingsCardGroup(
                        title = stringResource(R.string.setting_reliability_perms_title),
                        items = statuses.map { status ->
                            {
                                PermissionStatusRow(
                                    status = status,
                                    descriptionRes = when (status.info.permission) {
                                        CrashPermissionsHelper.READ_LOGS -> R.string.reliability_perm_desc_read_logs
                                        CrashPermissionsHelper.READ_DROPBOX_DATA -> R.string.reliability_perm_desc_read_dropbox
                                        else -> R.string.reliability_perm_desc_usage_stats
                                    },
                                    onCopyCommand = { copy(status.info.shortName, status.adbCommand) },
                                    onOpenUsageAccess = {
                                        runCatching {
                                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                        }
                                    },
                                )
                            }
                        },
                    )
                }

                // Copy all ADB commands shortcut
                item {
                    ExpressiveButton(
                        onClick = {
                            copy("adb_commands", CrashPermissionsHelper.allAdbCommands(context.packageName))
                        },
                        text = stringResource(R.string.reliability_copy_all_commands),
                        icon = Icons.Rounded.ContentCopy,
                        mode = ButtonMode.FilledTonal,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Shortcut to AI Provider settings
                item {
                    val aiSub = when {
                        !aiConfig.enabled -> stringResource(R.string.setting_ai_entry_subtitle_disabled)
                        aiConfig.isConfigured -> stringResource(R.string.setting_ai_entry_subtitle_configured, aiConfig.model.trim())
                        else -> stringResource(R.string.setting_ai_entry_subtitle_incomplete)
                    }
                    SettingsCardGroup(
                        title = stringResource(R.string.reliability_ai_title),
                        items = listOf(
                            {
                                SettingsNavRow(
                                    title = stringResource(R.string.setting_ai_entry_title),
                                    subtitle = aiSub,
                                    icon = Icons.Rounded.AutoAwesome,
                                    onClick = { context.startActivity(Intent(context, AiSettingActivity::class.java)) },
                                )
                            },
                        ),
                    )
                }

                // About crash reading behavior
                item {
                    SettingsCardGroup(
                        title = stringResource(R.string.reliability_about_title),
                        items = listOf(
                            {
                                SettingsSegmentedCard {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = stringResource(R.string.reliability_about_body),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            },
                        ),
                    )
                }
            }
        }
    }

    if (showGuide) {
        AlertDialog(
            onDismissRequest = { showGuide = false },
            icon = { Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null) },
            title = { Text(stringResource(R.string.reliability_grant_help_title)) },
            text = { Text(stringResource(R.string.reliability_grant_help_body)) },
            confirmButton = {
                TextButton(onClick = { showGuide = false }) {
                    Text(stringResource(R.string.reliability_filter_apply))
                }
            },
        )
    }
}

@Composable
private fun PermissionStatusRow(
    status: CrashPermissionsHelper.PermStatus,
    descriptionRes: Int,
    onCopyCommand: () -> Unit,
    onOpenUsageAccess: () -> Unit,
) {
    SettingsSegmentedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = status.info.shortName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                val badgeContainer = if (status.granted) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.errorContainer
                }
                val badgeContent = if (status.granted) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onErrorContainer
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeContainer,
                    contentColor = badgeContent,
                ) {
                    Text(
                        text = stringResource(
                            if (status.granted) R.string.reliability_perm_granted
                            else R.string.reliability_perm_missing,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Text(
                text = stringResource(descriptionRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = status.adbCommand,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    ExpressiveIconButton(
                        onClick = onCopyCommand,
                        icon = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.reliability_copy),
                        containerColor = Color.Transparent,
                        size = 36.dp,
                    )
                }
            }

            if (status.info.isUsageAccess && !status.granted) {
                Spacer(Modifier.height(2.dp))
                ExpressiveButton(
                    onClick = onOpenUsageAccess,
                    text = stringResource(R.string.reliability_perm_open_usage_settings),
                    icon = Icons.Rounded.Settings,
                    mode = ButtonMode.Outline,
                    height = 38.dp,
                )
            }
        }
    }
}
