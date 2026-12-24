package com.techfox.pixelinstaller.updater.domain.provider

import com.techfox.pixelinstaller.updater.domain.model.ReleaseDetails

interface UpdateSourceProvider {
    fun canHandle(url: String): Boolean

    /**
     * Fetches the latest release information from [url].
     * Returns null in Result if HTTP 304 Not Modified (eTag matched).
     */
    suspend fun fetchLatestRelease(
        url: String,
        includePrereleases: Boolean = false,
        eTag: String? = null,
        apiToken: String? = null,
        assetFilterRegex: String? = null,
    ): Result<ReleaseDetails?>
}
