package com.techfox.pixelinstaller.presentation.install.components

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.core.data.local.dataStore
import com.techfox.pixelinstaller.core.ui.component.ButtonMode
import com.techfox.pixelinstaller.core.ui.component.ExpressiveButton
import com.techfox.pixelinstaller.presentation.setting.PreferencesKeys
import com.techfox.pixelinstaller.presentation.setting.SettingActivity
import kotlinx.coroutines.launch

@Composable
fun TestOnlyPackageBanner(
    isTestOnly: Boolean,
    onChangeEngine: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (!isTestOnly) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by context.dataStore.data.collectAsState(initial = null)
    val useShizuku = prefs?.get(PreferencesKeys.USE_SHIZUKU) == true
    val useRoot = prefs?.get(PreferencesKeys.USE_ROOT) == true
    val supportsAllowTest = useShizuku || useRoot
    val allowTest = when {
        useShizuku -> prefs?.get(PreferencesKeys.SHIZUKU_ALLOW_TEST) == true
        useRoot -> prefs?.get(PreferencesKeys.ROOT_ALLOW_TEST) == true
        else -> false
    }
    val allowTestLabel = stringResource(R.string.dialog_menu_allow_test)

    val isReady = supportsAllowTest && allowTest
    val containerColor = if (isReady) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
    } else {
        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
    }
    val contentColor = if (isReady) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (isReady) Icons.Rounded.CheckCircle else Icons.Rounded.Science,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.apk_test_only_title),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor,
                    )
                    val subtitle = when {
                        isReady -> stringResource(R.string.apk_test_only_enabled_desc, allowTestLabel)
                        supportsAllowTest -> stringResource(R.string.apk_test_only_enable_desc, allowTestLabel)
                        else -> stringResource(R.string.apk_test_only_requires_privileged_desc, allowTestLabel)
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor.copy(alpha = 0.88f),
                    )
                }
                if (supportsAllowTest) {
                    Switch(
                        checked = allowTest,
                        onCheckedChange = { enabled ->
                            val key = if (useShizuku) {
                                PreferencesKeys.SHIZUKU_ALLOW_TEST
                            } else {
                                PreferencesKeys.ROOT_ALLOW_TEST
                            }
                            scope.launch {
                                context.dataStore.edit { it[key] = enabled }
                            }
                        },
                    )
                }
            }
            if (!supportsAllowTest) {
                ExpressiveButton(
                    onClick = {
                        if (onChangeEngine != null) {
                            onChangeEngine()
                        } else {
                            context.startActivity(Intent(context, SettingActivity::class.java))
                        }
                    },
                    text = stringResource(R.string.action_change_installer_engine),
                    mode = ButtonMode.FilledTonal,
                    modifier = Modifier.fillMaxWidth(),
                    height = 42.dp,
                )
            }
        }
    }
}
