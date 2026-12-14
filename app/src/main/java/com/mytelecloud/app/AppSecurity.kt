package com.mytelecloud.app

import android.content.Context
import android.util.Base64
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object AppSecurity {
    private const val PREFS = "my_tele_cloud_security"
    private const val SALT_KEY = "pin_salt"
    private const val HASH_KEY = "pin_hash"
    private const val BIOMETRIC_KEY = "biometric_enabled"
    private const val AUTO_LOCK_TIMEOUT_KEY = "auto_lock_timeout_ms"
    private const val BACKGROUND_AT_KEY = "background_at_ms"

    fun isPinEnabled(context: Context): Boolean =
        prefs(context).contains(HASH_KEY)

    fun isBiometricEnabled(context: Context): Boolean =
        prefs(context).getBoolean(BIOMETRIC_KEY, false)

    fun savePin(context: Context, pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = derive(pin, salt)
        prefs(context).edit()
            .putString(SALT_KEY, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(HASH_KEY, Base64.encodeToString(hash, Base64.NO_WRAP))
            .apply()
    }

    fun verifyPin(context: Context, pin: String): Boolean {
        val p = prefs(context)
        val saltText = p.getString(SALT_KEY, null) ?: return false
        val hashText = p.getString(HASH_KEY, null) ?: return false
        return try {
            val salt = Base64.decode(saltText, Base64.NO_WRAP)
            val expected = Base64.decode(hashText, Base64.NO_WRAP)
            val actual = derive(pin, salt)
            java.security.MessageDigest.isEqual(expected, actual)
        } catch (_: Exception) {
            false
        }
    }

    fun setBiometricEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(BIOMETRIC_KEY, enabled).apply()
    }

    fun getAutoLockTimeout(context: Context): Long =
        prefs(context).getLong(AUTO_LOCK_TIMEOUT_KEY, 60_000L)

    fun setAutoLockTimeout(context: Context, timeoutMs: Long) {
        prefs(context).edit().putLong(AUTO_LOCK_TIMEOUT_KEY, timeoutMs).apply()
    }

    fun setBackgroundTimestamp(context: Context, timestamp: Long) {
        prefs(context).edit().putLong(BACKGROUND_AT_KEY, timestamp).apply()
    }

    fun getBackgroundTimestamp(context: Context): Long =
        prefs(context).getLong(BACKGROUND_AT_KEY, 0L)

    fun clearBackgroundTimestamp(context: Context) {
        prefs(context).edit().remove(BACKGROUND_AT_KEY).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 120_000, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
