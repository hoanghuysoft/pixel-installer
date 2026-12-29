package com.techfox.pixelinstaller.presentation.install.dialog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.domain.keystore.KeystoreEntry
import com.techfox.pixelinstaller.domain.keystore.KeystoreMatchType
import com.techfox.pixelinstaller.domain.keystore.KeystoreProposal
import com.techfox.pixelinstaller.domain.model.ApkInfo

data class ResignSelectionState(
    val keystores: List<KeystoreEntry>,
    val proposal: KeystoreProposal?,
    val selectedKeystore: KeystoreEntry?,
    val enabled: Boolean,
    val activeKeystoreId: String?,
    val isResigningWithInstalledMatch: Boolean,
    val onEnabledChanged: (Boolean) -> Unit,
    val onSelectKeystore: (KeystoreEntry) -> Unit,
)

@Composable
fun rememberResignSelection(
    apkInfo: ApkInfo?,
    keystores: List<KeystoreEntry>,
    findProposal: (ApkInfo?) -> KeystoreProposal?,
): ResignSelectionState {
    val proposal = remember(apkInfo?.packageName, apkInfo?.certSha256, apkInfo?.installedSignatureInfo?.sha256, keystores) {
        findProposal(apkInfo)
    }
    var enabled by remember(apkInfo?.packageName, apkInfo?.certSha256) {
        mutableStateOf(false)
    }
    var selectedId by remember(apkInfo?.packageName, apkInfo?.certSha256) {
        mutableStateOf<String?>(null)
    }
    var userToggled by remember(apkInfo?.packageName, apkInfo?.certSha256) {
        mutableStateOf(false)
    }

    LaunchedEffect(proposal?.entry?.id, proposal?.matchType, keystores) {
        if (!userToggled && proposal?.matchType == KeystoreMatchType.INSTALLED_APP) {
            selectedId = proposal.entry.id
            enabled = true
        } else if (selectedId == null && proposal != null) {
            selectedId = proposal.entry.id
        } else if (selectedId != null && keystores.none { it.id == selectedId }) {
            selectedId = proposal?.entry?.id ?: keystores.firstOrNull { it.isDefault }?.id ?: keystores.firstOrNull()?.id
            if (selectedId == null) enabled = false
        }
    }

    val selectedKeystore = selectedId?.let { id -> keystores.firstOrNull { it.id == id } }
        ?: proposal?.entry
        ?: keystores.firstOrNull { it.isDefault }
        ?: keystores.firstOrNull()

    val effectiveEnabled = enabled && selectedKeystore != null
    val activeId = if (effectiveEnabled) selectedKeystore?.id else null
    val matchesInstalled = effectiveEnabled &&
        proposal?.matchType == KeystoreMatchType.INSTALLED_APP &&
        proposal.entry.id == selectedKeystore?.id

    return ResignSelectionState(
        keystores = keystores,
        proposal = proposal,
        selectedKeystore = selectedKeystore,
        enabled = effectiveEnabled,
        activeKeystoreId = activeId,
        isResigningWithInstalledMatch = matchesInstalled,
        onEnabledChanged = {
            userToggled = true
            enabled = it
        },
        onSelectKeystore = { entry ->
            selectedId = entry.id
        },
    )
}

/**
 * Checkbox card in the install confirmation sheet / dialog that lets the user re-sign the APK
 * with a keystore from the Keystore Library before installation.
 *
 * When a saved keystore's certificate matches the installed app (or the APK itself), a proposal
 * badge is shown so the user sees why that keystore was pre-selected.
 */
@Composable
fun DialogResignApkOption(
    keystores: List<KeystoreEntry>,
    selectedKeystore: KeystoreEntry?,
    proposal: KeystoreProposal?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onSelectKeystore: (KeystoreEntry) -> Unit,
    modifier: Modifier = Modifier,
    segmentedIndex: Int = 0,
    segmentedCount: Int = 1,
) {
    if (keystores.isEmpty()) return
    val activeKeystore = selectedKeystore ?: proposal?.entry ?: keystores.firstOrNull() ?: return
    val matchedProposal = proposal?.takeIf { it.entry.id == activeKeystore.id }
    val isProposedMatch = matchedProposal != null
    var showPickerMenu by remember { mutableStateOf(false) }

    val containerColor = when {
        checked -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        isProposedMatch -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.surfaceContainer
    }

    androidx.compose.material3.SegmentedListItem(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier.fillMaxWidth(),
        colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = containerColor),
        shapes = androidx.compose.material3.ListItemDefaults.segmentedShapes(
            index = segmentedIndex,
            count = segmentedCount,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.dialog_resign_apk_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(
                            R.string.dialog_resign_apk_using,
                            activeKeystore.name,
                            activeKeystore.alias,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (matchedProposal != null) {
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = stringResource(
                                    when (matchedProposal.matchType) {
                                        KeystoreMatchType.INSTALLED_APP -> R.string.dialog_resign_match_installed
                                        KeystoreMatchType.APK_SELF -> R.string.dialog_resign_match_apk
                                    },
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.dialog_resign_apk_cache_note),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Checkbox(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                )
            }

            if (keystores.size > 1) {
                Spacer(Modifier.height(4.dp))
                Box(modifier = Modifier.padding(start = 36.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showPickerMenu = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.dialog_resign_pick_title) + ": " + activeKeystore.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.dialog_resign_switch_cd),
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = showPickerMenu,
                        onDismissRequest = { showPickerMenu = false },
                    ) {
                        keystores.forEach { entry ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = entry.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (entry.id == activeKeystore.id) FontWeight.SemiBold else FontWeight.Normal,
                                        )
                                        Text(
                                            text = "${entry.storeType.jcaType} · ${entry.alias}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                },
                                leadingIcon = if (entry.id == activeKeystore.id) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                } else null,
                                onClick = {
                                    showPickerMenu = false
                                    onSelectKeystore(entry)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
