package com.mizan.finance.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores the user's Fio API Banking token encrypted with an Android Keystore key.
 *
 * The plaintext token is never written to Room, backup files, logs or analytics.
 * The encrypted preference is app-private; Android backup is disabled in the manifest.
 */
class FioTokenVault(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    @Synchronized
    fun save(token: String) {
        require(isValidToken(token)) { "Fio token must contain exactly 64 letters or digits." }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        val iv = cipher.iv
        val payload = byteArrayOf(iv.size.toByte()) + iv + encrypted
        check(preferences.edit().putString(TOKEN_KEY, Base64.encodeToString(payload, Base64.NO_WRAP)).commit()) {
            "Could not securely save the Fio token."
        }
    }

    @Synchronized
    fun read(): String? {
        val encoded = preferences.getString(TOKEN_KEY, null) ?: return null
        return try {
            val payload = Base64.decode(encoded, Base64.NO_WRAP)
            require(payload.isNotEmpty()) { "Invalid encrypted token data." }
            val ivSize = payload[0].toInt() and 0xff
            require(ivSize in 12..16 && payload.size > 1 + ivSize) { "Invalid encrypted token data." }
            val iv = payload.copyOfRange(1, 1 + ivSize)
            val ciphertext = payload.copyOfRange(1 + ivSize, payload.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            cipher.doFinal(ciphertext).toString(Charsets.UTF_8).also {
                check(isValidToken(it)) { "Stored Fio token is invalid." }
            }
        } catch (error: Exception) {
            preferences.edit().remove(TOKEN_KEY).commit()
            if (error is AEADBadTagException) {
                throw IllegalStateException("The saved Fio token is no longer available. Please enter it again.")
            }
            throw IllegalStateException("The saved Fio token could not be decrypted. Please enter it again.")
        }
    }

    @Synchronized
    fun clear() {
        preferences.edit().remove(TOKEN_KEY).commit()
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        keyStore.deleteEntry(KEY_ALIAS)
    }

    fun hasToken(): Boolean = preferences.contains(TOKEN_KEY)

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        private const val PREFERENCES = "mizan_secure_bank_credentials"
        private const val TOKEN_KEY = "fio_api_token_ciphertext"
        private const val KEY_ALIAS = "mizan_fio_api_token_aes_gcm"
        private const val ANDROID_KEY_STORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        fun isValidToken(token: String): Boolean =
            token.length == 64 && token.all { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' }
    }
}
