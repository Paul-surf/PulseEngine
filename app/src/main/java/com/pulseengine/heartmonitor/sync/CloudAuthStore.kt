package com.pulseengine.heartmonitor.sync

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import net.openid.appauth.AuthState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object CloudAuthStore {
    private const val PREFS = "pulse_cloud_auth"
    private const val STATE_KEY = "encrypted_auth_state"
    private const val KEY_ALIAS = "pulse_cloud_auth_aes"
    private val _signedIn = MutableStateFlow(false)
    val signedIn = _signedIn.asStateFlow()

    fun load(context: Context): AuthState? {
        val encoded = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(STATE_KEY, null)
            ?: return null
        return runCatching {
            AuthState.jsonDeserialize(decrypt(Base64.decode(encoded, Base64.NO_WRAP)))
        }.onFailure {
            clear(context)
        }.getOrNull()?.also { _signedIn.value = it.isAuthorized }
    }

    fun save(context: Context, state: AuthState) {
        val encrypted = encrypt(state.jsonSerializeString())
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(STATE_KEY, Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .apply()
        _signedIn.value = state.isAuthorized
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(STATE_KEY).apply()
        _signedIn.value = false
    }

    fun isConfigured(): Boolean = CloudConfig.apiBaseUrl.isNotBlank() && CloudConfig.accessClientId.isNotBlank()

    private fun encrypt(value: String): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ciphertext = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return cipher.iv + ciphertext
    }

    private fun decrypt(value: ByteArray): String {
        require(value.size > 12) { "Invalid encrypted auth state" }
        val iv = value.copyOfRange(0, 12)
        val ciphertext = value.copyOfRange(12, value.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext).toString(Charsets.UTF_8)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }
}
