package com.techfox.pixelinstaller.presentation.setting.permissions

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.presentation.reliability.util.CrashPermissionsHelper
import com.techfox.pixelinstaller.presentation.setting.components.SettingsCardGroup
import com.techfox.pixelinstaller.presentation.setting.components.SettingsNavRow
import com.techfox.pixelinstaller.presentation.setting.components.matchesQuery

internal fun LazyListScope.reliabilitySettingsHubItem(
    q: String,
    context: Context,
) {
    item(key = "hub_reliability") {
        val sectionTitle = stringResource(R.string.setting_section_reliability)
        val permsTitle = stringResource(R.string.setting_reliability_perms_title)
        val lifecycleOwner = LocalLifecycleOwner.current
        var granted by remember { mutableIntStateOf(CrashPermissionsHelper.grantedCount(context)) }
        val total = CrashPermissionsHelper.REQUIRED.size

        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    granted = CrashPermissionsHelper.grantedCount(context)
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        val permsSub = if (granted >= total) {
            stringResource(R.string.setting_reliability_perms_summary_ok, granted, total)
        } else {
            stringResource(R.string.setting_reliability_perms_summary_missing, granted, total)
        }

        val rows = buildList<@Composable () -> Unit> {
            if (
                matchesQuery(
                    q,
                    listOf(
                        sectionTitle,
                        permsTitle,
                        permsSub,
                        "reliability crash logcat dropbox read_logs read_dropbox_data package_usage_stats adb permissions anr native java",
                    ),
                )
            ) {
                add {
                    SettingsNavRow(
                        title = permsTitle,
                        subtitle = permsSub,
                        icon = Icons.Rounded.HealthAndSafety,
                        onClick = {
                            context.startActivity(
                                Intent(context, ReliabilityPermissionsActivity::class.java),
                            )
                        },
                    )
                }
            }
        }
        SettingsCardGroup(
            title = sectionTitle,
            items = rows,
        )
    }
}
