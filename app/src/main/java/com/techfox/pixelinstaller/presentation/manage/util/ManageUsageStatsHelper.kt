package com.techfox.pixelinstaller.presentation.manage.util

import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager
import com.techfox.pixelinstaller.presentation.manage.StorageBreakdown
import com.techfox.pixelinstaller.presentation.manage.UsageBucket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.util.Calendar

object ManageUsageStatsHelper {

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val pkg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) context.opPackageName else context.packageName
        // checkOpNoThrow is undeprecated since API 36 and has existed since API 19,
        // so it can replace unsafeCheckOpNoThrow unconditionally (minSdk 24).
        val mode = appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            pkg,
        )
        return when (mode) {
            AppOpsManager.MODE_ALLOWED -> true
            AppOpsManager.MODE_DEFAULT -> context.checkSelfPermission(
                android.Manifest.permission.PACKAGE_USAGE_STATS,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            else -> false
        }
    }

    suspend fun queryUsageBuckets(context: Context, packageName: String): List<UsageBucket> = withContext(Dispatchers.IO) {
        if (!hasUsageAccess(context)) return@withContext emptyList()
        try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val now = System.currentTimeMillis()
            val cal = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val todayStart = cal.timeInMillis
            val dayMs = 24L * 60 * 60 * 1000
            val sevenAgo = todayStart - 6L * dayMs
            val raw = usm.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                sevenAgo,
                now,
            ) ?: return@withContext emptyList()
            val buckets = LongArray(7)
            for (row in raw) {
                if (row.packageName != packageName) continue
                val rowStart = row.firstTimeStamp
                val idx = ((rowStart - sevenAgo) / dayMs).toInt().coerceIn(0, 6)
                buckets[idx] += row.totalTimeInForeground
            }
            (0 until 7).map { i ->
                UsageBucket(
                    dayStartMillis = sevenAgo + i * dayMs,
                    foregroundMillis = buckets[i],
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    internal fun fromRawStorageStats(
        appBytes: Long,
        rawDataBytes: Long,
        cacheBytes: Long,
    ): StorageBreakdown {
        val safeApp = appBytes.coerceAtLeast(0L)
        val safeCache = cacheBytes.coerceAtLeast(0L)
        val safeRawData = rawDataBytes.coerceAtLeast(0L)
        val userData = (safeRawData - safeCache).coerceAtLeast(0L)
        return StorageBreakdown(
            appBytes = safeApp,
            dataBytes = userData,
            cacheBytes = safeCache,
        )
    }

    /**
     * Queries total storage bytes for [packageName].
     * Returns `-1L` specifically on [SecurityException] so batch callers can stop probing
     * non-self packages once permission denial is confirmed.
     */
    @androidx.annotation.RequiresApi(Build.VERSION_CODES.O)
    fun queryTotalStorageBytesOrDenied(
        ssm: StorageStatsManager,
        packageName: String,
        storageUuid: java.util.UUID?,
        userHandle: android.os.UserHandle,
    ): Long {
        val primaryUuid = storageUuid ?: StorageManager.UUID_DEFAULT
        return try {
            val stats = ssm.queryStatsForPackage(primaryUuid, packageName, userHandle)
            fromRawStorageStats(
                appBytes = stats.appBytes,
                rawDataBytes = stats.dataBytes,
                cacheBytes = stats.cacheBytes,
            ).totalBytes
        } catch (_: SecurityException) {
            -1L
        } catch (e: Exception) {
            if (primaryUuid != StorageManager.UUID_DEFAULT) {
                return try {
                    val stats = ssm.queryStatsForPackage(StorageManager.UUID_DEFAULT, packageName, userHandle)
                    fromRawStorageStats(
                        appBytes = stats.appBytes,
                        rawDataBytes = stats.dataBytes,
                        cacheBytes = stats.cacheBytes,
                    ).totalBytes
                } catch (_: SecurityException) {
                    -1L
                } catch (fallbackErr: Exception) {
                    Timber.w(fallbackErr, "queryStatsForPackage fallback failed for %s", packageName)
                    0L
                }
            }
            Timber.w(e, "queryStatsForPackage failed for %s", packageName)
            0L
        }
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.O)
    fun queryTotalStorageBytes(
        ssm: StorageStatsManager,
        packageName: String,
        storageUuid: java.util.UUID?,
        userHandle: android.os.UserHandle,
    ): Long = queryTotalStorageBytesOrDenied(ssm, packageName, storageUuid, userHandle).coerceAtLeast(0L)

    suspend fun queryStorageStats(context: Context, packageName: String): StorageBreakdown? = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return@withContext null
        val ssm = context.getSystemService(StorageStatsManager::class.java)
            ?: return@withContext null
        val primaryUuid = runCatching {
            context.packageManager.getApplicationInfo(packageName, 0).storageUuid
        }.getOrNull() ?: StorageManager.UUID_DEFAULT
        val userHandle = Process.myUserHandle()
        try {
            val stats = ssm.queryStatsForPackage(primaryUuid, packageName, userHandle)
            fromRawStorageStats(
                appBytes = stats.appBytes,
                rawDataBytes = stats.dataBytes,
                cacheBytes = stats.cacheBytes,
            )
        } catch (_: SecurityException) {
            null
        } catch (e: Exception) {
            if (primaryUuid != StorageManager.UUID_DEFAULT) {
                return@withContext runCatching {
                    val stats = ssm.queryStatsForPackage(StorageManager.UUID_DEFAULT, packageName, userHandle)
                    fromRawStorageStats(
                        appBytes = stats.appBytes,
                        rawDataBytes = stats.dataBytes,
                        cacheBytes = stats.cacheBytes,
                    )
                }.getOrNull()
            }
            Timber.w(e, "queryStorageStats failed for %s", packageName)
            null
        }
    }

    fun queryLastUsedMap(context: Context): Map<String, Long> {
        if (!hasUsageAccess(context)) return emptyMap()
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val now = System.currentTimeMillis()
            val yearAgo = now - 365L * 24 * 60 * 60 * 1000
            val stats = usm.queryUsageStats(
                UsageStatsManager.INTERVAL_YEARLY, yearAgo, now
            ) ?: return emptyMap()
            val map = HashMap<String, Long>(stats.size)
            for (s in stats) {
                val t = s.lastTimeUsed
                if (t <= 0L) continue
                val prev = map[s.packageName] ?: 0L
                if (t > prev) map[s.packageName] = t
            }
            map
        } catch (e: Exception) {
            Timber.w(e, "queryUsageStats failed")
            emptyMap()
        }
    }
}
