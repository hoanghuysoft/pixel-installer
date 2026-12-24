package com.techfox.pixelinstaller.domain.keystore

import kotlinx.serialization.Serializable

@Serializable
enum class KeystoreStoreType(val displayName: String, val jcaType: String) {
    PKCS12("PKCS12 (.p12 / .pfx)", "PKCS12"),
    JKS("JKS (.jks / .keystore)", "JKS"),
    BKS("BKS (.bks)", "BKS");

    companion object {
        fun detectFromFileName(fileName: String): KeystoreStoreType {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return when (ext) {
                "p12", "pfx" -> PKCS12
                "bks" -> BKS
                "jks", "keystore" -> JKS
                else -> PKCS12
            }
        }
    }
}

@Serializable
data class KeystoreEntry(
    val id: String,
    val name: String,
    val notes: String = "",
    val originalFileName: String,
    val storedFileName: String,
    val storeType: KeystoreStoreType,
    val alias: String,
    val encryptedStorePassword: String,
    val encryptedKeyPassword: String,
    val certSubject: String,
    val certIssuer: String,
    val certSha256: String,
    val certSha1: String,
    val certAlgorithm: String,
    val validFromMs: Long,
    val validUntilMs: Long,
    val isDefault: Boolean = false,
    val importedAtMs: Long = System.currentTimeMillis(),
) {
    val formattedSha256: String
        get() = certSha256.uppercase().chunked(2).joinToString(":")

    val shortSha256: String
        get() {
            val formatted = formattedSha256
            val bytes = formatted.split(':')
            if (bytes.size <= 8) return formatted
            return "${bytes.take(4).joinToString(":")} ··· ${bytes.takeLast(3).joinToString(":")}"
        }

    val ownerSummary: String
        get() {
            val parts = mutableMapOf<String, String>()
            certSubject.split(Regex("(?<!\\\\),")).forEach { token ->
                val idx = token.indexOf('=')
                if (idx > 0) {
                    val key = token.substring(0, idx).trim().uppercase()
                    val value = token.substring(idx + 1).trim().replace("\\,", ",")
                    if (value.isNotBlank() && key !in parts) parts[key] = value
                }
            }
            return parts["CN"] ?: parts["O"] ?: parts["OU"] ?: certSubject.ifBlank { alias }
        }
}

enum class KeystoreMatchType {
    INSTALLED_APP,
    APK_SELF,
}

data class KeystoreProposal(
    val entry: KeystoreEntry,
    val matchType: KeystoreMatchType,
)

data class InspectedKeystoreInfo(
    val detectedType: KeystoreStoreType,
    val alias: String,
    val certSubject: String,
    val certIssuer: String,
    val certSha256: String,
    val certSha1: String,
    val certAlgorithm: String,
    val validFromMs: Long,
    val validUntilMs: Long,
)
