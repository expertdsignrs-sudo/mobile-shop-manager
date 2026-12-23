package com.mobileshop.manager.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.mobileshop.manager.data.AutoBackupCore
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Settings for the automatic daily backup. The optional password is kept encrypted with a key that never leaves the phone's secure store. */
class AutoBackupPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("auto_backup", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(v) { prefs.edit().putBoolean("enabled", v).apply() }

    var folderUri: String?
        get() = prefs.getString("folder_uri", null)
        set(v) { prefs.edit().putString("folder_uri", v).apply() }

    var keep: Int
        get() = AutoBackupCore.normalizeKeep(prefs.getInt("keep", AutoBackupCore.DEFAULT_KEEP))
        set(v) { prefs.edit().putInt("keep", AutoBackupCore.normalizeKeep(v)).apply() }

    var protectedByPassword: Boolean
        get() = prefs.getBoolean("protected", false)
        private set(v) { prefs.edit().putBoolean("protected", v).apply() }

    var lastSuccessAt: Long
        get() = prefs.getLong("last_success_at", 0L)
        set(v) { prefs.edit().putLong("last_success_at", v).apply() }

    var lastAttemptAt: Long
        get() = prefs.getLong("last_attempt_at", 0L)
        set(v) { prefs.edit().putLong("last_attempt_at", v).apply() }

    var lastError: String?
        get() = prefs.getString("last_error", null)
        set(v) { prefs.edit().putString("last_error", v).apply() }

    fun setPassword(password: String) {
        prefs.edit().putString("password_blob", SecretBox.seal(password)).apply()
        protectedByPassword = true
    }

    fun clearPassword() {
        prefs.edit().remove("password_blob").apply()
        protectedByPassword = false
    }

    /** The saved password, or null if none was set or it can no longer be read. */
    fun password(): String? = prefs.getString("password_blob", null)?.let { SecretBox.open(it) }
}

internal object SecretBox {
    private const val ALIAS = "msm_auto_backup_key"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    fun seal(text: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val data = cipher.doFinal(text.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(data, Base64.NO_WRAP)
    }

    fun open(blob: String): String? = try {
        val parts = blob.split(":")
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val data = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(data), Charsets.UTF_8)
    } catch (e: Exception) {
        null
    }
}
