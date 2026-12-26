package com.techfox.pixelinstaller.presentation.manage.export

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.techfox.pixelinstaller.R
import com.techfox.pixelinstaller.domain.model.InstalledApp
import com.techfox.pixelinstaller.presentation.manage.PrivilegedActionResult
import com.techfox.pixelinstaller.presentation.setting.security.util.SystemInstallerManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class DebloatPreset(
    val device: String,
    val sdkInt: Int,
    val createdAt: Long,
    val disabledPackages: List<String>,
    val uninstalledPackages: List<String>,
) {
    val allPackages: List<String> get() = (disabledPackages + uninstalledPackages).distinct()
}

enum class DebloatApplyAction {
    Disable,
    UninstallForUser0,
    Restore,
}

object DebloatPresetManager {

    private val CORE_PROTECTED_PACKAGES = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.providers.settings",
    ) + SystemInstallerManager.SYSTEM_INSTALLER_PACKAGES

    fun exportPresetJson(
        apps: List<InstalledApp>,
        uninstalledPackages: List<String> = emptyList(),
        createdAtMillis: Long = System.currentTimeMillis(),
        deviceLabel: String = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
        sdkInt: Int = Build.VERSION.SDK_INT,
    ): String {
        val disabled = apps.filter { !it.enabled }.map { it.packageName }.sorted()
        val uninstalled = uninstalledPackages.distinct().sorted()
        return JSONObject().apply {
            put("schema", "universal_installer_debloat_preset_v1")
            put("device", deviceLabel)
            put("sdkInt", sdkInt)
            put("createdAt", createdAtMillis)
            put("disabledPackages", JSONArray(disabled))
            put("uninstalledPackages", JSONArray(uninstalled))
        }.toString(2)
    }

    fun parsePresetJson(raw: String): Result<DebloatPreset> = runCatching {
        val obj = JSONObject(raw)
        val disabled = obj.optJSONArray("disabledPackages").toStringList()
        val uninstalled = obj.optJSONArray("uninstalledPackages").toStringList()
        val genericPackages = obj.optJSONArray("packages").toStringList()
        val mergedDisabled = (disabled + genericPackages).distinct()
        require(mergedDisabled.isNotEmpty() || uninstalled.isNotEmpty()) {
            "Preset contains no packages"
        }
        DebloatPreset(
            device = obj.optString("device", ""),
            sdkInt = obj.optInt("sdkInt", 0),
            createdAt = obj.optLong("createdAt", 0L),
            disabledPackages = mergedDisabled,
            uninstalledPackages = uninstalled,
        )
    }

    fun protectedPackages(context: Context): Set<String> {
        val homePkg = runCatching {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            resolved?.activityInfo?.packageName
        }.getOrNull()
        return buildSet {
            addAll(CORE_PROTECTED_PACKAGES)
            add(context.packageName)
            if (!homePkg.isNullOrBlank()) add(homePkg)
        }
    }

    /**
     * Applying a debloat preset (disable / uninstall-for-user-0 / restore)
     * required a Root/Shizuku backend, which no longer exists. The preset
     * JSON import/export above is unaffected; applying always reports the
     * privileged backend as unavailable.
     */
    suspend fun applyPreset(
        context: Context,
        packages: List<String>,
        action: DebloatApplyAction,
    ): PrivilegedActionResult {
        val protected = protectedPackages(context)
        val safePackages = packages.filter { it !in protected && it.matches(Regex("^[A-Za-z0-9._]+$")) }
        if (safePackages.isEmpty()) {
            return PrivilegedActionResult.Failure(context.getString(R.string.debloat_no_eligible_packages))
        }
        return PrivilegedActionResult.Failure(context.getString(R.string.manage_privileged_unavailable))
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList(length()) {
            for (i in 0 until length()) {
                optString(i).trim().takeIf { it.isNotEmpty() }?.let { add(it) }
            }
        }
    }
}
