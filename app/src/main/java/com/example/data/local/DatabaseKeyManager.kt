package com.example.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object DatabaseKeyManager {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "stockolmo_db_master_key_v1"
    private const val KEY_FILE_NAME = "stockolmo_db_key.dat"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val PASSPHRASE_RANDOM_BYTES = 32

    private val lock = Any()

    fun getOrCreatePassphrase(context: Context): ByteArray = synchronized(lock) {
        val noBackupDir = context.noBackupFilesDir
        if (!noBackupDir.exists()) noBackupDir.mkdirs()
        val keyFile = File(noBackupDir, KEY_FILE_NAME)
        val masterKey = getOrCreateMasterKey()

        if (keyFile.exists() && keyFile.length() > 16L) {
            val encoded = runCatching { keyFile.readText(Charsets.UTF_8).trim() }.getOrNull()
            if (!encoded.isNullOrEmpty()) {
                val decrypted = runCatching {
                    decryptEnvelope(Base64.decode(encoded, Base64.NO_WRAP), masterKey)
                }.getOrNull()
                if (decrypted != null && decrypted.size == PASSPHRASE_RANDOM_BYTES * 2) {
                    return@synchronized decrypted
                }
            }
        }

        val rawBytes = ByteArray(PASSPHRASE_RANDOM_BYTES)
        SecureRandom().nextBytes(rawBytes)
        val hexPassphrase = rawBytes.joinToString("") { "%02x".format(it) }
            .toByteArray(Charsets.US_ASCII)
        rawBytes.fill(0)

        val envelope = encryptEnvelope(hexPassphrase, masterKey)
        val b64 = Base64.encodeToString(envelope, Base64.NO_WRAP)
        val tmpFile = File(noBackupDir, "$KEY_FILE_NAME.tmp")
        tmpFile.writeText(b64, Charsets.UTF_8)
        if (!tmpFile.renameTo(keyFile)) {
            keyFile.writeText(b64, Charsets.UTF_8)
            tmpFile.delete()
        }
        return@synchronized hexPassphrase
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    internal fun encryptEnvelope(plain: ByteArray, key: SecretKey): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        require(iv.size in 1..255) { "Invalid IV size" }
        val ciphertext = cipher.doFinal(plain)
        return ByteArray(1 + iv.size + ciphertext.size).apply {
            this[0] = iv.size.toByte()
            System.arraycopy(iv, 0, this, 1, iv.size)
            System.arraycopy(ciphertext, 0, this, 1 + iv.size, ciphertext.size)
        }
    }

    internal fun decryptEnvelope(envelope: ByteArray, key: SecretKey): ByteArray {
        require(envelope.size > 2) { "Corrupted key envelope" }
        val ivLen = envelope[0].toInt() and 0xFF
        require(ivLen in 8..32 && envelope.size > 1 + ivLen) { "Invalid IV length" }
        val iv = envelope.copyOfRange(1, 1 + ivLen)
        val ciphertext = envelope.copyOfRange(1 + ivLen, envelope.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }
}
