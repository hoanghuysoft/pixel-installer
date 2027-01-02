package com.techfox.pixelinstaller.updater.worker

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.work.WorkManager
import com.techfox.pixelinstaller.core.data.local.SharedPrefsKeys
import com.techfox.pixelinstaller.core.data.local.dataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Shared helpers for querying and updating the periodic background update-check
 * schedule so [com.techfox.pixelinstaller.updater.presentation.UpdatesViewModel]
 * stays compact and focused on UI state orchestration.
 */
object UpdateCheckScheduleHelper {

    suspend fun queryNextScheduledRunMillis(context: Context): Long? =
        runCatching {
            withContext(Dispatchers.IO) {
                WorkManager.getInstance(context)
                    .getWorkInfosForUniqueWork(PeriodicUpdateCheckWorker.WORK_NAME)
                    .get()
                    .firstOrNull { !it.state.isFinished }
                    ?.nextScheduleTimeMillis
                    ?.takeIf { it > 0L && it != Long.MAX_VALUE }
            }
        }.getOrNull()

    suspend fun saveAndSync(
        context: Context,
        enabled: Boolean,
        intervalHours: Long,
        wifiOnly: Boolean,
        notificationsEnabled: Boolean,
    ): Long {
        val persistedInterval = if (enabled) intervalHours.coerceAtLeast(6L) else 0L
        context.dataStore.edit { prefs ->
            prefs[SharedPrefsKeys.UPDATE_CHECK_INTERVAL_HOURS] = persistedInterval.toString()
            prefs[SharedPrefsKeys.UPDATE_CHECK_WIFI_ONLY] = wifiOnly
            prefs[SharedPrefsKeys.UPDATE_CHECK_NOTIFICATIONS_ENABLED] = notificationsEnabled
        }
        PeriodicUpdateCheckWorker.syncScheduleFromPreferences(context, replaceExisting = true)
        return persistedInterval
    }

    suspend fun recordSuccessfulCheck(context: Context) {
        context.dataStore.edit { prefs ->
            prefs[SharedPrefsKeys.UPDATE_CHECK_LAST_SUCCESS_AT] = System.currentTimeMillis()
        }
    }

    data class UpdateCheckPrefs(
        val intervalHours: Long,
        val wifiOnly: Boolean,
        val notificationsEnabled: Boolean,
        val lastSuccessfulCheckAt: Long,
    )

    fun readPrefs(prefs: androidx.datastore.preferences.core.Preferences): UpdateCheckPrefs =
        UpdateCheckPrefs(
            intervalHours = PeriodicUpdateCheckWorker.parseIntervalHours(
                prefs[SharedPrefsKeys.UPDATE_CHECK_INTERVAL_HOURS]
            ),
            wifiOnly = prefs[SharedPrefsKeys.UPDATE_CHECK_WIFI_ONLY] ?: false,
            notificationsEnabled = prefs[SharedPrefsKeys.UPDATE_CHECK_NOTIFICATIONS_ENABLED] ?: true,
            lastSuccessfulCheckAt = prefs[SharedPrefsKeys.UPDATE_CHECK_LAST_SUCCESS_AT] ?: 0L,
        )

    fun resolveCategoryAfterAdd(
        currentCategory: String?,
        app: com.techfox.pixelinstaller.updater.domain.model.TrackedApp,
    ): String? {
        if (currentCategory == null) return null
        val state = com.techfox.pixelinstaller.updater.presentation.UpdatesUiState
        return when (currentCategory) {
            state.CATEGORY_INSTALLED -> if (app.isInstalled) currentCategory else state.CATEGORY_NOT_INSTALLED
            state.CATEGORY_NOT_INSTALLED -> if (!app.isInstalled) currentCategory else state.CATEGORY_INSTALLED
            state.CATEGORY_UPDATES -> when {
                app.hasUpdate -> currentCategory
                app.isInstalled -> state.CATEGORY_INSTALLED
                else -> state.CATEGORY_NOT_INSTALLED
            }
            else -> when {
                app.category?.equals(currentCategory, ignoreCase = true) == true -> currentCategory
                app.isInstalled -> state.CATEGORY_INSTALLED
                else -> state.CATEGORY_NOT_INSTALLED
            }
        }
    }
}
