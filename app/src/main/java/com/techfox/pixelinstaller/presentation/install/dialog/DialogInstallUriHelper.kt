package com.techfox.pixelinstaller.presentation.install.dialog

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.techfox.pixelinstaller.presentation.install.util.AppCacheManager
import com.techfox.pixelinstaller.presentation.install.InstallViewModel
import com.techfox.pixelinstaller.presentation.install.util.InstallApkSplitsHelper
import com.techfox.pixelinstaller.util.extension.getDisplayName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object DialogInstallUriHelper {

    fun collectIncomingUris(source: Intent?): List<Uri> {
        if (source == null) return emptyList()
        val out = mutableListOf<Uri>()

        // 1. Data URI (VIEW / INSTALL_PACKAGE)
        source.data?.takeIf { isPotentiallySupportedUri(it) }?.let(out::add)

        // 2. EXTRA_STREAM or EXTRA_TEXT (SEND / SEND_MULTIPLE)
        @Suppress("DEPRECATION")
        when (source.action) {
            Intent.ACTION_SEND -> {
                (source.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri)
                    ?.takeIf { isPotentiallySupportedUri(it) }
                    ?.let(out::add)

                val text = source.getStringExtra(Intent.EXTRA_TEXT)?.trim()
                if (!text.isNullOrBlank()) {
                    extractHttpUrl(text)?.let { runCatching { Uri.parse(it) }.getOrNull() }?.let(out::add)
                }
            }
            Intent.ACTION_SEND_MULTIPLE ->
                source.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
                    ?.filterNotNull()
                    ?.filter { isPotentiallySupportedUri(it) }
                    ?.let(out::addAll)
        }

        // 3. ClipData (Alternative for some file managers and browser link shares)
        source.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) {
                val item = clip.getItemAt(i)
                val u = item.uri
                if (u != null && isPotentiallySupportedUri(u)) {
                    out.add(u)
                } else {
                    val text = item.text?.toString()?.trim()
                    if (!text.isNullOrBlank()) {
                        extractHttpUrl(text)?.let { runCatching { Uri.parse(it) }.getOrNull() }?.let(out::add)
                    }
                }
            }
        }

        return out.distinct()
    }

    private fun extractHttpUrl(text: String): String? {
        val trimmed = text.trim()
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return trimmed.substringBefore(' ').substringBefore('\n')
        }
        val match = HTTP_URL_REGEX.find(trimmed) ?: return null
        return match.value
    }

    private val HTTP_URL_REGEX = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)

    private fun isSupportedScheme(scheme: String?): Boolean =
        scheme == "content" || scheme == "file" || scheme == "http" || scheme == "https"

    private fun isPotentiallySupportedUri(uri: Uri): Boolean {
        if (!isSupportedScheme(uri.scheme)) return false
        if (uri.scheme == "http" || uri.scheme == "https") return true
        val segment = uri.lastPathSegment ?: uri.path.orEmpty()
        val ext = segment.substringAfterLast('.', "").lowercase()
        if (ext.isNotEmpty() && com.techfox.pixelinstaller.presentation.install.util.PackageFileFilter.isKnownNonPackageExtension(ext)) {
            return false
        }
        return true
    }

    fun forwardIncomingUris(source: Intent?, target: Intent) {
        if (source == null) return
        val uris = collectIncomingUris(source)
        if (uris.isEmpty()) return
        if (uris.size == 1) {
            target.data = uris.first()
        } else {
            val clip = ClipData.newRawUri("", uris.first())
            for (i in 1 until uris.size) {
                clip.addItem(ClipData.Item(uris[i]))
            }
            target.clipData = clip
        }
        target.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    suspend fun parseAndPush(
        context: Context,
        uri: Uri,
        viewModel: InstallViewModel,
        onDownloadProgress: ((com.techfox.pixelinstaller.core.network.DownloadProgress) -> Unit)? = null,
    ) {
        val originalDisplayName = context.contentResolver.getDisplayName(uri).ifBlank {
            uri.lastPathSegment?.substringAfterLast('/') ?: "package.apk"
        }

        val targetUri = if (uri.scheme == "http" || uri.scheme == "https") {
            val downloader = com.techfox.pixelinstaller.core.network.NetworkApkDownloader(context)
            when (val result = downloader.download(uri.toString(), onDownloadProgress ?: {})) {
                is com.techfox.pixelinstaller.core.network.DownloadResult.Success -> {
                    Uri.fromFile(result.file)
                }
                is com.techfox.pixelinstaller.core.network.DownloadResult.Error -> {
                    throw java.io.IOException(result.message, result.throwable)
                }
                com.techfox.pixelinstaller.core.network.DownloadResult.Cancelled -> {
                    return
                }
            }
        } else if (uri.scheme == "content" && !isAppInternalUri(context, uri)) {
            AppCacheManager.stageExternalUri(context, uri, originalDisplayName) ?: uri
        } else {
            uri
        }

        val displayName = if (targetUri.scheme == "file") {
            originalDisplayName
        } else {
            context.contentResolver.getDisplayName(targetUri).ifBlank { originalDisplayName }
        }

        viewModel.setPendingOriginalUri(targetUri)

        if (!com.techfox.pixelinstaller.presentation.install.util.PackageFileFilter.isSupportedPackage(context, targetUri, displayName)) {
            withContext(Dispatchers.Main) {
                android.widget.Toast.makeText(
                    context,
                    context.getString(com.techfox.pixelinstaller.R.string.install_unsupported_file),
                    android.widget.Toast.LENGTH_LONG,
                ).show()
            }
            viewModel.dialogParseFailed(context.getString(com.techfox.pixelinstaller.R.string.install_unsupported_file))
            return
        }

        val rawExt = displayName.substringAfterLast('.', "").lowercase()
        val ext = if (com.techfox.pixelinstaller.presentation.install.util.PackageFileFilter.isSupportedExtension(rawExt)) rawExt else "apk"
        val splitProvider = runCatching {
            InstallApkSplitsHelper.buildSplitProvider(context, targetUri, ext)
        }.getOrElse { e ->
            viewModel.dialogParseFailed(e.message ?: context.getString(com.techfox.pixelinstaller.R.string.dialog_parse_failed_text))
            return
        }
        viewModel.parseApkInfo(context, targetUri, splitProvider, displayName)
    }

    private fun isAppInternalUri(context: Context, uri: Uri): Boolean {
        val authority = uri.authority ?: return false
        return authority == "${context.packageName}.fileprovider"
    }

    suspend fun parseAndPushFile(
        context: Context,
        file: java.io.File,
        fileName: String,
        viewModel: InstallViewModel,
    ) {
        val targetUri = Uri.fromFile(file)
        viewModel.setPendingOriginalUri(targetUri)

        if (!com.techfox.pixelinstaller.presentation.install.util.PackageFileFilter.isSupportedPackageFile(file, fileName)) {
            withContext(Dispatchers.Main) {
                android.widget.Toast.makeText(
                    context,
                    context.getString(com.techfox.pixelinstaller.R.string.install_unsupported_file),
                    android.widget.Toast.LENGTH_LONG,
                ).show()
            }
            viewModel.dialogParseFailed(context.getString(com.techfox.pixelinstaller.R.string.install_unsupported_file))
            return
        }

        val rawExt = fileName.substringAfterLast('.', "").lowercase()
        val ext = if (com.techfox.pixelinstaller.presentation.install.util.PackageFileFilter.isSupportedExtension(rawExt)) rawExt else "apk"
        val splitProvider = runCatching {
            InstallApkSplitsHelper.buildSplitProvider(context, targetUri, ext)
        }.getOrElse { e ->
            viewModel.dialogParseFailed(e.message ?: context.getString(com.techfox.pixelinstaller.R.string.dialog_parse_failed_text))
            return
        }
        viewModel.parseApkInfo(context, targetUri, splitProvider, fileName)
    }
}
