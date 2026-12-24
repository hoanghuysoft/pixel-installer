package com.techfox.pixelinstaller.domain.keystore

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.ByteArrayInputStream
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.util.UUID

/**
 * Manages the user's imported signing keystores stored inside app-private storage.
 *
 * Keystore binaries live under `filesDir/keystores/<id>.ks`, while metadata (with passwords
 * encrypted via [KeystoreCrypto]) lives in `filesDir/keystores/metadata.json`.
 */
class KeystoreRepository(private val context: Context) {

    private val mutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
        encodeDefaults = true
    }

    private val dir: File
        get() = File(context.filesDir, KEYSTORES_DIR).apply { mkdirs() }

    private val metadataFile: File
        get() = File(dir, METADATA_FILE)

    private val _keystores = MutableStateFlow<List<KeystoreEntry>>(emptyList())
    val keystores: StateFlow<List<KeystoreEntry>> = _keystores.asStateFlow()

    init {
        _keystores.value = readMetadataSync()
    }

    suspend fun listAliases(
        uri: Uri,
        preferredType: KeystoreStoreType,
        storePassword: String,
    ): Result<Pair<KeystoreStoreType, List<String>>> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = readUriBytes(uri)
            val orderedTypes = resolveCandidateTypes(bytes, preferredType)
            var lastError: Throwable? = null
            var priorityError: Throwable? = null
            for (type in orderedTypes) {
                try {
                    val aliases = if (type == KeystoreStoreType.JKS) {
                        JksKeyStoreLoader.listAliases(bytes, storePassword)
                    } else {
                        val ks = KeyStore.getInstance(type.jcaType)
                        ks.load(ByteArrayInputStream(bytes), storePassword.toCharArray())
                        val list = mutableListOf<String>()
                        val en = ks.aliases()
                        while (en.hasMoreElements()) {
                            val a = en.nextElement()
                            if (ks.isKeyEntry(a)) list.add(a)
                        }
                        list
                    }
                    if (aliases.isNotEmpty()) {
                        return@runCatching type to aliases
                    }
                } catch (e: Throwable) {
                    lastError = e
                    if (isDefinitiveCredentialError(type, bytes, e) && priorityError == null) {
                        priorityError = e
                    }
                    if (type == KeystoreStoreType.JKS && JksKeyStoreLoader.isJksMagic(bytes)) {
                        throw e
                    }
                }
            }
            throw priorityError ?: lastError ?: IllegalStateException("No private key aliases found in keystore")
        }
    }

    suspend fun inspectKeystore(
        uri: Uri,
        preferredType: KeystoreStoreType,
        storePassword: String,
        alias: String,
        keyPassword: String,
    ): Result<InspectedKeystoreInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = readUriBytes(uri)
            val (detectedType, _, certs) = loadMaterialFromBytes(
                bytes = bytes,
                preferredType = preferredType,
                storePassword = storePassword,
                alias = alias,
                keyPassword = keyPassword,
            )
            buildInspectedInfo(detectedType, alias, certs.first())
        }
    }

    suspend fun importKeystore(
        uri: Uri,
        originalFileName: String,
        name: String,
        notes: String,
        preferredType: KeystoreStoreType,
        storePassword: String,
        alias: String,
        keyPassword: String,
        setAsDefault: Boolean,
    ): Result<KeystoreEntry> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = readUriBytes(uri)
            val (detectedType, _, certs) = loadMaterialFromBytes(
                bytes = bytes,
                preferredType = preferredType,
                storePassword = storePassword,
                alias = alias,
                keyPassword = keyPassword,
            )
            val certInfo = buildInspectedInfo(detectedType, alias, certs.first())
            val id = UUID.randomUUID().toString()
            val storedFileName = "$id.ks"
            val targetFile = File(dir, storedFileName)
            targetFile.writeBytes(bytes)

            val encStorePwd = KeystoreCrypto.encrypt(storePassword)
            val encKeyPwd = KeystoreCrypto.encrypt(keyPassword)

            mutex.withLock {
                val current = readMetadataSync().toMutableList()
                val shouldBeDefault = setAsDefault || current.isEmpty()
                if (shouldBeDefault) {
                    for (i in current.indices) {
                        if (current[i].isDefault) current[i] = current[i].copy(isDefault = false)
                    }
                }
                val entry = KeystoreEntry(
                    id = id,
                    name = name.trim(),
                    notes = notes.trim(),
                    originalFileName = originalFileName,
                    storedFileName = storedFileName,
                    storeType = detectedType,
                    alias = alias.trim(),
                    encryptedStorePassword = encStorePwd,
                    encryptedKeyPassword = encKeyPwd,
                    certSubject = certInfo.certSubject,
                    certIssuer = certInfo.certIssuer,
                    certSha256 = certInfo.certSha256,
                    certSha1 = certInfo.certSha1,
                    certAlgorithm = certInfo.certAlgorithm,
                    validFromMs = certInfo.validFromMs,
                    validUntilMs = certInfo.validUntilMs,
                    isDefault = shouldBeDefault,
                    importedAtMs = System.currentTimeMillis(),
                )
                current.add(0, entry)
                writeMetadataSync(current)
                _keystores.value = current
                entry
            }
        }
    }

    suspend fun updateKeystoreDetails(
        id: String,
        name: String,
        notes: String,
        storePassword: String? = null,
        alias: String? = null,
        keyPassword: String? = null,
        setAsDefault: Boolean? = null,
    ): Result<KeystoreEntry> = withContext(Dispatchers.IO) {
        runCatching {
            mutex.withLock {
                val current = readMetadataSync().toMutableList()
                val idx = current.indexOfFirst { it.id == id }
                if (idx < 0) throw IllegalArgumentException("Keystore entry not found")
                val existing = current[idx]

                val newStorePwd = storePassword ?: KeystoreCrypto.decrypt(existing.encryptedStorePassword)
                val newKeyPwd = keyPassword ?: KeystoreCrypto.decrypt(existing.encryptedKeyPassword)
                val newAlias = alias?.trim()?.takeIf { it.isNotEmpty() } ?: existing.alias

                val credentialsChanged = storePassword != null || keyPassword != null ||
                    (alias != null && newAlias != existing.alias)

                val certInfo = if (credentialsChanged) {
                    val file = File(dir, existing.storedFileName)
                    val bytes = file.readBytes()
                    val (detectedType, _, certs) = loadMaterialFromBytes(
                        bytes = bytes,
                        preferredType = existing.storeType,
                        storePassword = newStorePwd,
                        alias = newAlias,
                        keyPassword = newKeyPwd,
                    )
                    buildInspectedInfo(detectedType, newAlias, certs.first())
                } else null

                val willBeDefault = setAsDefault ?: existing.isDefault
                if (willBeDefault) {
                    for (i in current.indices) {
                        if (i != idx && current[i].isDefault) {
                            current[i] = current[i].copy(isDefault = false)
                        }
                    }
                }

                val updated = existing.copy(
                    name = name.trim().ifBlank { existing.name },
                    notes = notes.trim(),
                    alias = newAlias,
                    storeType = certInfo?.detectedType ?: existing.storeType,
                    encryptedStorePassword = if (storePassword != null) KeystoreCrypto.encrypt(newStorePwd) else existing.encryptedStorePassword,
                    encryptedKeyPassword = if (keyPassword != null) KeystoreCrypto.encrypt(newKeyPwd) else existing.encryptedKeyPassword,
                    certSubject = certInfo?.certSubject ?: existing.certSubject,
                    certIssuer = certInfo?.certIssuer ?: existing.certIssuer,
                    certSha256 = certInfo?.certSha256 ?: existing.certSha256,
                    certSha1 = certInfo?.certSha1 ?: existing.certSha1,
                    certAlgorithm = certInfo?.certAlgorithm ?: existing.certAlgorithm,
                    validFromMs = certInfo?.validFromMs ?: existing.validFromMs,
                    validUntilMs = certInfo?.validUntilMs ?: existing.validUntilMs,
                    isDefault = willBeDefault,
                )
                current[idx] = updated
                writeMetadataSync(current)
                _keystores.value = current
                updated
            }
        }
    }

    suspend fun setDefaultKeystore(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = readMetadataSync().map { it.copy(isDefault = it.id == id) }
            writeMetadataSync(current)
            _keystores.value = current
        }
    }

    suspend fun deleteKeystore(id: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = readMetadataSync().toMutableList()
            val removed = current.firstOrNull { it.id == id } ?: return@withLock
            current.removeAll { it.id == id }
            if (removed.isDefault && current.isNotEmpty()) {
                current[0] = current[0].copy(isDefault = true)
            }
            runCatching { File(dir, removed.storedFileName).delete() }
            writeMetadataSync(current)
            _keystores.value = current
        }
    }

    fun getById(id: String?): KeystoreEntry? {
        if (id.isNullOrBlank()) return null
        return _keystores.value.firstOrNull { it.id == id }
    }

    fun getDefaultOrFirst(): KeystoreEntry? =
        _keystores.value.firstOrNull { it.isDefault } ?: _keystores.value.firstOrNull()

    /**
     * Checks imported keystores against the installed app's signing certificate first (most
     * actionable when resolving a signature mismatch update), then against the APK's own cert.
     */
    fun findMatchingProposal(
        apkCertSha256: String?,
        installedCertSha256: String?,
        entries: List<KeystoreEntry> = _keystores.value,
    ): KeystoreProposal? {
        if (entries.isEmpty()) return null
        val normInstalled = installedCertSha256?.trim()?.lowercase().orEmpty()
        if (normInstalled.isNotEmpty()) {
            entries.firstOrNull { it.certSha256.equals(normInstalled, ignoreCase = true) }?.let {
                return KeystoreProposal(entry = it, matchType = KeystoreMatchType.INSTALLED_APP)
            }
        }
        val normApk = apkCertSha256?.trim()?.lowercase().orEmpty()
        if (normApk.isNotEmpty()) {
            entries.firstOrNull { it.certSha256.equals(normApk, ignoreCase = true) }?.let {
                return KeystoreProposal(entry = it, matchType = KeystoreMatchType.APK_SELF)
            }
        }
        return null
    }

    suspend fun loadSigningMaterial(entry: KeystoreEntry): Pair<PrivateKey, List<X509Certificate>> =
        withContext(Dispatchers.IO) {
            val file = File(dir, entry.storedFileName)
            if (!file.exists()) {
                throw IllegalStateException("Keystore file for '${entry.name}' is missing")
            }
            val bytes = file.readBytes()
            val storePassword = KeystoreCrypto.decrypt(entry.encryptedStorePassword)
            val keyPassword = KeystoreCrypto.decrypt(entry.encryptedKeyPassword)
            val (_, privateKey, certs) = loadMaterialFromBytes(
                bytes = bytes,
                preferredType = entry.storeType,
                storePassword = storePassword,
                alias = entry.alias,
                keyPassword = keyPassword,
            )
            privateKey to certs
        }

    fun decryptStorePassword(entry: KeystoreEntry): String =
        runCatching { KeystoreCrypto.decrypt(entry.encryptedStorePassword) }.getOrDefault("")

    fun decryptKeyPassword(entry: KeystoreEntry): String =
        runCatching { KeystoreCrypto.decrypt(entry.encryptedKeyPassword) }.getOrDefault("")

    private fun readUriBytes(uri: Uri): ByteArray {
        return context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Could not open selected keystore file")
    }

    private fun resolveCandidateTypes(
        bytes: ByteArray,
        preferredType: KeystoreStoreType,
    ): List<KeystoreStoreType> {
        val list = mutableListOf<KeystoreStoreType>()
        if (JksKeyStoreLoader.isJksMagic(bytes)) {
            list.add(KeystoreStoreType.JKS)
        } else if (bytes.isNotEmpty() && bytes[0] == 0x30.toByte()) {
            list.add(KeystoreStoreType.PKCS12)
        }
        if (preferredType !in list) list.add(preferredType)
        KeystoreStoreType.entries.forEach { if (it !in list) list.add(it) }
        return list
    }

    private fun loadMaterialFromBytes(
        bytes: ByteArray,
        preferredType: KeystoreStoreType,
        storePassword: String,
        alias: String,
        keyPassword: String,
    ): Triple<KeystoreStoreType, PrivateKey, List<X509Certificate>> {
        val trimmedAlias = alias.trim()
        if (trimmedAlias.isEmpty()) throw IllegalArgumentException("Key alias is required")

        val orderedTypes = resolveCandidateTypes(bytes, preferredType)
        var lastError: Throwable? = null
        var priorityError: Throwable? = null
        for (type in orderedTypes) {
            try {
                val (key, certs) = if (type == KeystoreStoreType.JKS) {
                    JksKeyStoreLoader.loadSigningMaterial(bytes, storePassword, trimmedAlias, keyPassword)
                } else {
                    val ks = KeyStore.getInstance(type.jcaType)
                    ks.load(ByteArrayInputStream(bytes), storePassword.toCharArray())
                    val privateKey = try {
                        ks.getKey(trimmedAlias, keyPassword.toCharArray()) as? PrivateKey
                    } catch (e: Exception) {
                        throw SecurityException("Incorrect key password for alias '$trimmedAlias'", e)
                    } ?: throw IllegalArgumentException("Private key alias '$trimmedAlias' not found")
                    val chain = ks.getCertificateChain(trimmedAlias)
                        ?.mapNotNull { it as? X509Certificate }
                        ?.takeIf { it.isNotEmpty() }
                        ?: listOfNotNull(ks.getCertificate(trimmedAlias) as? X509Certificate)
                    if (chain.isEmpty()) {
                        throw IllegalStateException("Alias '$trimmedAlias' has no X.509 certificate")
                    }
                    privateKey to chain
                }
                return Triple(type, key, certs)
            } catch (e: Throwable) {
                lastError = e
                if (isDefinitiveCredentialError(type, bytes, e) && priorityError == null) {
                    priorityError = e
                }
                if (type == KeystoreStoreType.JKS && JksKeyStoreLoader.isJksMagic(bytes)) {
                    throw e
                }
            }
        }
        throw priorityError ?: lastError ?: IllegalStateException("Unable to load keystore")
    }

    private fun isDefinitiveCredentialError(
        type: KeystoreStoreType,
        bytes: ByteArray,
        error: Throwable,
    ): Boolean {
        val msg = error.message.orEmpty().lowercase()
        val matchesHeader = (type == KeystoreStoreType.JKS && JksKeyStoreLoader.isJksMagic(bytes)) ||
            (type == KeystoreStoreType.PKCS12 && bytes.isNotEmpty() && bytes[0] == 0x30.toByte())
        if (error is SecurityException) return true
        if (matchesHeader && (
                msg.contains("password") ||
                    msg.contains("integrity") ||
                    msg.contains("mac") ||
                    msg.contains("alias")
                )
        ) return true
        return false
    }

    private fun buildInspectedInfo(
        type: KeystoreStoreType,
        alias: String,
        cert: X509Certificate,
    ): InspectedKeystoreInfo {
        val raw = cert.encoded
        val sha256 = MessageDigest.getInstance("SHA-256")
            .digest(raw)
            .joinToString("") { "%02x".format(it) }
        val sha1 = MessageDigest.getInstance("SHA-1")
            .digest(raw)
            .joinToString("") { "%02x".format(it) }
        return InspectedKeystoreInfo(
            detectedType = type,
            alias = alias.trim(),
            certSubject = cert.subjectX500Principal?.name.orEmpty(),
            certIssuer = cert.issuerX500Principal?.name.orEmpty(),
            certSha256 = sha256,
            certSha1 = sha1,
            certAlgorithm = cert.sigAlgName.orEmpty(),
            validFromMs = cert.notBefore?.time ?: 0L,
            validUntilMs = cert.notAfter?.time ?: 0L,
        )
    }

    private fun readMetadataSync(): List<KeystoreEntry> {
        val file = metadataFile
        if (!file.exists()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(KeystoreEntry.serializer()), file.readText())
        }.onFailure {
            Timber.e(it, "Failed to read keystore metadata")
        }.getOrDefault(emptyList())
    }

    private fun writeMetadataSync(entries: List<KeystoreEntry>) {
        val payload = json.encodeToString(ListSerializer(KeystoreEntry.serializer()), entries)
        val tmp = File(dir, "$METADATA_FILE.tmp")
        tmp.writeText(payload)
        if (!tmp.renameTo(metadataFile)) {
            metadataFile.writeText(payload)
            tmp.delete()
        }
    }

    companion object {
        private const val KEYSTORES_DIR = "keystores"
        private const val METADATA_FILE = "metadata.json"
    }
}
