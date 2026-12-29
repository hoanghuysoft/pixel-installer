package com.techfox.pixelinstaller.presentation.install.dialog

import android.text.format.Formatter
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.data.local.SharedPrefsKeys
import com.techfox.pixelinstaller.core.data.local.dataStore
import com.techfox.pixelinstaller.core.ui.component.ButtonMode
import com.techfox.pixelinstaller.core.ui.component.ExpressiveButton
import com.techfox.pixelinstaller.domain.model.ApkInfo
import com.techfox.pixelinstaller.presentation.install.components.AbiIncompatibleBanner
import com.techfox.pixelinstaller.presentation.install.components.LegacyTargetSdkHintBanner
import com.techfox.pixelinstaller.presentation.install.components.UpdateDiffDialogPill
import com.techfox.pixelinstaller.presentation.install.dialog.AbiIncompatibleDialog
import com.techfox.pixelinstaller.presentation.install.dialog.components.DialogPill

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DialogPrepareContent(
    apkInfo: ApkInfo,
    installedVersionName: String? = null,
    installedVersionCode: Long? = null,
    onInstall: () -> Unit,
    onMenu: () -> Unit,
    onOpenSecurity: () -> Unit = onMenu,
    onCancel: () -> Unit,
    onUnblock: (String) -> Unit = {},
    onCheckVirusTotal: () -> Unit = {},
    showKeepApkOption: Boolean = false,
    keepApk: Boolean = false,
    onKeepApkChanged: (Boolean) -> Unit = {},
    resignState: ResignSelectionState? = null,
) {
    val context = LocalContext.current
    var showTrackersDialog by remember { mutableStateOf(false) }
    var showAbiWarningDialog by remember { mutableStateOf(false) }
    var showScanProgressSheet by remember { mutableStateOf(false) }
    var scanSheetPendingInstall by remember { mutableStateOf(false) }
    val storedPrefs by context.dataStore.data.collectAsState(initial = null)
    val vtDisabled = storedPrefs?.get(SharedPrefsKeys.DISABLE_VIRUSTOTAL) ?: false
    val isUpdate = installedVersionCode != null && installedVersionCode > 0
    val isDowngrade = isUpdate && apkInfo.versionCode < installedVersionCode

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // ── Version & Size (single compact metadata row) ──
        val sizeText = if (apkInfo.fileSizeBytes > 0) Formatter.formatFileSize(context, apkInfo.fileSizeBytes) else null
        AnimatedContent(
            targetState = Triple(isUpdate, isDowngrade, apkInfo.versionName),
            transitionSpec = {
                fadeIn(tween(200)) togetherWith fadeOut(tween(200))
            },
            label = "VersionAnimation",
        ) { (update, downgrade, newVersion) ->
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                val oldVersionLabel = if (installedVersionCode != null && installedVersionCode > 0) {
                    "${installedVersionName ?: "?"} ($installedVersionCode)"
                } else {
                    installedVersionName ?: "?"
                }
                val newVersionLabel = "$newVersion (${apkInfo.versionCode})"
                when {
                    downgrade -> {
                        Text(
                            text = stringResource(
                                R.string.dialog_version_downgrade,
                                oldVersionLabel,
                                newVersionLabel,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    update -> {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = oldVersionLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(end = 4.dp)
                                        .size(15.dp),
                                )
                                Text(
                                    text = newVersionLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    else -> {
                        Text(
                            text = newVersionLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (sizeText != null) {
                    Text(
                        text = "·  $sizeText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        // ── Warning Chips ──
        val hasChips = isDowngrade || apkInfo.splitCount > 1 || apkInfo.obbFileNames.isNotEmpty() || apkInfo.isAndroidAutoSupported || apkInfo.isRootRequested || apkInfo.isShizukuRequested
        AnimatedVisibility(visible = hasChips) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .animateContentSize(animationSpec = DialogMotion.ContentSpring),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (apkInfo.isAndroidAutoSupported) {
                    DialogPill(
                        label = stringResource(R.string.aa_compatibility_ok),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.DirectionsCar,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        onClick = onMenu,
                    )
                }
                if (apkInfo.isRootRequested) {
                    DialogPill(
                        label = stringResource(R.string.apk_info_root_requested),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        onClick = onMenu,
                    )
                }
                if (apkInfo.isShizukuRequested) {
                    DialogPill(
                        label = stringResource(R.string.apk_info_shizuku_requested),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Terminal,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                        },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        onClick = onMenu,
                    )
                }
                if (isDowngrade) {
                    DialogPill(
                        label = stringResource(R.string.dialog_chip_downgrade),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
                if (apkInfo.splitCount > 1) {
                    DialogPill(
                        label = stringResource(R.string.dialog_chip_split_apk),
                    )
                }
                if (apkInfo.obbFileNames.isNotEmpty()) {
                    DialogPill(
                        label = stringResource(R.string.dialog_chip_has_obb),
                    )
                }
            }
        }

        // ── Update diff / ABI warning pills (Engine & Details now live in the top header bar) ──
        val hasStatusPills = apkInfo.isUpdateInstalled || apkInfo.isAbiIncompatible
        if (hasStatusPills) {
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                UpdateDiffDialogPill(
                    apkInfo = apkInfo,
                    onClick = onOpenSecurity,
                )
                if (apkInfo.isAbiIncompatible) {
                    DialogPill(
                        label = stringResource(R.string.dialog_chip_abi_incompatible),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        },
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        onClick = { showAbiWarningDialog = true },
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // ── Security Scan Card (LinearProgressIndicator + active step) ──
        if (!vtDisabled) {
            VirusTotalInstallPrompt(
                apkInfo = apkInfo,
                onScan = onCheckVirusTotal,
                onOpenScanProgress = {
                    scanSheetPendingInstall = false
                    showScanProgressSheet = true
                },
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }

        TrackerScanCard(
            apkInfo = apkInfo,
            onShowTrackers = { showTrackersDialog = true },
            modifier = Modifier.padding(bottom = 12.dp),
        )

        LegacyTargetSdkHintBanner(
            targetSdkVersion = apkInfo.targetSdkVersion,
            modifier = Modifier.padding(bottom = 12.dp),
        )

        // ── Buttons: [Menu] [Install] ──
        if (apkInfo.isAbiIncompatible) {
            AbiIncompatibleBanner(
                apkAbis = apkInfo.supportedAbis,
                onClick = { showAbiWarningDialog = true },
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }
        if (apkInfo.isBlocked) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.install_blocked_banner),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { onUnblock(apkInfo.packageName) },
                        shapes = androidx.compose.material3.ButtonDefaults.shapes(),
                    ) {
                        Text(
                            text = stringResource(R.string.install_blocked_unblock),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        }

        val showResign = resignState != null && resignState.keystores.isNotEmpty()
        val optionCount = (if (showResign) 1 else 0) + (if (showKeepApkOption) 1 else 0)
        if (optionCount > 0) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(androidx.compose.material3.ListItemDefaults.SegmentedGap),
            ) {
                if (showResign) {
                    DialogResignApkOption(
                        keystores = resignState.keystores,
                        selectedKeystore = resignState.selectedKeystore,
                        proposal = resignState.proposal,
                        checked = resignState.enabled,
                        onCheckedChange = resignState.onEnabledChanged,
                        onSelectKeystore = resignState.onSelectKeystore,
                        segmentedIndex = 0,
                        segmentedCount = optionCount,
                    )
                }
                if (showKeepApkOption) {
                    DialogKeepApkOption(
                        checked = keepApk,
                        onCheckedChange = onKeepApkChanged,
                        segmentedIndex = if (showResign) 1 else 0,
                        segmentedCount = optionCount,
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(androidx.compose.material3.ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            // Neutral tonal Cancel button — keeps visual focus on primary Install/Update CTA
            ExpressiveButton(
                onClick = onCancel,
                text = stringResource(R.string.dialog_cancel_btn),
                modifier = Modifier.weight(0.42f),
                mode = ButtonMode.FilledTonal,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                height = 50.dp,
                shapes = com.techfox.pixelinstaller.core.ui.component.expressiveConnectedLeadingShapes(),
            )

            // Install/Update/Downgrade button
            ExpressiveButton(
                onClick = {
                    when {
                        apkInfo.isAbiIncompatible -> showAbiWarningDialog = true
                        !vtDisabled && apkInfo.vtResult.isScanInProgress() -> {
                            scanSheetPendingInstall = true
                            showScanProgressSheet = true
                        }
                        else -> onInstall()
                    }
                },
                text = when {
                    isDowngrade -> stringResource(R.string.dialog_downgrade_btn)
                    isUpdate -> stringResource(R.string.dialog_update_btn)
                    else -> stringResource(R.string.dialog_install_btn)
                },
                icon = androidx.compose.material.icons.Icons.Rounded.InstallMobile,
                modifier = Modifier.weight(0.58f),
                containerColor = if (isDowngrade) MaterialTheme.colorScheme.error else null,
                contentColor = if (isDowngrade) MaterialTheme.colorScheme.onError else null,
                enabled = !apkInfo.isBlocked,
                height = 50.dp,
                shapes = com.techfox.pixelinstaller.core.ui.component.expressiveConnectedTrailingShapes(),
            )
        }

        DialogPrepareModals(
            apkInfo = apkInfo,
            showTrackersDialog = showTrackersDialog,
            onDismissTrackersDialog = { showTrackersDialog = false },
            showAbiWarningDialog = showAbiWarningDialog,
            onDismissAbiWarningDialog = { showAbiWarningDialog = false },
            onInstallAnyway = {
                showAbiWarningDialog = false
                onInstall()
            },
            showScanProgressSheet = showScanProgressSheet,
            scanSheetPendingInstall = scanSheetPendingInstall,
            onDismissScanProgressSheet = {
                showScanProgressSheet = false
                scanSheetPendingInstall = false
            },
            onProceedInstallFromScan = {
                showScanProgressSheet = false
                scanSheetPendingInstall = false
                onInstall()
            },
            onRetryScan = onCheckVirusTotal,
        )
    }
}
