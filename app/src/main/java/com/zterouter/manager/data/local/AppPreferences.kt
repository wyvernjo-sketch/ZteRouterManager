package com.zterouter.manager.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.zterouter.manager.data.model.FirmwareProfile
import com.zterouter.manager.data.model.RouterCredentials
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Local storage backed by Android Keystore (AES-GCM) for router credentials,
 * plus friendly device names and local GB quota reminders.
 */
class AppPreferences(context: Context) {

    private val prefs = context.getSharedPreferences("zte_router_prefs", Context.MODE_PRIVATE)

    fun saveCredentials(creds: RouterCredentials, rememberPassword: Boolean) {
        prefs.edit()
            .putString(KEY_HOST, creds.host)
            .putString(KEY_USER, creds.username)
            .putString(KEY_PROFILE, creds.profile.name)
            .putBoolean(KEY_REMEMBER, rememberPassword)
            .apply()
        if (rememberPassword && creds.password.isNotEmpty()) {
            prefs.edit().putString(KEY_PWD_ENC, encrypt(creds.password)).apply()
        } else {
            prefs.edit().remove(KEY_PWD_ENC).apply()
        }
    }

    fun loadCredentials(): RouterCredentials {
        val remember = prefs.getBoolean(KEY_REMEMBER, true)
        val pwd = if (remember) {
            prefs.getString(KEY_PWD_ENC, null)?.let { decrypt(it) }.orEmpty()
        } else ""
        val profileName = prefs.getString(KEY_PROFILE, FirmwareProfile.AUTO.name)
        val profile = runCatching { FirmwareProfile.valueOf(profileName ?: "AUTO") }
            .getOrDefault(FirmwareProfile.AUTO)
        return RouterCredentials(
            host = prefs.getString(KEY_HOST, "192.168.1.1") ?: "192.168.1.1",
            username = prefs.getString(KEY_USER, "admin") ?: "admin",
            password = pwd,
            profile = profile
        )
    }

    fun isRememberPassword(): Boolean = prefs.getBoolean(KEY_REMEMBER, true)

    fun clearCredentials() {
        prefs.edit()
            .remove(KEY_PWD_ENC)
            .apply()
    }

    fun saveDeviceAlias(mac: String, alias: String) {
        val key = "$PREFIX_ALIAS$mac"
        if (alias.isBlank()) prefs.edit().remove(key).apply()
        else prefs.edit().putString(key, alias.trim()).apply()
    }

    fun getDeviceAlias(mac: String): String? = prefs.getString("$PREFIX_ALIAS$mac", null)

    fun saveLocalQuotaAlertGb(mac: String, quotaGb: Double?) {
        val key = "$PREFIX_QUOTA$mac"
        if (quotaGb == null || quotaGb <= 0.0) prefs.edit().remove(key).apply()
        else prefs.edit().putFloat(key, quotaGb.toFloat()).apply()
    }

    fun getLocalQuotaAlertGb(mac: String): Double? {
        val key = "$PREFIX_QUOTA$mac"
        return if (prefs.contains(key)) prefs.getFloat(key, 0f).toDouble() else null
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        return runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            Base64.encodeToString(iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(cipherText, Base64.NO_WRAP)
        }.getOrDefault("")
    }

    private fun decrypt(encoded: String): String {
        return runCatching {
            val parts = encoded.split(":")
            if (parts.size != 2) return ""
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val data = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(data), Charsets.UTF_8)
        }.getOrDefault("")
    }

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "zte_router_manager_pwd_key"
        private const val KEY_HOST = "host"
        private const val KEY_USER = "username"
        private const val KEY_PWD_ENC = "password_enc"
        private const val KEY_PROFILE = "profile"
        private const val KEY_REMEMBER = "remember_pwd"
        private const val PREFIX_ALIAS = "alias_"
        private const val PREFIX_QUOTA = "quota_"
    }
}
