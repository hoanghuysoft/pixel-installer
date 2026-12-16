package com.techfox.pixelinstaller.data

import com.techfox.pixelinstaller.domain.backup.TrackedAppBackupDto
import com.techfox.pixelinstaller.domain.backup.TrackedAppsBackupDataSource

class NoOpTrackedAppsBackupDataSource : TrackedAppsBackupDataSource {
    override fun isAvailable(): Boolean = false
    override suspend fun getTrackedApps(): List<TrackedAppBackupDto> = emptyList()
    override suspend fun restoreTrackedApps(apps: List<TrackedAppBackupDto>): Int = 0
}
