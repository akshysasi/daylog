package com.akshysasi.daylog.data.backup

import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Malformed vault file: bad magic, unsupported version, or truncated data. */
class VaultFormatException(message: String) : Exception(message)

/** Authentication failed: wrong password or tampered ciphertext (deliberately indistinguishable). */
class VaultAuthException : Exception("Incorrect password, or the backup file was modified and cannot be trusted.")

/**
 * Daylog Vault encryption: AES-256-GCM with PBKDF2-HMAC-SHA256 key derivation.
 *
 * File layout (all multi-byte integers are single bytes; lengths are fixed by format v1):
 *   magic   8 bytes  "DAYLOGV1"
 *   version 1 byte   (1)
 *   salt    16 bytes (random per encryption)
 *   nonce   12 bytes (random per encryption, GCM standard)
 *   body    AES-GCM ciphertext followed by the 128-bit authentication tag
 *
 * Pure javax.crypto - no Android dependencies - so it is unit-testable on the JVM.
 * The iteration count is a constructor parameter only so tests can run faster;
 * production uses [DEFAULT_ITERATIONS] (OWASP-recommended for PBKDF2-HMAC-SHA256).
 * Callers own the password CharArray and should wipe it after use; this class
 * wipes its own derived key material.
 */
class AesGcmBackupCipher(private val iterations: Int = DEFAULT_ITERATIONS) : BackupCipher {

    override val formatName: String = "daylog-vault-aes256gcm"

    override suspend fun encrypt(plainJson: ByteArray, password: CharArray): ByteArray {
        val salt = ByteArray(SALT_LENGTH).also { SecureRandom().nextBytes(it) }
        val nonce = ByteArray(NONCE_LENGTH).also { SecureRandom().nextBytes(it) }
        val keyBytes = deriveKey(password, salt)
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(TAG_BITS, nonce))
            val ciphertext = cipher.doFinal(plainJson)
            val file = ByteArray(MAGIC.size + 1 + SALT_LENGTH + NONCE_LENGTH + ciphertext.size)
            var offset = 0
            MAGIC.copyInto(file, offset); offset += MAGIC.size
            file[offset++] = FORMAT_VERSION.toByte()
            salt.copyInto(file, offset); offset += SALT_LENGTH
            nonce.copyInto(file, offset); offset += NONCE_LENGTH
            ciphertext.copyInto(file, offset)
            return file
        } finally {
            keyBytes.fill(0)
        }
    }

    override suspend fun decrypt(cipherBytes: ByteArray, password: CharArray): ByteArray {
        val headerLength = MAGIC.size + 1 + SALT_LENGTH + NONCE_LENGTH
        if (cipherBytes.size < headerLength) {
            throw VaultFormatException("This file is truncated and is not a complete Daylog Vault backup.")
        }
        val magic = cipherBytes.copyOfRange(0, MAGIC.size)
        if (!magic.contentEquals(MAGIC)) {
            throw VaultFormatException("This file is not a Daylog Vault backup.")
        }
        val version = cipherBytes[MAGIC.size].toInt()
        if (version != FORMAT_VERSION) {
            throw VaultFormatException("Unsupported Daylog Vault format version $version.")
        }
        var offset = MAGIC.size + 1
        val salt = cipherBytes.copyOfRange(offset, offset + SALT_LENGTH); offset += SALT_LENGTH
        val nonce = cipherBytes.copyOfRange(offset, offset + NONCE_LENGTH); offset += NONCE_LENGTH
        val ciphertext = cipherBytes.copyOfRange(offset, cipherBytes.size)

        val keyBytes = deriveKey(password, salt)
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(TAG_BITS, nonce))
            return try {
                cipher.doFinal(ciphertext)
            } catch (error: AEADBadTagException) {
                throw VaultAuthException()
            }
        } finally {
            keyBytes.fill(0)
            salt.fill(0)
        }
    }

    private fun deriveKey(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    companion object {
        const val DEFAULT_ITERATIONS = 600_000
        const val FORMAT_VERSION = 1
        private const val SALT_LENGTH = 16
        private const val NONCE_LENGTH = 12
        private const val KEY_BITS = 256
        private const val TAG_BITS = 128
        private val MAGIC = "DAYLOGV1".toByteArray(Charsets.US_ASCII)
    }
}
