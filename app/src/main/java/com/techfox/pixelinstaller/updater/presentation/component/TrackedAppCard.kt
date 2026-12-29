package com.techfox.pixelinstaller.updater.presentation.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ProgressIndicatorDefaults
import com.techfox.pixelinstaller.core.ui.component.verticalScrollbar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.platform.LocalContext
import com.techfox.pixelinstaller.core.util.TransferFormatter
import com.techfox.pixelinstaller.updater.presentation.AppDownloadProgress
import com.techfox.pixelinstaller.updater.presentation.util.InstallerUtils
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.core.R
import com.techfox.pixelinstaller.core.ui.component.ExpressiveButton
import com.techfox.pixelinstaller.core.ui.component.ExpressiveIconButton
import com.techfox.pixelinstaller.core.ui.theme.Spacing
import com.techfox.pixelinstaller.updater.domain.model.TrackedApp
import com.techfox.pixelinstaller.updater.domain.seed.DefaultAppSeeder
import com.techfox.pixelinstaller.updater.presentation.ChangelogAiEntry

@Composable
fun TrackedAppCard(
    app: TrackedApp,
    downloadInfo: AppDownloadProgress? = null,
    onClick: () -> Unit = {},
    onUpdateClick: () -> Unit,
    onCheckClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onCancelDownloadClick: (() -> Unit)? = null,
    isChecking: Boolean = false,
    onEditCategoryClick: (() -> Unit)? = null,
    isSelected: Boolean = false,
    isNewlyAdded: Boolean = false,
    changelogAiEntry: ChangelogAiEntry = ChangelogAiEntry(),
    onShowOriginalChangelog: () -> Unit = {},
    onTranslateChangelog: () -> Unit = {},
    onSummarizeChangelog: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isDownloading = downloadInfo != null
    val downloadProgress = downloadInfo?.progress ?: 0f
    var expandedNotes by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    // Flat row, no card container — like the Play Store updates list. The selected
    // row (two-pane) and newly tracked row keep a subtle background tint so they stay easy to spot.
    val rowBackground = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        isNewlyAdded -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f)
        else -> Color.Transparent
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(rowBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.M, vertical = Spacing.S),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Update progress rings the icon while downloading; newly added apps show a point badge.
            androidx.compose.material3.BadgedBox(
                badge = {
                    if (isNewlyAdded) {
                        androidx.compose.material3.Badge(
                            containerColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(10.dp),
                        )
                    }
                },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isDownloading) {
                        val animatedProgress by animateFloatAsState(
                            targetValue = downloadProgress.coerceIn(0f, 1f),
                            animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec,
                            label = "DownloadProgress",
                        )
                        if (downloadProgress > 0f) {
                            CircularProgressIndicator(
                                progress = { animatedProgress },
                                modifier = Modifier.size(52.dp),
                                strokeWidth = 2.5.dp,
                            )
                        } else {
                            CircularProgressIndicator(
                                modifier = Modifier.size(52.dp),
                                strokeWidth = 2.5.dp,
                            )
                        }
                    }
                    AppIconView(
                        packageName = app.packageName,
                        appName = app.appName,
                        iconUrl = app.iconUrl,
                        sourceUrl = app.sourceUrl,
                        isInstalled = app.isInstalled,
                        size = 44.dp,
                    )
                }
            }
            Spacer(modifier = Modifier.width(Spacing.M))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .basicMarquee(),
                    )
                    if (!app.category.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(Spacing.S))
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            onClick = { onEditCategoryClick?.invoke() },
                            enabled = onEditCategoryClick != null,
                        ) {
                            Text(
                                text = app.category.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                // Installed → latest version; the repo address below it.
                val versionText = when {
                    !app.isInstalled -> app.latestVersionName?.takeIf { it.isNotBlank() } ?: app.currentVersionName
                    app.hasUpdate -> stringResource(
                        R.string.updates_card_version_transition,
                        app.currentVersionName,
                        app.latestVersionName.orEmpty(),
                    )
                    else -> app.currentVersionName
                }
                Text(
                    text = versionText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.basicMarquee(),
                )
                Text(
                    text = app.sourceUrl.removePrefix("https://"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.basicMarquee(),
                )
            }
            // Chevron expands the changelog below.
            if (!app.releaseNotes.isNullOrBlank()) {
                ExpressiveIconButton(
                    onClick = { expandedNotes = !expandedNotes },
                    icon = if (expandedNotes) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = stringResource(R.string.updates_card_changelog_title),
                    containerColor = Color.Transparent,
                )
            }
            // Primary action sits next to the chevron, like the Play Store list.
            val showPrimaryAction = isDownloading ||
                (!app.isInstalled && !app.latestDownloadUrl.isNullOrBlank()) ||
                (app.hasUpdate && !app.latestDownloadUrl.isNullOrBlank())
            // True exactly when the Install or Update button below is showing.
            // The overflow menu hides in that case (see the Box below).
            val showInstallOrUpdateAction = !isDownloading &&
                !app.latestDownloadUrl.isNullOrBlank() &&
                (!app.isInstalled || app.hasUpdate)
            if (showPrimaryAction) {
                Spacer(modifier = Modifier.width(Spacing.S))
            }
            if (isDownloading) {
                OutlinedButton(
                    onClick = { onCancelDownloadClick?.invoke() },
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(android.R.string.cancel))
                }
            } else if (!app.isInstalled && !app.latestDownloadUrl.isNullOrBlank()) {
                ExpressiveButton(
                    onClick = onUpdateClick,
                    text = stringResource(R.string.updates_card_btn_install),
                    icon = Icons.Rounded.Download,
                )
            } else if (app.hasUpdate && !app.latestDownloadUrl.isNullOrBlank()) {
                ExpressiveButton(
                    onClick = onUpdateClick,
                    text = stringResource(R.string.updates_card_btn_update),
                    icon = Icons.Rounded.SystemUpdate,
                )
            }
            Box {
                if (isChecking) {
                    Box(
                        modifier = Modifier.size(40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                } else if (!showInstallOrUpdateAction) {
                    ExpressiveIconButton(
                        onClick = { showMoreMenu = true },
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.updates_card_btn_check),
                        containerColor = Color.Transparent,
                        size = 40.dp,
                    )
                }
                // The overflow menu is hidden while an Install/Update action is
                // showing — too many buttons on one row makes the card unclean.
                if (!showInstallOrUpdateAction) {
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                    ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.updates_card_btn_check)) },
                        leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                        onClick = {
                            showMoreMenu = false
                            onCheckClick()
                        },
                    )
                    if (onEditCategoryClick != null) {
                        DropdownMenuItem(
                            text = { Text("Edit Category") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Label, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                onEditCategoryClick()
                            },
                        )
                    }
                    // The built-in self-update entry cannot be deleted.
                    if (!DefaultAppSeeder.isSelfUpdateApp(app)) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.updates_card_btn_delete),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                onDeleteClick()
                            },
                        )
                    }
                }
                }
            }
        }

        // Download status (size/speed • %/ETA). The progress itself rings the icon.
        if (downloadInfo != null) {
            val bytesDownloaded = downloadInfo.bytesDownloaded
            val totalBytes = downloadInfo.totalBytes
            val speedBytesPerSec = downloadInfo.speedBytesPerSec
            val etaSeconds = downloadInfo.etaSeconds

            Spacer(modifier = Modifier.height(Spacing.M))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val sizeText = if (totalBytes > 0) {
                    "${InstallerUtils.formatBytes(bytesDownloaded)} / ${InstallerUtils.formatBytes(totalBytes)}"
                } else if (bytesDownloaded > 0) {
                    InstallerUtils.formatBytes(bytesDownloaded)
                } else {
                    stringResource(R.string.updates_card_downloading)
                }
                val speedStr = TransferFormatter.formatSpeed(speedBytesPerSec)
                val leftText = if (speedStr.isNotEmpty()) "$sizeText • $speedStr" else sizeText

                Text(
                    text = leftText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .basicMarquee(),
                )

                val percent = if (totalBytes > 0) (downloadProgress * 100).toInt() else null
                val etaStr = TransferFormatter.formatEta(LocalContext.current, etaSeconds)
                val rightText = when {
                    percent != null && etaStr != null -> "$percent% ($etaStr)"
                    percent != null -> "$percent%"
                    etaStr != null -> etaStr
                    else -> ""
                }

                if (rightText.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(Spacing.S))
                    Text(
                        text = rightText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        // Changelog, expanded below the row.
        if (!app.releaseNotes.isNullOrBlank()) {
            AnimatedVisibility(visible = expandedNotes) {
                val originalNotes = app.releaseNotes.orEmpty()
                val cardNotesScroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .padding(top = Spacing.S)
                        .fillMaxWidth(),
                ) {
                    ChangelogAiActionBar(
                        entry = changelogAiEntry,
                        onShowOriginal = onShowOriginalChangelog,
                        onTranslateClick = onTranslateChangelog,
                        onSummarizeClick = onSummarizeChangelog,
                    )
                    Spacer(modifier = Modifier.height(Spacing.XS))
                    ChangelogAiStatusNotice(
                        entry = changelogAiEntry,
                        onRetry = {
                            if (changelogAiEntry.lastFailedAction == com.techfox.pixelinstaller.updater.presentation.ChangelogViewMode.SUMMARY) {
                                onSummarizeChangelog()
                            } else {
                                onTranslateChangelog()
                            }
                        },
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .verticalScroll(cardNotesScroll)
                            .verticalScrollbar(cardNotesScroll),
                    ) {
                        if (changelogAiEntry.isTranslating || changelogAiEntry.isSummarizing) {
                            ChangelogAiLoadingPlaceholder()
                        } else {
                            ReleaseNotesMarkdown(
                                markdown = changelogAiEntry.displayMarkdown(originalNotes),
                            )
                        }
                    }
                }
            }
        }

    }
}
