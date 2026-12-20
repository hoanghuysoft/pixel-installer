package com.techfox.pixelinstaller.presentation.install.util

import android.content.Context
import android.net.Uri
import android.widget.Toast
import com.techfox.pixelinstaller.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File

object SourceFileDeleter {

    fun deleteSourceFile(context: Context, uri: Uri): Boolean {
        val staged = AppCacheManager.resolveStagedSource(uri)
        if (staged != null) {
            // Remove our staged cache copy, then delete the user's real external APK file.
            com.techfox.pixelinstaller.core.util.SourceFileDeleter.deleteSourceFile(context, uri)
            var deleted = com.techfox.pixelinstaller.core.util.SourceFileDeleter.deleteSourceFile(
                context,
                staged.originalUri,
            )
            if (!deleted && staged.resolvedPath != null) {
                deleted = com.techfox.pixelinstaller.core.util.SourceFileDeleter.deleteSourceFile(
                    context,
                    Uri.fromFile(File(staged.resolvedPath)),
                )
            }
            if (deleted) {
                AppCacheManager.forgetStagedSource(uri)
            }
            Timber.d(
                "Deleted staged=%s, originalUri=%s, resolvedPath=%s, success=%s",
                uri,
                staged.originalUri,
                staged.resolvedPath,
                deleted,
            )
            return deleted
        }
        return com.techfox.pixelinstaller.core.util.SourceFileDeleter.deleteSourceFile(context, uri)
    }

    suspend fun deleteSourceFileAndWarn(context: Context, uri: Uri) {
        val deleted = withContext(Dispatchers.IO) {
            deleteSourceFile(context, uri)
        }
        if (deleted) {
            Timber.d("Deleted source file: %s", uri)
            return
        }
        Timber.w("Failed to delete source file: %s", uri)
        withContext(Dispatchers.Main) {
            Toast.makeText(
                context,
                context.getString(R.string.install_delete_source_failed),
                Toast.LENGTH_LONG,
            ).show()
        }
    }
}
