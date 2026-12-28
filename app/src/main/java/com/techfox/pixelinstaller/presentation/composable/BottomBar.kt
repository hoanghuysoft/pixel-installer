package com.techfox.pixelinstaller.presentation.composable

import android.app.Activity
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.MoveToInbox
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarDefaults
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.techfox.pixelinstaller.core.R as CoreR
import com.techfox.pixelinstaller.core.data.local.SharedPrefsKeys
import com.techfox.pixelinstaller.core.data.local.dataStore
import com.techfox.pixelinstaller.core.util.InstallationSourceHelper
import com.techfox.pixelinstaller.BuildConfig
import com.techfox.pixelinstaller.presentation.install.InstallActivity
import com.techfox.pixelinstaller.presentation.manage.ManageActivity
import com.techfox.pixelinstaller.presentation.reliability.ReliabilityActivity
import com.techfox.pixelinstaller.presentation.setting.SettingActivity
import com.techfox.pixelinstaller.updater.data.repo.AppUpdateRepository
import com.techfox.pixelinstaller.updater.presentation.UpdatesActivity
import com.techfox.pixelinstaller.util.extension.disableSceneTransition
import org.koin.java.KoinJavaComponent

internal object HiddenTabsCache {
    @Volatile
    var current: Set<String> = emptySet()
}

enum class BottomBarItem(
    val activityClass: Class<*>?,
    val label: Int,
    val icon: ImageVector,
    val isAlwaysVisible: Boolean = false,
) {
    Install(
        activityClass = InstallActivity::class.java,
        label = CoreR.string.nav_install,
        icon = Icons.Rounded.MoveToInbox,
        isAlwaysVisible = true,
    ),
    Updates(
        activityClass = UpdatesActivity::class.java,
        label = CoreR.string.nav_updates,
        icon = Icons.Rounded.RocketLaunch,
    ),
    Manage(
        activityClass = ManageActivity::class.java,
        label = CoreR.string.nav_manage,
        icon = Icons.Rounded.Apps,
    ),
    Reliability(
        activityClass = ReliabilityActivity::class.java,
        label = CoreR.string.nav_reliability,
        icon = Icons.Rounded.HealthAndSafety,
    ),
    Settings(
        activityClass = SettingActivity::class.java,
        label = CoreR.string.nav_settings,
        icon = Icons.Rounded.Settings,
        isAlwaysVisible = true,
    );
}

@Composable
fun BottomBar(
    currentTab: BottomBarItem,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val itemColors = ShortNavigationBarItemDefaults.colors(
        selectedIconColor = colors.onPrimaryContainer,
        selectedTextColorTopIconPosition = colors.primary,
        selectedIndicatorColor = colors.primaryContainer,
        unselectedIconColor = colors.onSurfaceVariant,
        unselectedTextColor = colors.onSurfaceVariant,
    )

    val updateCount by produceState(initialValue = 0) {
        runCatching {
            val repo = KoinJavaComponent.get<AppUpdateRepository>(AppUpdateRepository::class.java)
            repo.getUpdateCount().collect { value = it }
        }
    }

    val hiddenTabs by produceState(initialValue = HiddenTabsCache.current, context) {
        runCatching {
            context.dataStore.data.collect { prefs ->
                val tabs = prefs[com.techfox.pixelinstaller.presentation.setting.PreferencesKeys.HIDDEN_BOTTOM_TABS] ?: emptySet()
                HiddenTabsCache.current = tabs
                value = tabs
            }
        }
    }

    val destinations = remember(hiddenTabs, currentTab) {
        BottomBarItem.entries.filter {
            it.activityClass != null && (it.isAlwaysVisible || it == currentTab || it.name !in hiddenTabs)
        }
    }

    val isAmoled = colors.background == Color.Black && colors.surface == Color.Black

    ShortNavigationBar(
        containerColor = if (isAmoled) Color.Black else ShortNavigationBarDefaults.containerColor,
    ) {
        destinations.forEach { destination ->
            val isSelected = currentTab == destination
            ShortNavigationBarItem(
                selected = isSelected,
                colors = itemColors,
                onClick = {
                    if (!isSelected && destination.activityClass != null) {
                        val intent = Intent(context, destination.activityClass).apply {
                            flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_NO_ANIMATION
                        }
                        context.startActivity(intent)
                        (context as? Activity)?.disableSceneTransition()
                    }
                },
                icon = {
                    val badgeCount = when (destination) {
                        BottomBarItem.Updates -> updateCount
                        else -> 0
                    }
                    if (badgeCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge {
                                    Text(if (badgeCount > 99) "99+" else badgeCount.toString())
                                }
                            }
                        ) {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = stringResource(destination.label),
                            )
                        }
                    } else {
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = stringResource(destination.label),
                        )
                    }
                },
                label = {
                    Text(
                        text = stringResource(destination.label),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}