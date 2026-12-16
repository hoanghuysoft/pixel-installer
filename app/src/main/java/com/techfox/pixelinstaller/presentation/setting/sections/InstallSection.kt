package com.techfox.pixelinstaller.presentation.setting.sections

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.presentation.composable.SettingsSection
import com.techfox.pixelinstaller.presentation.setting.SettingUiState
import com.techfox.pixelinstaller.presentation.setting.components.OptionGroupHeader
import com.techfox.pixelinstaller.presentation.setting.components.SearchableItem
import com.techfox.pixelinstaller.presentation.setting.components.SwitchPreference
import com.techfox.pixelinstaller.presentation.setting.components.matchesQuery

internal fun LazyListScope.InstallSection(
    q: String,
    installLabels: List<String>,
    uiState: SettingUiState,
    context: Context,
    onDeleteApkChanged: (Boolean) -> Unit,
    onAutoOpenAfterInstallChanged: (Boolean) -> Unit,
    onDefaultInstallerChanged: (Boolean) -> Unit,
    onDefaultUninstallerChanged: (Boolean) -> Unit = {},
) {
    if (matchesQuery(q, installLabels)) item {
        SettingsSection(title = stringResource(R.string.setting_section_installation), icon = Icons.Rounded.SettingsApplications) {
            if (q.isBlank()) OptionGroupHeader(stringResource(R.string.setting_group_after_install))
            SearchableItem(q, stringResource(R.string.setting_delete_apk_title)) {
                SwitchPreference(
                    title = stringResource(R.string.setting_delete_apk_title),
                    checked = uiState.deleteApkAfterInstall,
                    onCheckedChange = onDeleteApkChanged,
                )
            }
            SearchableItem(q, stringResource(R.string.setting_auto_open_title), stringResource(R.string.setting_auto_open_subtitle)) {
                SwitchPreference(
                    title = stringResource(R.string.setting_auto_open_title),
                    subtitle = stringResource(R.string.setting_auto_open_subtitle),
                    checked = uiState.autoOpenAfterInstall,
                    onCheckedChange = onAutoOpenAfterInstallChanged,
                )
            }

            // Everything about how the installer looks — the external-open modes, the
            // card position, auto-confirm, the Download tab — now lives on its own
            // screen. The keyword list keeps this row findable by what moved.
            if (q.isBlank()) {
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp)
            }
            SearchableItem(
                q,
                stringResource(R.string.install_ui_screen_title),
                "dialog notification bottom sheet position card download tab appearance",
            ) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.install_ui_screen_title)) },
                    supportingContent = { Text(stringResource(R.string.install_ui_entry_subtitle)) },
                    leadingContent = {
                        Icon(Icons.Rounded.Wallpaper, null, tint = MaterialTheme.colorScheme.primary)
                    },
                    modifier = Modifier.clickable {
                        context.startActivity(
                            android.content.Intent(
                                context,
                                com.techfox.pixelinstaller.presentation.setting.installui.InstallUiActivity::class.java,
                            )
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            }
            SearchableItem(q, stringResource(R.string.setting_default_installer_title), stringResource(R.string.setting_default_installer_subtitle)) {
                SwitchPreference(
                    title = stringResource(R.string.setting_default_installer_title),
                    subtitle = stringResource(R.string.setting_default_installer_subtitle),
                    checked = uiState.isDefaultInstaller,
                    onCheckedChange = onDefaultInstallerChanged,
                )
            }
            SearchableItem(q, stringResource(R.string.setting_default_uninstaller_title), stringResource(R.string.setting_default_uninstaller_subtitle)) {
                SwitchPreference(
                    title = stringResource(R.string.setting_default_uninstaller_title),
                    subtitle = stringResource(R.string.setting_default_uninstaller_subtitle),
                    checked = uiState.isDefaultUninstaller,
                    onCheckedChange = onDefaultUninstallerChanged,
                )
            }
        }
    }
}
