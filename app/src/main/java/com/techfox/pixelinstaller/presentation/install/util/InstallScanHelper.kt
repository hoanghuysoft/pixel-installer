package com.techfox.pixelinstaller.presentation.install.util

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.techfox.pixelinstaller.BuildConfig
import com.techfox.pixelinstaller.presentation.install.ApkScanCache
import com.techfox.pixelinstaller.presentation.install.ApkScanner
import com.techfox.pixelinstaller.presentation.install.FoundPackageFile
import com.techfox.pixelinstaller.presentation.install.ScanState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object InstallScanHelper {

    suspend fun performDeviceScan(
        context: Context,
        onProgress: (status: String, foundCount: Int, progress: Float?) -> Unit = { _, _, _ -> },
    ): ScanState {
        if (!ApkScanner.hasAllFilesAccess(context)) {
            return ScanState.PermissionNeeded
        }
        val results = try {
            ApkScanner.scan(context, onProgress)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            emptyList()
        }
        return ScanState.Ready(results)
    }

    suspend fun streamDeviceScan(
        context: Context,
        onState: (ScanState) -> Unit,
    ) {
        if (!ApkScanner.hasAllFilesAccess(context)) {
            onState(ScanState.PermissionNeeded)
            return
        }
        try {
            ApkScanner.scanProgressive(context) { files, status, progress, isDone ->
                if (files.isEmpty() && !isDone) {
                    onState(ScanState.Scanning(status = status, foundCount = 0, progress = progress))
                } else {
                    onState(
                        ScanState.Ready(
                            files = files,
                            isRefreshing = !isDone,
                            status = status,
                            progress = progress,
                        ),
                    )
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            onState(ScanState.Ready(emptyList()))
        }
    }

    fun resolveUriForFile(context: Context, file: File): Uri {
        return runCatching {
            FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.fileprovider", file)
        }.getOrElse { Uri.fromFile(file) }
    }

    fun collectUrisFromScan(context: Context, found: List<FoundPackageFile>): List<Uri> {
        return found.mapNotNull { entry ->
            val f = File(entry.path)
            if (!f.exists()) return@mapNotNull null
            resolveUriForFile(context, f)
        }
    }

    suspend fun deleteFoundFiles(files: List<FoundPackageFile>) = withContext(Dispatchers.IO) {
        files.forEach { entry ->
            runCatching { File(entry.path).delete() }
            if (!entry.originalPath.isNullOrBlank() && entry.originalPath != entry.path) {
                runCatching { File(entry.originalPath).delete() }
            }
        }
        ApkScanCache.invalidatePaths(files.flatMap { listOfNotNull(it.path, it.originalPath) })
    }
}
