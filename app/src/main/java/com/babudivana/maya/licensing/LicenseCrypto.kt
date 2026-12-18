package com.babudivana.maya.licensing

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class HashedPasscode(
    val hashBase64: String,
    val saltBase64: String,
    val algorithm: String = LicenseConstants.HASH_ALGORITHM
)

object LicenseCrypto {
    private const val PBKDF2_ALGO = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val secureRandom = SecureRandom()

    fun normalizeActivationCode(raw: String): String =
        raw.trim().uppercase().replace(Regex("\\s+"), "")

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun generateActivationCode(): String {
        fun chunk(len: Int) = buildString(len) {
            repeat(len) { append(CODE_ALPHABET[secureRandom.nextInt(CODE_ALPHABET.length)]) }
        }
        return "MAYA-${chunk(4)}-${chunk(4)}-${chunk(4)}"
    }

    fun maskActivationCode(raw: String): String {
        val normalized = normalizeActivationCode(raw)
        val tail = normalized.takeLast(4).ifBlank { "XXXX" }
        return "MAYA-••••-$tail"
    }

    fun hashPasscode(passcode: String, saltBase64: String? = null): HashedPasscode {
        val salt = if (saltBase64.isNullOrBlank()) {
            ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        } else {
            Base64.getDecoder().decode(saltBase64)
        }
        val spec = PBEKeySpec(passcode.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val keyBytes = SecretKeyFactory.getInstance(PBKDF2_ALGO).generateSecret(spec).encoded
        spec.clearPassword()
        return HashedPasscode(
            hashBase64 = Base64.getEncoder().encodeToString(keyBytes),
            saltBase64 = Base64.getEncoder().encodeToString(salt),
            algorithm = LicenseConstants.HASH_ALGORITHM
        )
    }

    fun verifyPasscode(passcode: String, saltBase64: String, expectedHashBase64: String): Boolean {
        if (passcode.isBlank() || saltBase64.isBlank() || expectedHashBase64.isBlank()) return false
        return runCatching {
            val computed = hashPasscode(passcode, saltBase64).hashBase64
            MessageDigest.isEqual(
                Base64.getDecoder().decode(computed),
                Base64.getDecoder().decode(expectedHashBase64)
            )
        }.getOrDefault(false)
    }
}
