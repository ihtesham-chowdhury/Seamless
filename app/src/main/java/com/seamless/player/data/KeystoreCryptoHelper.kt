package com.seamless.player.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed AES-256-GCM encryption helper for sensitive credentials stored in SharedPreferences.
 * Prepends "enc:v1:" to distinguish encrypted values from legacy plaintext entries and enable
 * seamless, transparent in-place migration.
 */
object KeystoreCryptoHelper {
    private const val TAG = "KeystoreCryptoHelper"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "seamless_credentials_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    const val PREFIX_V1 = "enc:v1:"
    private const val GCM_IV_LENGTH = 12
    private const val GCM_TAG_LENGTH = 128

    fun isEncrypted(value: String?): Boolean {
        return value != null && value.startsWith(PREFIX_V1)
    }

    @Synchronized
    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE)
        keyStore.load(null)

        if (keyStore.containsAlias(KEY_ALIAS)) {
            val entry = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
            if (entry != null) return entry.secretKey
        }

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()

        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    /**
     * Encrypts plaintext using AES-256-GCM with a random 12-byte IV.
     * Returns "enc:v1:<Base64(IV + Ciphertext)>".
     */
    fun encrypt(plaintext: String?): String? {
        if (plaintext == null) return null
        if (plaintext.isEmpty()) return ""
        if (isEncrypted(plaintext)) return plaintext

        return try {
            val secretKey = getOrCreateSecretKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))

            val combined = ByteArray(iv.size + cipherBytes.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)

            PREFIX_V1 + Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (e: Exception) {
            Log.e(TAG, "Encryption failed: ${e.message}", e)
            plaintext
        }
    }

    /**
     * Decrypts "enc:v1:<Base64(IV + Ciphertext)>". If the input is legacy plaintext,
     * returns it as-is for migration. Returns empty string if corrupt/tampered.
     */
    fun decrypt(encryptedOrPlain: String?): String? {
        if (encryptedOrPlain == null) return null
        if (encryptedOrPlain.isEmpty()) return ""
        if (!isEncrypted(encryptedOrPlain)) {
            return encryptedOrPlain
        }

        val payload = encryptedOrPlain.removePrefix(PREFIX_V1)
        return try {
            val combined = Base64.decode(payload, Base64.NO_WRAP)
            if (combined.size < GCM_IV_LENGTH) {
                Log.w(TAG, "Corrupted ciphertext payload: too short")
                return ""
            }

            val iv = ByteArray(GCM_IV_LENGTH)
            val cipherBytes = ByteArray(combined.size - GCM_IV_LENGTH)
            System.arraycopy(combined, 0, iv, 0, GCM_IV_LENGTH)
            System.arraycopy(combined, GCM_IV_LENGTH, cipherBytes, 0, cipherBytes.size)

            val secretKey = getOrCreateSecretKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH, iv))
            val decryptedBytes = cipher.doFinal(cipherBytes)
            String(decryptedBytes, Charsets.UTF_8)
        } catch (e: AEADBadTagException) {
            Log.e(TAG, "AEAD authentication tag mismatch (corrupted or wrong key): ${e.message}")
            ""
        } catch (e: Exception) {
            Log.e(TAG, "Decryption failed: ${e.message}", e)
            ""
        }
    }
}
