package com.techfox.pixelinstaller.domain.keystore

import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.IOException
import java.security.DigestInputStream
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import javax.crypto.EncryptedPrivateKeyInfo

/**
 * Pure-Kotlin reader for legacy Oracle/Sun JKS (v1/v2) keystores.
 *
 * Android's built-in security providers natively support PKCS12 and BKS, but do not register
 * a `JKS` KeyStore provider. This lightweight loader parses JKS files directly using standard
 * JCA primitives so users can import `.jks` / `.keystore` files without bundling BouncyCastle.
 */
internal object JksKeyStoreLoader {
    private const val MAGIC = 0xFEEDFEED.toInt()
    private const val VERSION_1 = 1
    private const val VERSION_2 = 2
    private const val TAG_PRIVATE_KEY = 1
    private const val TAG_TRUSTED_CERT = 2
    private const val SALT_LEN = 20
    private const val DIGEST_LEN = 20
    private val WHITENING_SUFFIX = "Mighty Aphrodite".toByteArray(Charsets.UTF_8)

    data class JksPrivateKeyEntry(
        val alias: String,
        val protectedKey: ByteArray,
        val certificates: List<X509Certificate>,
    )

    data class ParsedJks(
        val privateKeys: Map<String, JksPrivateKeyEntry>,
        val trustedCertAliases: List<String>,
    )

    fun isJksMagic(bytes: ByteArray): Boolean {
        if (bytes.size < 8) return false
        val magic = ((bytes[0].toInt() and 0xFF) shl 24) or
            ((bytes[1].toInt() and 0xFF) shl 16) or
            ((bytes[2].toInt() and 0xFF) shl 8) or
            (bytes[3].toInt() and 0xFF)
        return magic == MAGIC
    }

    fun listAliases(bytes: ByteArray, storePassword: String): List<String> {
        val parsed = parse(bytes, storePassword)
        return parsed.privateKeys.keys.toList()
    }

    fun loadSigningMaterial(
        bytes: ByteArray,
        storePassword: String,
        alias: String,
        keyPassword: String,
    ): Pair<PrivateKey, List<X509Certificate>> {
        val parsed = parse(bytes, storePassword)
        val entry = parsed.privateKeys[alias]
            ?: parsed.privateKeys.entries.firstOrNull { it.key.equals(alias, ignoreCase = true) }?.value
            ?: throw IllegalArgumentException("Alias '$alias' was not found in this JKS keystore")

        if (entry.certificates.isEmpty()) {
            throw IllegalStateException("Key alias '$alias' has no certificate chain")
        }

        val encryptedBytes = try {
            EncryptedPrivateKeyInfo(entry.protectedKey).encryptedData
        } catch (e: IOException) {
            throw IllegalStateException("Failed to read encrypted private key container", e)
        }

        val pkcs8Bytes = decryptKeyProtector(encryptedBytes, keyPassword)
        val preferredAlg = entry.certificates.first().publicKey.algorithm
        val privateKey = decodePrivateKey(pkcs8Bytes, preferredAlg)
        return privateKey to entry.certificates
    }

    private fun parse(bytes: ByteArray, storePassword: String): ParsedJks {
        val md = MessageDigest.getInstance("SHA-1")
        md.update(convertPasswordBytes(storePassword))
        md.update(WHITENING_SUFFIX)

        val dis = DataInputStream(DigestInputStream(ByteArrayInputStream(bytes), md))
        val magic = dis.readInt()
        if (magic != MAGIC) {
            throw IOException("Invalid JKS keystore format")
        }
        val version = dis.readInt()
        if (version != VERSION_1 && version != VERSION_2) {
            throw IOException("Unsupported JKS version: $version")
        }

        val count = dis.readInt()
        if (count < 0 || count > 10_000) {
            throw IOException("Invalid JKS entry count: $count")
        }

        val privateKeys = LinkedHashMap<String, JksPrivateKeyEntry>()
        val trustedCertAliases = mutableListOf<String>()

        repeat(count) {
            when (val tag = dis.readInt()) {
                TAG_PRIVATE_KEY -> {
                    val alias = dis.readUTF()
                    dis.readLong() // creation timestamp
                    val keyLen = dis.readInt()
                    if (keyLen < 0 || keyLen > bytes.size) {
                        throw IOException("Invalid JKS private key length")
                    }
                    val protectedKey = ByteArray(keyLen)
                    dis.readFully(protectedKey)

                    val chainLen = dis.readInt()
                    if (chainLen < 0 || chainLen > 100) {
                        throw IOException("Invalid JKS certificate chain length")
                    }
                    val certs = mutableListOf<X509Certificate>()
                    repeat(chainLen) {
                        val certType = if (version == VERSION_2) dis.readUTF() else "X.509"
                        val certLen = dis.readInt()
                        if (certLen < 0 || certLen > bytes.size) {
                            throw IOException("Invalid JKS certificate length")
                        }
                        val certBytes = ByteArray(certLen)
                        dis.readFully(certBytes)
                        val factory = CertificateFactory.getInstance(certType)
                        val cert = factory.generateCertificate(ByteArrayInputStream(certBytes))
                        if (cert is X509Certificate) {
                            certs.add(cert)
                        }
                    }
                    privateKeys[alias] = JksPrivateKeyEntry(
                        alias = alias,
                        protectedKey = protectedKey,
                        certificates = certs,
                    )
                }

                TAG_TRUSTED_CERT -> {
                    val alias = dis.readUTF()
                    dis.readLong() // creation timestamp
                    if (version == VERSION_2) dis.readUTF() // certType
                    val certLen = dis.readInt()
                    if (certLen < 0 || certLen > bytes.size) {
                        throw IOException("Invalid JKS trusted certificate length")
                    }
                    val certBytes = ByteArray(certLen)
                    dis.readFully(certBytes)
                    trustedCertAliases.add(alias)
                }

                else -> throw IOException("Unrecognized JKS entry tag: $tag")
            }
        }

        val computedDigest = md.digest()
        val storedDigest = ByteArray(DIGEST_LEN)
        dis.readFully(storedDigest)
        if (!MessageDigest.isEqual(computedDigest, storedDigest)) {
            throw SecurityException("Incorrect keystore password or tampered JKS file")
        }

        return ParsedJks(privateKeys = privateKeys, trustedCertAliases = trustedCertAliases)
    }

    private fun decryptKeyProtector(protectedKey: ByteArray, keyPassword: String): ByteArray {
        val encrKeyLen = protectedKey.size - SALT_LEN - DIGEST_LEN
        if (encrKeyLen <= 0) {
            throw IOException("Corrupted JKS protected key payload")
        }

        val passwdBytes = convertPasswordBytes(keyPassword)
        val salt = protectedKey.copyOfRange(0, SALT_LEN)
        val numRounds = (encrKeyLen + DIGEST_LEN - 1) / DIGEST_LEN
        val xorKey = ByteArray(encrKeyLen)
        val md = MessageDigest.getInstance("SHA-1")

        var digest = salt
        var offset = 0
        repeat(numRounds) {
            md.reset()
            md.update(passwdBytes)
            md.update(digest)
            digest = md.digest()
            val copyLen = minOf(DIGEST_LEN, encrKeyLen - offset)
            System.arraycopy(digest, 0, xorKey, offset, copyLen)
            offset += copyLen
        }

        val plainKey = ByteArray(encrKeyLen)
        for (i in 0 until encrKeyLen) {
            plainKey[i] = (protectedKey[SALT_LEN + i].toInt() xor xorKey[i].toInt()).toByte()
        }

        md.reset()
        md.update(passwdBytes)
        md.update(plainKey)
        val integrity = md.digest()
        val storedIntegrity = protectedKey.copyOfRange(SALT_LEN + encrKeyLen, protectedKey.size)
        if (!MessageDigest.isEqual(integrity, storedIntegrity)) {
            throw SecurityException("Incorrect key password for this alias")
        }

        return plainKey
    }

    private fun decodePrivateKey(pkcs8Bytes: ByteArray, preferredAlgorithm: String): PrivateKey {
        val spec = PKCS8EncodedKeySpec(pkcs8Bytes)
        val candidates = listOf(preferredAlgorithm, "RSA", "EC", "DSA").distinct()
        var lastError: Exception? = null
        for (alg in candidates) {
            try {
                return KeyFactory.getInstance(alg).generatePrivate(spec)
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw IllegalStateException("Unsupported private key algorithm ($preferredAlgorithm)", lastError)
    }

    private fun convertPasswordBytes(password: String): ByteArray {
        val out = ByteArray(password.length * 2)
        for (i in password.indices) {
            val code = password[i].code
            out[i * 2] = (code ushr 8).toByte()
            out[i * 2 + 1] = (code and 0xFF).toByte()
        }
        return out
    }
}
