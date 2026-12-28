package com.techfox.pixelinstaller.presentation.reliability.util

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.techfox.pixelinstaller.presentation.manage.util.ManageUsageStatsHelper

object CrashPermissionsHelper {
    const val READ_LOGS = "android.permission.READ_LOGS"
    const val READ_DROPBOX_DATA = "android.permission.READ_DROPBOX_DATA"
    const val PACKAGE_USAGE_STATS = "android.permission.PACKAGE_USAGE_STATS"

    data class PermInfo(
        val permission: String,
        val shortName: String,
        val isUsageAccess: Boolean = false,
    )

    data class PermStatus(
        val info: PermInfo,
        val granted: Boolean,
        val adbCommand: String,
    )

    val REQUIRED = listOf(
        PermInfo(READ_LOGS, "READ_LOGS"),
        PermInfo(READ_DROPBOX_DATA, "READ_DROPBOX_DATA"),
        PermInfo(PACKAGE_USAGE_STATS, "PACKAGE_USAGE_STATS", isUsageAccess = true),
    )

    fun isGranted(context: Context, permission: String): Boolean {
        if (permission == PACKAGE_USAGE_STATS) {
            return ManageUsageStatsHelper.hasUsageAccess(context) ||
                ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        }
        return ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun getStatuses(context: Context): List<PermStatus> = REQUIRED.map { info ->
        PermStatus(
            info = info,
            granted = isGranted(context, info.permission),
            adbCommand = adbCommand(context.packageName, info.permission),
        )
    }

    fun grantedCount(context: Context): Int =
        REQUIRED.count { isGranted(context, it.permission) }

    fun adbCommand(packageName: String, permission: String): String =
        "adb shell pm grant $packageName $permission"

    fun allAdbCommands(packageName: String): String =
        REQUIRED.joinToString("\n") { adbCommand(packageName, it.permission) }
}
