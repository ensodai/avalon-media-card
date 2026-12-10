package org.ensodai.avalonmediacard.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object PasswordHasher {
    private const val ITERATIONS = 10_000
    private const val KEY_LENGTH = 256
    private const val SALT_BYTES = 16
    private const val BITS_PER_BYTE = 8
    private const val PBKDF2_PARTS_COUNT = 4
    private val random = SecureRandom()

    fun hash(password: String): String {
        val salt = ByteArray(SALT_BYTES)
        random.nextBytes(salt)
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA512")
        val hash = factory.generateSecret(spec).encoded
        val encoder = Base64.getEncoder()
        return "pbkdf2\$${ITERATIONS}\$${encoder.encodeToString(salt)}\$${encoder.encodeToString(hash)}"
    }

    fun verify(password: String, storedHash: String): Boolean {
        return try {
            if (storedHash.startsWith("pbkdf2$")) {
                verifyPbkdf2(password, storedHash)
            } else {
                verifyLegacySha256(password, storedHash)
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun verifyPbkdf2(password: String, storedHash: String): Boolean {
        val parts = storedHash.split("$")
        if (parts.size != PBKDF2_PARTS_COUNT) return false
        val iterations = parts[1].toInt()
        val salt = Base64.getDecoder().decode(parts[2])
        val expectedHash = Base64.getDecoder().decode(parts[3])
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, expectedHash.size * BITS_PER_BYTE)
        val actualHash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA512").generateSecret(spec).encoded
        return MessageDigest.isEqual(actualHash, expectedHash)
    }

    private fun verifyLegacySha256(password: String, storedHash: String): Boolean {
        val parts = storedHash.split(":")
        if (parts.size != 2) return false
        val salt = Base64.getDecoder().decode(parts[0])
        val expectedHash = Base64.getDecoder().decode(parts[1])
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        val actualHash = md.digest(password.toByteArray(Charsets.UTF_8))
        return MessageDigest.isEqual(actualHash, expectedHash)
    }
}
