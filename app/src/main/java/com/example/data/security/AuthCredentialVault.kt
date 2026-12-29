package com.example.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.data.model.AuthVerificationResult
import com.example.data.model.UnlockMethod
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

/**
 * Local application-level credential store.
 *
 * Security design:
 * - Never stores PIN, password, or pattern in plain text.
 * - Derives a verifier hash via PBKDF2WithHmacSHA256 with a random 16-byte salt and 120,000 iterations.
 * - Encrypts the derived verifier envelope using an Android Keystore AES-256-GCM key where available.
 * - Uses constant-time comparison to avoid timing side-channels.
 * - Never logs credential values or hashes.
 * - Clearly scoped as an app-level presentation gate (does not replace Android Keyguard).
 */
class AuthCredentialVault(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val secureRandom = SecureRandom()

    fun isConfigured(method: UnlockMethod): Boolean {
        if (method == UnlockMethod.SWIPE_ONLY) return true
        return !prefs.getString(keyForMethod(method), null).isNullOrBlank()
    }

    fun getLockoutSecondsRemaining(): Long {
        val until = prefs.getLong(KEY_LOCKOUT_UNTIL_MS, 0L)
        val now = System.currentTimeMillis()
        return if (until > now) ((until - now) + 999L) / 1000L else 0L
    }

    fun saveCredential(method: UnlockMethod, secretChars: CharArray): Boolean {
        if (method == UnlockMethod.SWIPE_ONLY || secretChars.isEmpty()) return false
        return try {
            val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
            val derived = deriveHash(secretChars, salt)
            val payload = encodeBase64(salt) + ":" + encodeBase64(derived)
            val storedValue = encryptWithKeystoreIfPossible(payload)
            prefs.edit()
                .putString(keyForMethod(method), storedValue)
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_LOCKOUT_UNTIL_MS, 0L)
                .apply()
            derived.fill(0)
            true
        } catch (_: Exception) {
            false
        } finally {
            secretChars.fill('\u0000')
        }
    }

    fun verifyCredential(method: UnlockMethod, secretChars: CharArray): AuthVerificationResult {
        if (method == UnlockMethod.SWIPE_ONLY) return AuthVerificationResult.Success
        val lockout = getLockoutSecondsRemaining()
        if (lockout > 0L) {
            secretChars.fill('\u0000')
            return AuthVerificationResult.LockedOut(lockout)
        }
        val stored = prefs.getString(keyForMethod(method), null)
        if (stored.isNullOrBlank()) {
            secretChars.fill('\u0000')
            return AuthVerificationResult.NotConfigured
        }

        return try {
            val payload = decryptWithKeystoreIfNeeded(stored)
            val parts = payload.split(":")
            if (parts.size != 2) return AuthVerificationResult.Failed(MAX_ATTEMPTS)
            val salt = decodeBase64(parts[0])
            val expected = decodeBase64(parts[1])
            val actual = deriveHash(secretChars, salt)
            val matches = MessageDigest.isEqual(expected, actual)
            actual.fill(0)

            if (matches) {
                prefs.edit()
                    .putInt(KEY_FAILED_ATTEMPTS, 0)
                    .putLong(KEY_LOCKOUT_UNTIL_MS, 0L)
                    .apply()
                AuthVerificationResult.Success
            } else {
                val attempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
                if (attempts >= MAX_ATTEMPTS) {
                    val cooldownSec = LOCKOUT_DURATION_SECONDS
                    prefs.edit()
                        .putInt(KEY_FAILED_ATTEMPTS, 0)
                        .putLong(KEY_LOCKOUT_UNTIL_MS, System.currentTimeMillis() + cooldownSec * 1000L)
                        .apply()
                    AuthVerificationResult.LockedOut(cooldownSec)
                } else {
                    prefs.edit().putInt(KEY_FAILED_ATTEMPTS, attempts).apply()
                    AuthVerificationResult.Failed(MAX_ATTEMPTS - attempts)
                }
            }
        } catch (_: Exception) {
            AuthVerificationResult.Failed(MAX_ATTEMPTS)
        } finally {
            secretChars.fill('\u0000')
        }
    }

    fun clearCredential(method: UnlockMethod) {
        if (method == UnlockMethod.SWIPE_ONLY) return
        prefs.edit().remove(keyForMethod(method)).apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    private fun deriveHash(secret: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(secret, salt, PBKDF2_ITERATIONS, HASH_BITS)
        val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
        return try {
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun encryptWithKeystoreIfPossible(plainText: String): String {
        return try {
            val key = getOrCreateAesKey() ?: return "$PLAIN_ENVELOPE_PREFIX$plainText"
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            "$KEYSTORE_ENVELOPE_PREFIX${encodeBase64(iv)}:${encodeBase64(cipherBytes)}"
        } catch (_: Exception) {
            // Robolectric / devices without hardware keystore still store only salted PBKDF2 verifier.
            "$PLAIN_ENVELOPE_PREFIX$plainText"
        }
    }

    private fun decryptWithKeystoreIfNeeded(envelope: String): String {
        return when {
            envelope.startsWith(KEYSTORE_ENVELOPE_PREFIX) -> {
                val body = envelope.removePrefix(KEYSTORE_ENVELOPE_PREFIX)
                val parts = body.split(":")
                require(parts.size == 2)
                val key = getOrCreateAesKey() ?: error("Missing keystore key")
                val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                val iv = decodeBase64(parts[0])
                val encrypted = decodeBase64(parts[1])
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                String(cipher.doFinal(encrypted), Charsets.UTF_8)
            }
            envelope.startsWith(PLAIN_ENVELOPE_PREFIX) -> {
                envelope.removePrefix(PLAIN_ENVELOPE_PREFIX)
            }
            else -> envelope
        }
    }

    private fun getOrCreateAesKey(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
            if (existing != null) return existing
            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE
            )
            val spec = KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        } catch (_: Exception) {
            null
        }
    }

    private fun keyForMethod(method: UnlockMethod): String = "verifier_${method.name.lowercase()}"

    private fun encodeBase64(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decodeBase64(str: String): ByteArray =
        Base64.decode(str, Base64.NO_WRAP)

    companion object {
        private const val PREFS_NAME = "pd_lock_auth_store"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKOUT_UNTIL_MS = "lockout_until_ms"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "pd_lockscreen_verifier_key"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEYSTORE_ENVELOPE_PREFIX = "ks:"
        private const val PLAIN_ENVELOPE_PREFIX = "h1:"
        private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val PBKDF2_ITERATIONS = 120_000
        private const val SALT_BYTES = 16
        private const val HASH_BITS = 256
        private const val GCM_TAG_BITS = 128
        private const val MAX_ATTEMPTS = 5
        private const val LOCKOUT_DURATION_SECONDS = 30L
    }
}
