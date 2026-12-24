package com.techfox.pixelinstaller.presentation.install.dialog.tabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMerge
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.ui.component.ButtonMode
import com.techfox.pixelinstaller.core.ui.component.ExpressiveButton
import com.techfox.pixelinstaller.domain.model.ApkInfo
import com.techfox.pixelinstaller.presentation.install.AttachedObb
import com.techfox.pixelinstaller.presentation.install.InstallTargetPicker
import com.techfox.pixelinstaller.presentation.install.dialog.components.InstallerSourcePicker
import com.techfox.pixelinstaller.presentation.install.dialog.components.MenuCard
import com.techfox.pixelinstaller.presentation.install.dialog.components.SplitChipPicker
import com.techfox.pixelinstaller.presentation.install.dialog.components.rememberInstallerLabel
import com.techfox.pixelinstaller.presentation.install.rememberDeviceUserProfiles

internal fun androidx.compose.foundation.lazy.LazyListScope.advancedTab(
    apkInfo: ApkInfo,
    attachedObbFiles: List<AttachedObb>,
    onRemoveObb: (AttachedObb) -> Unit,
    onAttachObb: () -> Unit,
    onToggleSplit: (Int) -> Unit,
    onMergeSplits: (() -> Unit)? = null,
    allUsers: Boolean,
    selectedUserId: Int?,
    abiOverride: String? = null,
    spoofSource: Boolean,
    installerPkg: String,
    rememberForThisApp: Boolean,
    onToggleAllUsers: (Boolean) -> Unit,
    onSelectUserId: (Int?) -> Unit,
    onSelectAbiOverride: (String?) -> Unit = {},
    onToggleSpoofSource: (Boolean) -> Unit,
    onChangeInstallerPkg: (String) -> Unit,
    onSetRemember: (Boolean) -> Unit,
) {
    // 1. OBB Files
    if (apkInfo.obbFileNames.isNotEmpty() || attachedObbFiles.isNotEmpty()) {
        item(key = "obb") {
            var expanded by remember { mutableStateOf(true) }
            val obbCount = apkInfo.obbFileNames.size + attachedObbFiles.size
            MenuCard(
                title = stringResource(R.string.dialog_menu_obb),
                description = stringResource(R.string.dialog_menu_obb_desc),
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                },
                expanded = expanded,
                onClick = { expanded = !expanded },
                badge = "$obbCount",
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    apkInfo.obbFileNames.forEach { name ->
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    attachedObbFiles.forEach { obb ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = obb.fileName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { onRemoveObb(obb) },
                                modifier = Modifier.size(24.dp),
                            ) {
                                Text(
                                    text = "✕",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 1b. Attach OBB button
    item(key = "obb_attach") {
        MenuCard(
            title = stringResource(R.string.dialog_menu_obb_attach),
            description = stringResource(R.string.dialog_menu_obb_attach_desc),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            },
            onClick = onAttachObb,
        )
    }

    // 2. Split APKs
    if (apkInfo.splitEntries.size > 1) {
        item(key = "splits") {
            var expanded by remember { mutableStateOf(true) }
            val selectedCount = apkInfo.splitEntries.count { it.selected }
            val selectedBytes = apkInfo.splitEntries.filter { it.selected }
                .sumOf { it.sizeBytes.coerceAtLeast(0) }
            MenuCard(
                title = stringResource(R.string.dialog_menu_splits),
                description = stringResource(R.string.dialog_menu_splits_desc),
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Splitscreen,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                },
                expanded = expanded,
                onClick = { expanded = !expanded },
                badge = "$selectedCount / ${apkInfo.splitEntries.size}",
            ) {
                Column {
                    if (onMergeSplits != null) {
                        ExpressiveButton(
                            onClick = onMergeSplits,
                            text = stringResource(R.string.antisplit_action_merge),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            mode = ButtonMode.Outline,
                            icon = Icons.AutoMirrored.Rounded.CallMerge,
                        )
                    }
                    SplitChipPicker(
                        entries = apkInfo.splitEntries,
                        selectedBytes = selectedBytes,
                        onToggle = onToggleSplit,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }

    // 3. Install target — profile picker
    item(key = "setting_all_users") {
        val profiles = rememberDeviceUserProfiles()
        val allUsersDesc = if (allUsers) {
            stringResource(R.string.dialog_menu_all_users_on)
        } else {
            stringResource(R.string.dialog_menu_all_users_off)
        }
        MenuCard(
            title = stringResource(R.string.dialog_menu_install_target),
            description = allUsersDesc,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            },
            onClick = { /* expanded is always shown */ },
            expanded = true,
            expandedContent = {
                InstallTargetPicker(
                    profiles = profiles,
                    allUsers = allUsers,
                    selectedUserId = selectedUserId,
                    onSelectAllUsers = onToggleAllUsers,
                    onSelectUserId = onSelectUserId,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                )
            }
        )
    }

    item(key = "setting_spoof_source") {
        val installerLabel = rememberInstallerLabel(installerPkg)
        val description = if (spoofSource) {
            stringResource(R.string.dialog_menu_install_source_on, installerLabel)
        } else {
            stringResource(R.string.dialog_menu_install_source_desc)
        }
        MenuCard(
            title = stringResource(R.string.dialog_menu_install_source),
            description = description,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Store,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            },
            onClick = { onToggleSpoofSource(!spoofSource) },
            trailingContent = {
                Switch(checked = spoofSource, onCheckedChange = onToggleSpoofSource)
            },
            expanded = spoofSource,
            expandedContent = {
                InstallerSourcePicker(
                    installerPackageName = installerPkg,
                    onInstallerChange = onChangeInstallerPkg,
                    rememberForThisApp = rememberForThisApp,
                    onSetRemember = onSetRemember,
                    canRemember = apkInfo.packageName.isNotBlank(),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        )
    }
}
