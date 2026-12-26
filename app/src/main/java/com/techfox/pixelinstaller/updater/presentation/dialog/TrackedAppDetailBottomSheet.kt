package com.techfox.pixelinstaller.updater.presentation.dialog

import android.content.Intent
import androidx.compose.foundation.basicMarquee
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Launch
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.core.R
import com.techfox.pixelinstaller.core.ui.component.ButtonMode
import com.techfox.pixelinstaller.core.ui.component.ExpressiveButton
import com.techfox.pixelinstaller.core.ui.component.ExpressiveButtonGroup
import com.techfox.pixelinstaller.core.ui.component.ExpressiveButtonGroupItem
import com.techfox.pixelinstaller.core.ui.component.ExpressiveSegmentedTabs
import com.techfox.pixelinstaller.core.ui.component.GlobalBottomSheet
import com.techfox.pixelinstaller.core.ui.component.verticalScrollbar
import com.techfox.pixelinstaller.core.ui.theme.Spacing
import com.techfox.pixelinstaller.core.util.openUriSafely
import com.techfox.pixelinstaller.updater.domain.model.TrackedApp
import com.techfox.pixelinstaller.updater.domain.seed.DefaultAppSeeder
import com.techfox.pixelinstaller.updater.presentation.ChangelogAiEntry
import com.techfox.pixelinstaller.updater.presentation.ChangelogViewMode
import com.techfox.pixelinstaller.updater.presentation.component.AppIconView
import com.techfox.pixelinstaller.updater.presentation.component.ChangelogAiActionBar
import com.techfox.pixelinstaller.updater.presentation.component.ChangelogAiLoadingPlaceholder
import com.techfox.pixelinstaller.updater.presentation.component.ChangelogAiStatusNotice
import com.techfox.pixelinstaller.updater.presentation.component.ReleaseNotesMarkdown

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackedAppDetailBottomSheet(
    app: TrackedApp,
    onDismiss: () -> Unit,
    onUpdateApp: (TrackedApp) -> Unit,
    onDeleteApp: (TrackedApp) -> Unit,
    onCheckUpdate: (TrackedApp) -> Unit,
    onDownloadAndInstall: (TrackedApp) -> Unit,
    changelogAiEntry: ChangelogAiEntry = ChangelogAiEntry(),
    onShowOriginalChangelog: () -> Unit = {},
    onTranslateChangelog: () -> Unit = {},
    onSummarizeChangelog: () -> Unit = {},
) {
    GlobalBottomSheet(
        onDismissRequest = onDismiss,
    ) {
        TrackedAppDetailContent(
            app = app,
            onDismiss = onDismiss,
            onUpdateApp = onUpdateApp,
            onDeleteApp = onDeleteApp,
            onCheckUpdate = onCheckUpdate,
            onDownloadAndInstall = onDownloadAndInstall,
            changelogAiEntry = changelogAiEntry,
            onShowOriginalChangelog = onShowOriginalChangelog,
            onTranslateChangelog = onTranslateChangelog,
            onSummarizeChangelog = onSummarizeChangelog,
        )
    }
}

@Composable
fun TrackedAppDetailContent(
    app: TrackedApp,
    onDismiss: () -> Unit,
    onUpdateApp: (TrackedApp) -> Unit,
    onDeleteApp: (TrackedApp) -> Unit,
    onCheckUpdate: (TrackedApp) -> Unit,
    onDownloadAndInstall: (TrackedApp) -> Unit,
    changelogAiEntry: ChangelogAiEntry = ChangelogAiEntry(),
    onShowOriginalChangelog: () -> Unit = {},
    onTranslateChangelog: () -> Unit = {},
    onSummarizeChangelog: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var activeTab by rememberSaveable(app.packageName) { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.L)
            .verticalScroll(rememberScrollState()),
    ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIconView(
                    packageName = app.packageName,
                    appName = app.appName,
                    iconUrl = app.iconUrl,
                    sourceUrl = app.sourceUrl,
                    isInstalled = app.isInstalled,
                    size = 56.dp,
                )
                Spacer(modifier = Modifier.width(Spacing.M))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.basicMarquee(),
                    )
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.basicMarquee(),
                    )
                }

                if (app.hasUpdate) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "New: ${app.latestVersionName}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = Spacing.S, vertical = Spacing.XS),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing.M))

            // Version info banner
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing.M),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("Installed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(app.currentVersionName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Latest", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(app.latestVersionName ?: "N/A", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing.M))

            // Compact 2-tab switcher using Material 3 Expressive connected ToggleButtons.
            ExpressiveSegmentedTabs(
                items = listOf(
                    ExpressiveButtonGroupItem(
                        label = "Overview",
                        icon = Icons.Rounded.Info,
                        onClick = { activeTab = 0 },
                    ),
                    ExpressiveButtonGroupItem(
                        label = stringResource(R.string.nav_settings),
                        icon = Icons.Rounded.Tune,
                        onClick = { activeTab = 1 },
                    ),
                ),
                selectedIndex = activeTab,
            )

            Spacer(modifier = Modifier.height(Spacing.M))

            if (activeTab == 0) {
                // Expressive ButtonGroup with automatic overflow indicator.
                val quickActionItems = buildList {
                    if (app.isInstalled) {
                        add(
                            ExpressiveButtonGroupItem(
                                label = "Open",
                                icon = Icons.AutoMirrored.Rounded.Launch,
                                onClick = {
                                    runCatching {
                                        val intent = context.packageManager.getLaunchIntentForPackage(app.packageName)
                                        if (intent != null) context.startActivity(intent)
                                    }
                                },
                            )
                        )
                    }
                    add(
                        ExpressiveButtonGroupItem(
                            label = "Source",
                            icon = Icons.Rounded.OpenInBrowser,
                            onClick = { context.openUriSafely(app.sourceUrl) },
                        )
                    )
                    add(
                        ExpressiveButtonGroupItem(
                            label = "Check",
                            icon = Icons.Rounded.Refresh,
                            onClick = { onCheckUpdate(app) },
                        )
                    )
                    add(
                        ExpressiveButtonGroupItem(
                            label = "Share",
                            icon = Icons.Rounded.Share,
                            onClick = {
                                runCatching {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, app.sourceUrl)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share App Link"))
                                }
                            },
                        )
                    )
                }
                ExpressiveButtonGroup(
                    items = quickActionItems,
                    modifier = Modifier.fillMaxWidth(),
                )

                if ((app.hasUpdate || !app.isInstalled) && !app.latestDownloadUrl.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(Spacing.M))
                    ExpressiveButton(
                        onClick = {
                            onDismiss()
                            onDownloadAndInstall(app)
                        },
                        text = if (app.isInstalled) "Download & Install Update" else stringResource(R.string.updates_card_btn_install),
                        modifier = Modifier.fillMaxWidth(),
                        icon = if (app.isInstalled) Icons.Rounded.SystemUpdate else Icons.Rounded.Download,
                    )

                    if (app.availableAssets.size > 1) {
                        Spacer(modifier = Modifier.height(Spacing.S))
                        ExpressiveButton(
                            onClick = {
                                onDismiss()
                                onDownloadAndInstall(app)
                            },
                            text = stringResource(R.string.updates_detail_choose_asset_btn, app.availableAssets.size),
                            modifier = Modifier.fillMaxWidth(),
                            mode = ButtonMode.Outline,
                            icon = Icons.Rounded.FolderZip,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(Spacing.M))

                // Changelog / Release notes
                Text(
                    text = stringResource(R.string.updates_card_changelog_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                if (!app.releaseNotes.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(Spacing.S))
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
                            if (changelogAiEntry.lastFailedAction == ChangelogViewMode.SUMMARY) {
                                onSummarizeChangelog()
                            } else {
                                onTranslateChangelog()
                            }
                        },
                    )
                }
                Spacer(modifier = Modifier.height(Spacing.S))
                val changelogScrollState = rememberScrollState()
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp, max = 360.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(changelogScrollState)
                            .verticalScrollbar(changelogScrollState)
                            .padding(Spacing.M),
                    ) {
                        if (!app.releaseNotes.isNullOrBlank()) {
                            if (changelogAiEntry.isTranslating || changelogAiEntry.isSummarizing) {
                                ChangelogAiLoadingPlaceholder()
                            } else {
                                ReleaseNotesMarkdown(
                                    markdown = changelogAiEntry.displayMarkdown(app.releaseNotes),
                                )
                            }
                        } else {
                            Text(
                                text = "No release notes provided for this version.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(Spacing.M))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(Spacing.S))

                // Ignore version / Delete app actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (app.isVersionIgnored) {
                        TextButton(onClick = {
                            onUpdateApp(app.copy(ignoredVersion = null))
                        }) {
                            Text("Unignore Version")
                        }
                    } else if (app.hasUpdate && app.latestVersionName != null) {
                        TextButton(onClick = {
                            onUpdateApp(app.copy(ignoredVersion = app.latestVersionName))
                        }) {
                            Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(Spacing.XS))
                            Text("Ignore ${app.latestVersionName}")
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    // The built-in self-update entry cannot be deleted.
                    if (!DefaultAppSeeder.isSelfUpdateApp(app)) {
                        TextButton(
                            onClick = {
                                onDismiss()
                                onDeleteApp(app)
                            },
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(Spacing.XS))
                            Text("Delete Tracking", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            } else {
                // Per-App Settings Section
                TrackedAppConfigurationSection(
                    app = app,
                    onSaveConfig = onUpdateApp,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
    }
}
