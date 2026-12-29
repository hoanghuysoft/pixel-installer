package com.techfox.pixelinstaller.updater.presentation

import com.techfox.pixelinstaller.updater.domain.model.TrackedApp
import com.techfox.pixelinstaller.updater.domain.model.UpdateSourceType
import org.junit.Assert.assertEquals
import org.junit.Test

class UpdatesUiStateTest {

    private val sampleApps = listOf(
        TrackedApp(
            packageName = "com.example.installed",
            appName = "Installed App",
            sourceType = UpdateSourceType.GITHUB,
            sourceUrl = "https://github.com/example/installed",
            currentVersionName = "1.0.0",
            currentVersionCode = 1L,
            latestVersionName = "1.1.0",
            latestDownloadUrl = "https://example.com/app.apk",
        ),
        TrackedApp(
            packageName = "com.example.notinstalled",
            appName = "Not Installed App",
            sourceType = UpdateSourceType.GITHUB,
            sourceUrl = "https://github.com/example/notinstalled",
            currentVersionName = "Not Installed",
            currentVersionCode = 0L,
            latestVersionName = "2.0.0",
            latestDownloadUrl = "https://example.com/app2.apk",
        ),
        TrackedApp(
            packageName = "com.example.blankversion",
            appName = "Blank Version App",
            sourceType = UpdateSourceType.GITHUB,
            sourceUrl = "https://github.com/example/blank",
            currentVersionName = "",
            currentVersionCode = 0L,
            latestVersionName = "3.0.0",
        ),
    )

    @Test
    fun `default selectedCategory opens Installed tab`() {
        val state = UpdatesUiState(trackedApps = sampleApps)
        assertEquals(UpdatesUiState.CATEGORY_INSTALLED, state.selectedCategory)
        assertEquals(listOf("com.example.installed"), state.filteredApps.map { it.packageName })
        assertEquals(1, state.installedCount)
        assertEquals(2, state.notInstalledCount)
    }

    @Test
    fun `not installed tab returns only non-installed tracked apps`() {
        val state = UpdatesUiState(trackedApps = sampleApps)
        assertEquals(
            listOf("com.example.blankversion", "com.example.notinstalled"),
            state.filteredAppsFor(UpdatesUiState.CATEGORY_NOT_INSTALLED).map { it.packageName },
        )
        assertEquals(
            listOf("com.example.installed", "com.example.blankversion", "com.example.notinstalled"),
            state.filteredAppsFor(null).map { it.packageName },
        )
    }

    @Test
    fun `recentlyAddedPackages float to the top in recency order`() {
        val state = UpdatesUiState(
            trackedApps = sampleApps,
            sortOption = AppSortOption.NAME_ASC,
            recentlyAddedPackages = listOf("com.example.notinstalled", "com.example.installed"),
        )
        assertEquals(
            listOf("com.example.notinstalled", "com.example.installed", "com.example.blankversion"),
            state.filteredAppsFor(null).map { it.packageName },
        )
    }
}
