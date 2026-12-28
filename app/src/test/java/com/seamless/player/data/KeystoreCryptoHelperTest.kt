package com.seamless.player.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeystoreCryptoHelperTest {

    @Test
    fun testIsEncryptedRecognition() {
        assertTrue(KeystoreCryptoHelper.isEncrypted("enc:v1:YWJjZGVmZ2hpamtsbW5vcA=="))
        assertFalse(KeystoreCryptoHelper.isEncrypted("my_legacy_plaintext_api_key_12345"))
        assertFalse(KeystoreCryptoHelper.isEncrypted(""))
        assertFalse(KeystoreCryptoHelper.isEncrypted(null))
    }

    @Test
    fun testDecryptPlaintextPassthrough() {
        // Transparent migration: if the value in SharedPreferences is legacy plaintext,
        // decrypt returns it as-is so callers can use it and re-encrypt in place.
        val legacyKey = "open_subtitles_user_key_998877"
        val result = KeystoreCryptoHelper.decrypt(legacyKey)
        assertEquals(legacyKey, result)
    }

    @Test
    fun testDecryptEmptyOrNull() {
        assertNull(KeystoreCryptoHelper.decrypt(null))
        assertEquals("", KeystoreCryptoHelper.decrypt(""))
    }
}
