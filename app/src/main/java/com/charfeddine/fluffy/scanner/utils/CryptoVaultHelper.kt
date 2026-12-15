package com.charfeddine.fluffy.scanner.utils

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.io.File
import java.io.FileOutputStream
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
 * Local AES-256-GCM encryption & PBKDF2-HMAC-SHA256 PIN vault helper powered by AndroidKeyStore.
 * Used for encrypting sensitive local scanned images/pages and saved E-Signatures completely offline.
 */
object CryptoVaultHelper {

    private const val TAG = "CryptoVaultHelper"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val MASTER_KEY_ALIAS = "fluffy_scanner_aes256_master"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val IV_SIZE = 12
    private const val PREFS_NAME = "fluffy_scanner_vault_prefs"
    private const val KEY_PIN_HASH = "scanner_pin_hash"
    private const val KEY_PIN_FAIL_COUNT = "scanner_pin_fail_count"
    private const val KEY_PIN_LOCKOUT_UNTIL_MS = "scanner_pin_lockout_until_ms"

    private const val PBKDF2_V2_PREFIX = "pbkdf2v2:"
    private const val PBKDF2_ITERATIONS = 65_536
    private const val PBKDF2_KEY_BITS = 256
    private const val MAX_PIN_ATTEMPTS = 5
    private const val PIN_LOCKOUT_DURATION_MS = 30_000L

    private val keyLock = Any()

    private fun getOrCreateMasterKey(): SecretKey {
        synchronized(keyLock) {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            val existing = keyStore.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val spec = KeyGenParameterSpec.Builder(
                MASTER_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            return keyGenerator.generateKey()
        }
    }

    fun encryptBytes(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plain)
        return ByteArray(IV_SIZE + cipherText.size).apply {
            System.arraycopy(iv, 0, this, 0, IV_SIZE)
            System.arraycopy(cipherText, 0, this, IV_SIZE, cipherText.size)
        }
    }

    fun decryptBytes(payload: ByteArray): ByteArray {
        if (payload.size <= IV_SIZE) return ByteArray(0)
        val iv = payload.copyOfRange(0, IV_SIZE)
        val cipherText = payload.copyOfRange(IV_SIZE, payload.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(cipherText)
    }

    fun writeEncryptedFile(destFile: File, plainBytes: ByteArray) {
        destFile.parentFile?.mkdirs()
        val encrypted = encryptBytes(plainBytes)
        val partFile = File(destFile.parentFile, "${destFile.name}.part")
        FileOutputStream(partFile).use { out ->
            out.write(encrypted)
            out.flush()
            runCatching { out.fd.sync() }
        }
        if (destFile.exists()) destFile.delete()
        if (!partFile.renameTo(destFile)) {
            partFile.copyTo(destFile, overwrite = true)
            partFile.delete()
        }
    }

    fun readEncryptedFile(srcFile: File): ByteArray? {
        if (!srcFile.exists()) return null
        return runCatching { decryptBytes(srcFile.readBytes()) }
            .onFailure { err -> Log.w(TAG, "Failed decrypting scanner file ${srcFile.name}", err) }
            .getOrNull()
    }

    fun hasPinConfigured(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank()
    }

    fun savePin(context: Context, pin: String) {
        val clean = pin.trim()
        if (clean.length < 4) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_PIN_HASH, hashPinPbkdf2(clean))
            .putInt(KEY_PIN_FAIL_COUNT, 0)
            .putLong(KEY_PIN_LOCKOUT_UNTIL_MS, 0L)
            .apply()
    }

    fun remainingLockoutSeconds(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val untilMs = prefs.getLong(KEY_PIN_LOCKOUT_UNTIL_MS, 0L)
        val remMs = untilMs - System.currentTimeMillis()
        return if (remMs > 0L) ((remMs + 999L) / 1000L).toInt() else 0
    }

    fun verifyPin(context: Context, candidate: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val lockedUntil = prefs.getLong(KEY_PIN_LOCKOUT_UNTIL_MS, 0L)
        if (lockedUntil > now) {
            return false
        } else if (lockedUntil > 0L) {
            prefs.edit()
                .putInt(KEY_PIN_FAIL_COUNT, 0)
                .putLong(KEY_PIN_LOCKOUT_UNTIL_MS, 0L)
                .apply()
        }

        val stored = prefs.getString(KEY_PIN_HASH, null) ?: return false
        val clean = candidate.trim()
        val matched = if (stored.startsWith(PBKDF2_V2_PREFIX)) {
            verifyPbkdf2Hash(clean, stored)
        } else {
            val expected = stored.toByteArray(Charsets.UTF_8)
            val actual = legacySha256(clean).toByteArray(Charsets.UTF_8)
            MessageDigest.isEqual(actual, expected).also { ok ->
                if (ok) {
                    // Seamlessly upgrade legacy SHA-256 PIN to salted PBKDF2-HMAC-SHA256
                    prefs.edit().putString(KEY_PIN_HASH, hashPinPbkdf2(clean)).apply()
                }
            }
        }

        if (matched) {
            prefs.edit()
                .putInt(KEY_PIN_FAIL_COUNT, 0)
                .putLong(KEY_PIN_LOCKOUT_UNTIL_MS, 0L)
                .apply()
        } else {
            val fails = prefs.getInt(KEY_PIN_FAIL_COUNT, 0) + 1
            val nextLockout = if (fails >= MAX_PIN_ATTEMPTS) now + PIN_LOCKOUT_DURATION_MS else 0L
            prefs.edit()
                .putInt(KEY_PIN_FAIL_COUNT, if (nextLockout > 0L) 0 else fails)
                .putLong(KEY_PIN_LOCKOUT_UNTIL_MS, nextLockout)
                .apply()
        }
        return matched
    }

    private fun pbkdf2Bytes(raw: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(raw.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return try {
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun hashPinPbkdf2(raw: String): String {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val derived = pbkdf2Bytes(raw, salt)
        return PBKDF2_V2_PREFIX +
            Base64.encodeToString(salt, Base64.NO_WRAP) +
            ":" +
            Base64.encodeToString(derived, Base64.NO_WRAP)
    }

    private fun verifyPbkdf2Hash(raw: String, stored: String): Boolean {
        val parts = stored.removePrefix(PBKDF2_V2_PREFIX).split(":")
        if (parts.size != 2) return false
        val salt = runCatching { Base64.decode(parts[0], Base64.NO_WRAP) }.getOrNull() ?: return false
        val expected = runCatching { Base64.decode(parts[1], Base64.NO_WRAP) }.getOrNull() ?: return false
        val candidate = pbkdf2Bytes(raw, salt)
        return MessageDigest.isEqual(candidate, expected)
    }

    private fun legacySha256(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest("fluffy_scanner_pin::$raw".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }
}
