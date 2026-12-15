package com.example.data.storage

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * AES-256-GCM at-rest encryption helper for the Notes Vault (`VAULT_RAW_DIR`, `VAULT_ITEMS_DIR`,
 * `VAULT_NOTE_META_DIR`, and sensitive Room columns).
 *
 * - Uses AndroidKeyStore hardware-backed AES-256-GCM master key on Android devices.
 * - Falls back to a local random AES-256 key only when the AndroidKeyStore provider is unavailable
 *   (e.g., JVM/Robolectric unit test environments).
 * - Preserves full backwards compatibility with legacy unencrypted Vault text and files by checking
 *   explicit version prefixes/magic headers before decrypting.
 */
object NotesVaultCryptoHelper {

    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val MASTER_KEY_ALIAS = "fluffy_notes_vault_aes256_master"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val IV_SIZE = 12

    private const val TEXT_PREFIX = "FLUFFY_VENC_V1:"
    private val FILE_MAGIC = "FLUFFY_FENC_V1\u0000".toByteArray(Charsets.US_ASCII)

    private const val FALLBACK_PREFS = "fluffy_vault_keystore_fallback"
    private const val KEY_FALLBACK_AES = "aes256_master_fallback_b64"

    private val keyLock = Any()

    private fun getOrCreateMasterKey(context: Context): SecretKey {
        synchronized(keyLock) {
            val keystoreKey = runCatching {
                val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
                (keyStore.getKey(MASTER_KEY_ALIAS, null) as? SecretKey) ?: run {
                    val keyGenerator = KeyGenerator.getInstance(
                        KeyProperties.KEY_ALGORITHM_AES,
                        KEYSTORE_PROVIDER
                    )
                    val spec = KeyGenParameterSpec.Builder(
                        MASTER_KEY_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build()
                    keyGenerator.init(spec)
                    keyGenerator.generateKey()
                }
            }.getOrNull()
            if (keystoreKey != null) return keystoreKey

            // Fallback for headless JVM/Robolectric unit tests lacking AndroidKeyStore
            val prefs = context.applicationContext.getSharedPreferences(FALLBACK_PREFS, Context.MODE_PRIVATE)
            val existingB64 = prefs.getString(KEY_FALLBACK_AES, null)
            if (!existingB64.isNullOrBlank()) {
                val decoded = runCatching { Base64.decode(existingB64, Base64.NO_WRAP) }.getOrNull()
                if (decoded != null && decoded.size == 32) {
                    return SecretKeySpec(decoded, "AES")
                }
            }
            val raw = ByteArray(32)
            SecureRandom().nextBytes(raw)
            prefs.edit().putString(KEY_FALLBACK_AES, Base64.encodeToString(raw, Base64.NO_WRAP)).apply()
            return SecretKeySpec(raw, "AES")
        }
    }

    fun isEncryptedText(value: String): Boolean = value.startsWith(TEXT_PREFIX)

    fun encryptText(context: Context, plain: String): String {
        if (plain.isEmpty() || isEncryptedText(plain)) return plain
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey(context))
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val payload = ByteArray(IV_SIZE + cipherText.size).apply {
            System.arraycopy(iv, 0, this, 0, IV_SIZE)
            System.arraycopy(cipherText, 0, this, IV_SIZE, cipherText.size)
        }
        return TEXT_PREFIX + Base64.encodeToString(payload, Base64.NO_WRAP)
    }

    fun decryptText(context: Context, stored: String): String {
        if (stored.isEmpty() || !isEncryptedText(stored)) return stored
        return runCatching {
            val payload = Base64.decode(stored.removePrefix(TEXT_PREFIX), Base64.NO_WRAP)
            if (payload.size <= IV_SIZE) return ""
            val iv = payload.copyOfRange(0, IV_SIZE)
            val cipherText = payload.copyOfRange(IV_SIZE, payload.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(context), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherText), Charsets.UTF_8)
        }.getOrDefault("")
    }

    fun isEncryptedBytes(bytes: ByteArray): Boolean {
        if (bytes.size < FILE_MAGIC.size + IV_SIZE) return false
        for (i in FILE_MAGIC.indices) {
            if (bytes[i] != FILE_MAGIC[i]) return false
        }
        return true
    }

    fun isEncryptedFile(file: File): Boolean {
        if (!file.exists() || !file.isFile || file.length() < FILE_MAGIC.size + IV_SIZE) return false
        return runCatching {
            FileInputStream(file).use { input ->
                val header = ByteArray(FILE_MAGIC.size)
                val read = readFully(input, header)
                read == FILE_MAGIC.size && header.contentEquals(FILE_MAGIC)
            }
        }.getOrDefault(false)
    }

    fun encryptBytes(context: Context, plain: ByteArray): ByteArray {
        if (isEncryptedBytes(plain)) return plain
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey(context))
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plain)
        return ByteArray(FILE_MAGIC.size + IV_SIZE + cipherText.size).apply {
            System.arraycopy(FILE_MAGIC, 0, this, 0, FILE_MAGIC.size)
            System.arraycopy(iv, 0, this, FILE_MAGIC.size, IV_SIZE)
            System.arraycopy(cipherText, 0, this, FILE_MAGIC.size + IV_SIZE, cipherText.size)
        }
    }

    fun decryptBytes(context: Context, payload: ByteArray): ByteArray {
        if (!isEncryptedBytes(payload)) return payload
        val ivStart = FILE_MAGIC.size
        val iv = payload.copyOfRange(ivStart, ivStart + IV_SIZE)
        val cipherText = payload.copyOfRange(ivStart + IV_SIZE, payload.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(context), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(cipherText)
    }

    fun writeEncryptedFile(context: Context, destFile: File, plainBytes: ByteArray) {
        destFile.parentFile?.mkdirs()
        val tmpFile = File(destFile.parentFile, "${destFile.name}.part")
        FileOutputStream(tmpFile).use { out ->
            out.write(encryptBytes(context, plainBytes))
            out.flush()
            runCatching { out.fd.sync() }
        }
        if (destFile.exists()) destFile.delete()
        if (!tmpFile.renameTo(destFile)) {
            tmpFile.copyTo(destFile, overwrite = true)
            tmpFile.delete()
        }
    }

    fun encryptStreamToFile(
        context: Context,
        input: InputStream,
        destFile: File,
        sha256Out: MessageDigest? = null
    ): Long {
        destFile.parentFile?.mkdirs()
        val tmpFile = File(destFile.parentFile, "${destFile.name}.part")
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey(context))
        val iv = cipher.iv
        require(iv.size == IV_SIZE) { "Unexpected GCM IV size: ${iv.size}" }

        var totalPlainBytes = 0L
        FileOutputStream(tmpFile).use { output ->
            output.write(FILE_MAGIC)
            output.write(iv)

            val buffer = ByteArray(64 * 1024)
            var read: Int
            while (input.read(buffer).also { read = it } != -1) {
                totalPlainBytes += read
                sha256Out?.update(buffer, 0, read)
                val encryptedChunk = cipher.update(buffer, 0, read)
                if (encryptedChunk != null && encryptedChunk.isNotEmpty()) {
                    output.write(encryptedChunk)
                }
            }
            val finalBytes = cipher.doFinal()
            if (finalBytes != null && finalBytes.isNotEmpty()) {
                output.write(finalBytes)
            }
            output.flush()
            runCatching { output.fd.sync() }
        }

        if (destFile.exists()) destFile.delete()
        if (!tmpFile.renameTo(destFile)) {
            tmpFile.copyTo(destFile, overwrite = true)
            tmpFile.delete()
        }
        return totalPlainBytes
    }

    fun decryptFileToStream(
        context: Context,
        srcFile: File,
        output: OutputStream,
        sha256Out: MessageDigest? = null
    ) {
        if (!srcFile.exists()) return
        BufferedInputStream(FileInputStream(srcFile)).use { input ->
            val header = ByteArray(FILE_MAGIC.size)
            val headerRead = readFully(input, header)
            val hasMagic = headerRead == FILE_MAGIC.size && header.contentEquals(FILE_MAGIC)

            if (!hasMagic) {
                // Legacy unencrypted file
                if (headerRead > 0) {
                    sha256Out?.update(header, 0, headerRead)
                    output.write(header, 0, headerRead)
                }
                val buf = ByteArray(64 * 1024)
                var read: Int
                while (input.read(buf).also { read = it } != -1) {
                    sha256Out?.update(buf, 0, read)
                    output.write(buf, 0, read)
                }
                output.flush()
                return
            }

            val iv = ByteArray(IV_SIZE)
            val ivRead = readFully(input, iv)
            if (ivRead != IV_SIZE) {
                throw IllegalStateException("Corrupt encrypted Vault file header")
            }

            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(context), GCMParameterSpec(GCM_TAG_BITS, iv))

            val buf = ByteArray(64 * 1024)
            var read: Int
            while (input.read(buf).also { read = it } != -1) {
                val plainChunk = cipher.update(buf, 0, read)
                if (plainChunk != null && plainChunk.isNotEmpty()) {
                    sha256Out?.update(plainChunk)
                    output.write(plainChunk)
                }
            }
            val finalPlain = cipher.doFinal()
            if (finalPlain != null && finalPlain.isNotEmpty()) {
                sha256Out?.update(finalPlain)
                output.write(finalPlain)
            }
            output.flush()
        }
    }

    fun readDecryptedFileBytes(context: Context, srcFile: File): ByteArray? {
        if (!srcFile.exists()) return null
        return runCatching {
            val out = ByteArrayOutputStream(srcFile.length().toInt().coerceAtLeast(64))
            decryptFileToStream(context, srcFile, out)
            out.toByteArray()
        }.getOrNull()
    }

    fun decryptFileToTempFile(context: Context, srcFile: File, tempFile: File): Boolean {
        if (!srcFile.exists()) return false
        val partFile = File(tempFile.parentFile, "${tempFile.name}.part")
        return runCatching {
            tempFile.parentFile?.mkdirs()
            FileOutputStream(partFile).use { out ->
                decryptFileToStream(context, srcFile, out)
                out.flush()
            }
            if (tempFile.exists()) tempFile.delete()
            if (!partFile.renameTo(tempFile)) {
                partFile.copyTo(tempFile, overwrite = true)
                partFile.delete()
            }
            true
        }.onFailure {
            runCatching { partFile.delete() }
            runCatching { tempFile.delete() }
        }.getOrDefault(false)
    }

    fun computeDecryptedFileSha256(context: Context, srcFile: File): String? {
        if (!srcFile.exists()) return null
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            val sink = object : OutputStream() {
                override fun write(b: Int) {}
                override fun write(b: ByteArray, off: Int, len: Int) {}
            }
            decryptFileToStream(context, srcFile, sink, sha256Out = digest)
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }

    private fun readFully(input: InputStream, target: ByteArray): Int {
        var total = 0
        while (total < target.size) {
            val read = input.read(target, total, target.size - total)
            if (read == -1) break
            total += read
        }
        return total
    }
}
