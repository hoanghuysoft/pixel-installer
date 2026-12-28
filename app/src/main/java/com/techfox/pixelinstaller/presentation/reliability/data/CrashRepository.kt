package com.techfox.pixelinstaller.presentation.reliability.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.DropBoxManager
import com.techfox.pixelinstaller.presentation.reliability.model.AppCrashGroup
import com.techfox.pixelinstaller.presentation.reliability.model.CrashEntry
import com.techfox.pixelinstaller.presentation.reliability.model.CrashType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads the full crash history straight from the system [DropBoxManager].
 *
 * No realtime logcat tailing, no background service: the whole history is
 * read on demand whenever the user opens the Reliability tab (or pulls to refresh).
 * Requires READ_LOGS (API < 35) or READ_DROPBOX_DATA + PACKAGE_USAGE_STATS
 * (API 35+), granted once via ADB.
 */
class CrashRepository(private val context: Context) {

    private val dropboxTags: Map<String, CrashType> = mapOf(
        "data_app_crash" to CrashType.JAVA,
        "system_app_crash" to CrashType.JAVA,
        "data_app_native_crash" to CrashType.NATIVE,
        "system_app_native_crash" to CrashType.NATIVE,
        "data_app_anr" to CrashType.ANR,
        "system_app_anr" to CrashType.ANR,
    )

    suspend fun loadAll(): Result<List<CrashEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val dbm = context.getSystemService(DropBoxManager::class.java)
                ?: error("DropBoxManager unavailable")
            val entries = mutableListOf<CrashEntry>()
            var entry = dbm.getNextEntry(null, 0)
            var lastTime = -1L
            var guard = 0
            while (entry != null && guard++ < MAX_ENTRIES) {
                try {
                    val type = dropboxTags[entry.tag]
                    if (type != null) {
                        val text = entry.getText(MAX_TEXT_BYTES) ?: ""
                        parsePackageName(text)?.let { pkg ->
                            entries += CrashEntry(
                                packageName = pkg,
                                appName = pkg,
                                type = type,
                                timeMillis = entry.timeMillis,
                                text = text,
                            )
                        }
                    }
                } finally {
                    val t = entry.timeMillis
                    entry.close()
                    // getNextEntry returns entries *after* msec; bail out if
                    // time stops advancing (same-millis duplicates).
                    if (t == lastTime) break
                    lastTime = t
                    entry = dbm.getNextEntry(null, t)
                }
            }
            resolveApps(entries)
        }
    }

    private fun resolveApps(entries: List<CrashEntry>): List<CrashEntry> {
        val pm = context.packageManager
        val cache = mutableMapOf<String, Triple<String, Boolean, Boolean>>()
        return entries.map { e ->
            val (name, isSystem, isInstalled) = cache.getOrPut(e.packageName) {
                try {
                    val ai = pm.getApplicationInfo(e.packageName, 0)
                    val system = (ai.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
                    Triple(
                        pm.getApplicationLabel(ai).toString(),
                        system,
                        true,
                    )
                } catch (_: PackageManager.NameNotFoundException) {
                    Triple(e.packageName, false, false)
                }
            }
            e.copy(appName = name, isSystemApp = isSystem, isInstalled = isInstalled)
        }
    }

    companion object {
        internal const val MAX_ENTRIES = 5000
        internal const val MAX_TEXT_BYTES = 256 * 1024

        /**
         * Extracts the owning package/process from a dropbox crash entry.
         * AMS-written entries (Java/ANR) start with "Process: <pkg>"; debuggerd
         * native entries carry a "Cmdline: <pkg>" line; "Package: <pkg> v.." is
         * the fallback. Entries whose process is a raw binary path are skipped.
         */
        internal fun parsePackageName(text: String): String? {
            val firstLine = text.lineSequence().firstOrNull()?.trim() ?: return null
            if (firstLine.startsWith("Process: ")) {
                return firstLine.removePrefix("Process: ").trim()
                    .takeIf { it.isNotEmpty() && !it.startsWith("/") }
            }
            text.lineSequence()
                .firstOrNull { it.trimStart().startsWith("Cmdline:") }
                ?.let {
                    return it.trimStart().removePrefix("Cmdline:").trim()
                        .takeIf { s -> s.isNotEmpty() && !s.startsWith("/") }
                }
            text.lineSequence()
                .firstOrNull { it.trimStart().startsWith("Package:") }
                ?.let {
                    val pkg = it.trimStart().removePrefix("Package:").trim().substringBefore(' ')
                    return pkg.takeIf { s -> s.isNotEmpty() }
                }
            return null
        }

        fun groupByApp(entries: List<CrashEntry>): List<AppCrashGroup> =
            entries.groupBy { it.packageName }
                .map { (pkg, list) ->
                    val sorted = list.sortedByDescending { it.timeMillis }
                    AppCrashGroup(
                        packageName = pkg,
                        appName = sorted.first().appName,
                        crashes = sorted,
                    )
                }
                .sortedByDescending { it.lastCrashTime }
    }
}
