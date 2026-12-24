package com.techfox.pixelinstaller.presentation.install.util

import com.techfox.pixelinstaller.presentation.manage.inspector.ApkBinaryMetadataReader
import java.io.File
import java.util.zip.ZipFile

/**
 * Signing-scheme helper for APKs, used by the certificate detail tab to list the APK
 * signing schemes (v1/v2/v3).
 *
 * Ported from upstream (eab62322). Only [detectSigningSchemes] is kept: the other
 * helpers in the upstream file need code the fork has not ported — resolve() and
 * loadBundleIconDrawable() need the 24d938bd bundle/AXML fallback readers, and
 * extractFallbackSignatureInfo() needs 24d938bd's ApkBinaryMetadataReader
 * .extractSigningBlockCerts (its only call site is the PM-fallback branch, which the
 * fork does not have). reclassifyOtherSplit() was dropped too — the fork already has
 * its own private copy in InstallApkSplitsHelper.
 */
internal object InstallApkFallbackHelper {

    fun detectSigningSchemes(apkFile: File): List<String> {
        if (!apkFile.exists() || !apkFile.isFile) return emptyList()
        val hasV1 = runCatching {
            ZipFile(apkFile).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val name = entries.nextElement().name.uppercase()
                    if (name.startsWith("META-INF/") &&
                        (name.endsWith(".RSA") || name.endsWith(".DSA") || name.endsWith(".EC"))
                    ) {
                        return@use true
                    }
                }
                false
            }
        }.getOrDefault(false)
        return ApkBinaryMetadataReader.detectSigningSchemes(apkFile, hasV1)
    }
}
