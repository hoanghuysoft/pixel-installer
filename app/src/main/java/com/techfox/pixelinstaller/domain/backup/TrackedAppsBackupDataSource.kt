package com.techfox.pixelinstaller.domain.backup

interface TrackedAppsBackupDataSource {
    fun isAvailable(): Boolean
    suspend fun getTrackedApps(): List<TrackedAppBackupDto>
    suspend fun restoreTrackedApps(apps: List<TrackedAppBackupDto>): Int
}
