package com.techfox.pixelinstaller.presentation.setting.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.presentation.setting.SecurityLevel
import com.techfox.pixelinstaller.presentation.setting.profile.PackageNamePickerDialog

internal fun matchesQuery(query: String, haystacks: List<String>): Boolean =
    query.isBlank() || haystacks.any { it.contains(query, ignoreCase = true) }

/**
 * Renders [content] only when the search [query] is blank or matches [label] / any of the
 * extra space-joined [keywords]. Lets individual rows hide while their section stays
 * visible (section-level gates decide whether the section appears at all).
 */
@Composable
internal fun SearchableItem(
    query: String,
    label: String,
    keywords: String = "",
    content: @Composable () -> Unit,
) {
    if (query.isBlank() ||
        label.contains(query, ignoreCase = true) ||
        keywords.contains(query, ignoreCase = true)
    ) {
        content()
    }
}

@Composable
internal fun OptionGroupHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
internal fun OptionSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.bodyMedium) },
        supportingContent = {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingContent = { Switch(checked = checked, onCheckedChange = onCheckedChange) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable { onCheckedChange(!checked) },
    )
}

@Composable
internal fun SwitchPreference(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    ListItem(
        headlineContent = {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) Color.Unspecified else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
            )
        },
        supportingContent = subtitle?.let {
            {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                )
            }
        },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled
            )
        },
        modifier = Modifier.clickable(enabled = enabled) { onCheckedChange(!checked) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
    )
}

@Composable
internal fun InstallSourceItem(
    title: String,
    subtitle: String,
    enabled: Boolean,
    installerPackageName: String,
    onToggle: (Boolean) -> Unit,
    onInstallerChange: (String) -> Unit,
) {
    Column {
        OptionSwitch(
            title = title,
            subtitle = subtitle,
            checked = enabled,
            onCheckedChange = onToggle,
        )
        if (enabled) {
            var showDialog by remember { mutableStateOf(false) }
            ListItem(
                headlineContent = { Text(stringResource(R.string.setting_shizuku_installer_label), style = MaterialTheme.typography.bodyMedium) },
                supportingContent = {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(installerPackageName, style = MaterialTheme.typography.bodySmall)
                        if (installerPackageName == "com.android.vending") {
                            Text(
                                text = stringResource(R.string.dialog_menu_install_source_aa_hint, "Google Play Store"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                },
                leadingContent = { Spacer(Modifier.width(32.dp)) },
                modifier = Modifier.clickable { showDialog = true },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )

            if (showDialog) {
                PackageNamePickerDialog(
                    initialValue = installerPackageName,
                    onDismiss = { showDialog = false },
                    onConfirm = { newPkg ->
                        onInstallerChange(newPkg)
                        showDialog = false
                    }
                )
            }
        }
    }
}




/**
 * Normal vs Strict, as a segmented pair rather than a switch.
 *
 * A switch labeled "strict check" said nothing about what normal was, and the pushy Scan button
 * was on regardless — including for the many users with no API key at all. Two named levels make
 * the trade explicit and let Normal actually mean "stay out of the way".
 */
@Composable
internal fun SecurityLevelSelector(
    current: SecurityLevel,
    onChange: (SecurityLevel) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            text = stringResource(R.string.setting_security_level_title),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SecurityLevel.entries.forEachIndexed { index, level ->
                SegmentedButton(
                    selected = level == current,
                    onClick = { if (level != current) onChange(level) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = SecurityLevel.entries.size,
                    ),
                    label = {
                        Text(
                            when (level) {
                                SecurityLevel.Normal -> stringResource(R.string.setting_security_normal)
                                SecurityLevel.Strict -> stringResource(R.string.setting_security_strict)
                            }
                        )
                    },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = when (current) {
                SecurityLevel.Normal -> stringResource(R.string.setting_security_normal_sub)
                SecurityLevel.Strict -> stringResource(R.string.setting_security_strict_sub)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}