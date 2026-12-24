package com.techfox.pixelinstaller.domain.keystore

import android.content.Context
import android.net.Uri
import com.android.apksig.ApkSigner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.util.UUID

data class ResignedApkResult(
    val signedUris: List<Uri>,
    val cacheDir: File,
)

/**
 * Re-signs one or more APK files into a temporary directory under `cacheDir/resigned_apks/`.
 *
 * The resulting APKs are strictly cache artifacts and must be cleaned up via [deleteResignedCache]
 * once the install finishes (succeeded, failed, or cancelled), regardless of whether the user
 * enabled "Delete original APK after install".
 */
object ApkResigner {
    private const val RESIGNED_CACHE_ROOT = "resigned_apks"
    private const val STALE_MAX_AGE_MS = 2 * 60 * 60 * 1000L // 2 hours

    suspend fun resignUris(
        context: Context,
        inputUris: List<Uri>,
        keystoreRepository: KeystoreRepository,
        entry: KeystoreEntry,
        minSdkVersion: Int = 24,
    ): ResignedApkResult = withContext(Dispatchers.IO) {
        val (privateKey, certs) = keystoreRepository.loadSigningMaterial(entry)
        val rootDir = File(context.cacheDir, RESIGNED_CACHE_ROOT).apply { mkdirs() }
        pruneStaleResignedCache(context)

        val sessionCacheDir = File(rootDir, "resign_${UUID.randomUUID()}").apply { mkdirs() }
        try {
            val signerConfig = ApkSigner.SignerConfig.Builder(
                safeSignerName(entry.alias),
                privateKey,
                certs,
            ).build()
            val effectiveMinSdk = minSdkVersion.takeIf { it in 1..37 } ?: 24
            val signedUris = mutableListOf<Uri>()

            inputUris.forEachIndexed { index, uri ->
                val rawInputFile = File(sessionCacheDir, "input_$index.apk")
                val outputFile = File(sessionCacheDir, "signed_$index.apk")

                context.contentResolver.openInputStream(uri)?.use { input ->
                    rawInputFile.outputStream().use { out ->
                        input.copyTo(out, bufferSize = 128 * 1024)
                    }
                } ?: throw IllegalStateException("Could not read APK for signing (index $index)")

                val signer = ApkSigner.Builder(listOf(signerConfig))
                    .setInputApk(rawInputFile)
                    .setOutputApk(outputFile)
                    .setMinSdkVersion(effectiveMinSdk)
                    .setV1SigningEnabled(true)
                    .setV2SigningEnabled(true)
                    .setV3SigningEnabled(true)
                    .setV4SigningEnabled(false)
                    .setOtherSignersSignaturesPreserved(false)
                    .build()

                signer.sign()
                rawInputFile.delete()
                signedUris.add(Uri.fromFile(outputFile))
            }

            Timber.d("Resigned %d APK(s) with keystore '%s' into %s", signedUris.size, entry.name, sessionCacheDir.name)
            ResignedApkResult(signedUris = signedUris, cacheDir = sessionCacheDir)
        } catch (t: Throwable) {
            Timber.e(
                t,
                "APK resign failed (keystore=%s, type=%s, keyAlg=%s, certAlg=%s, minSdk=%d)",
                entry.name,
                entry.storeType.jcaType,
                privateKey.algorithm,
                entry.certAlgorithm,
                minSdkVersion,
            )
            deleteResignedCache(context, sessionCacheDir)
            throw t
        }
    }

    /** Safely deletes a resign session cache directory inside `cacheDir/resigned_apks/`. */
    fun deleteResignedCache(context: Context, cacheDir: File?) {
        cacheDir ?: return
        runCatching {
            val rootPath = File(context.cacheDir, RESIGNED_CACHE_ROOT).canonicalPath
            val targetPath = cacheDir.canonicalPath
            if (targetPath.startsWith(rootPath + File.separator)) {
                val deleted = cacheDir.deleteRecursively()
                Timber.d("Cleaned resigned APK cache %s (deleted=%s)", cacheDir.name, deleted)
            }
        }.onFailure {
            Timber.w(it, "Failed to clean resigned APK cache %s", cacheDir.path)
        }
    }

    /** Cleans up any orphaned resigned APK cache folders left behind after a process kill/crash. */
    fun pruneStaleResignedCache(context: Context) {
        runCatching {
            val root = File(context.cacheDir, RESIGNED_CACHE_ROOT)
            if (!root.exists()) return
            val cutoff = System.currentTimeMillis() - STALE_MAX_AGE_MS
            root.listFiles()?.forEach { child ->
                if (child.lastModified() < cutoff) {
                    child.deleteRecursively()
                }
            }
        }
    }

    private fun safeSignerName(alias: String): String {
        val cleaned = alias.uppercase()
            .replace(Regex("[^A-Z0-9_-]"), "_")
            .trim('_')
            .take(8)
        return if (cleaned.isNotEmpty() && cleaned.first().isLetterOrDigit()) cleaned else "CERT"
    }
}
