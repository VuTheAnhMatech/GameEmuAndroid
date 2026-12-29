package com.vutheanh.gameemuandroid.core.network

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Stores tokens in SharedPreferences, encrypted with an AES-GCM key held by the Android Keystore.
 * Preferences and key are opened lazily so injection on the main thread does no disk or keystore work.
 */
@Singleton
class SecureTokenStore @Inject constructor(
    @ApplicationContext private val context: Context
) : TokenStore {
    private val preferences by lazy { context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE) }
    private val cipher by lazy { KeystoreCipher(KEY_ALIAS) }

    override val accessToken: String?
        get() = read(KEY_ACCESS)

    override val refreshToken: String?
        get() = read(KEY_REFRESH)

    override fun save(accessToken: String?, refreshToken: String?) {
        preferences.edit {
            putEncrypted(KEY_ACCESS, accessToken)
            putEncrypted(KEY_REFRESH, refreshToken)
        }
    }

    override fun clear() {
        preferences.edit {
            remove(KEY_ACCESS)
            remove(KEY_REFRESH)
        }
    }

    private fun read(key: String): String? {
        val stored = preferences.getString(key, null) ?: return null
        return runCatching { cipher.decrypt(stored) }.getOrElse { error ->
            // The keystore key can be lost, e.g. after a device restore. Drop unreadable
            // credentials so the user signs in again instead of the app crashing.
            Timber.w(error, "Discarding unreadable credential")
            clear()
            null
        }
    }

    private fun SharedPreferences.Editor.putEncrypted(key: String, value: String?) = apply {
        if (value == null) {
            remove(key)
        } else {
            runCatching { cipher.encrypt(value) }
                .onSuccess { putString(key, it) }
                .onFailure { error ->
                    Timber.w(error, "Unable to encrypt credential")
                    remove(key)
                }
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "game_emu_android_tokens"
        const val KEY_ALIAS = "game_emu_android_token_key"
        const val KEY_ACCESS = "access_token"
        const val KEY_REFRESH = "refresh_token"
    }
}

private class KeystoreCipher(private val alias: String) {
    private val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
    }

    fun decrypt(stored: String): String {
        val bytes = Base64.decode(stored, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
        return String(cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES), Charsets.UTF_8)
    }

    @Synchronized
    private fun key(): SecretKey =
        keyStore.getKey(alias, null) as? SecretKey ?: KeyGenerator
            .getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            .apply {
                init(
                    KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build()
                )
            }
            .generateKey()

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
