package com.mobileshop.manager.security

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock

/** Stores the PIN as a salted hash (never the PIN itself) in private app preferences. */
class PinStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("lock", Context.MODE_PRIVATE)

    val isEnabled: Boolean get() = prefs.getString(K_PIN_HASH, null) != null

    /** True once the owner has either set a PIN or chosen to skip the first-run offer. */
    var setupDone: Boolean
        get() = prefs.getBoolean(K_SETUP_DONE, false)
        set(v) { prefs.edit().putBoolean(K_SETUP_DONE, v).apply() }

    var failures: Int
        get() = prefs.getInt(K_FAILS, 0)
        private set(v) { prefs.edit().putInt(K_FAILS, v).apply() }

    var blockedUntil: Long
        get() = prefs.getLong(K_BLOCKED, 0L)
        private set(v) { prefs.edit().putLong(K_BLOCKED, v).apply() }

    private var blockedUntilElapsed: Long
        get() = prefs.getLong(K_BLOCKED_E, 0L)
        set(v) { prefs.edit().putLong(K_BLOCKED_E, v).apply() }

    private var blockStartElapsed: Long
        get() = prefs.getLong(K_BLOCK_START_E, 0L)
        set(v) { prefs.edit().putLong(K_BLOCK_START_E, v).apply() }

    /** Uses both the phone clock and the since-boot clock, so changing the date does not skip the wait. */
    fun remainingWaitMs(now: Long = System.currentTimeMillis(), elapsed: Long = SystemClock.elapsedRealtime()): Long =
        Lockout.remainingMs(blockedUntil, blockedUntilElapsed, blockStartElapsed, now, elapsed)

    /** Saves a new PIN and returns the freshly generated recovery code (shown once). */
    fun setPin(pin: String): String {
        val salt = PinCrypto.newSalt()
        val recovery = PinCrypto.newRecoveryCode()
        val rSalt = PinCrypto.newSalt()
        prefs.edit()
            .putString(K_SALT, salt).putString(K_PIN_HASH, PinCrypto.hash(pin, salt))
            .putString(K_R_SALT, rSalt).putString(K_R_HASH, PinCrypto.hash(recovery, rSalt))
            .putInt(K_FAILS, 0).putLong(K_BLOCKED, 0L).putLong(K_BLOCKED_E, 0L).putBoolean(K_SETUP_DONE, true)
            .apply()
        return recovery
    }

    /** Changes the PIN but keeps the existing recovery code. */
    fun changePin(pin: String) {
        val salt = PinCrypto.newSalt()
        prefs.edit().putString(K_SALT, salt).putString(K_PIN_HASH, PinCrypto.hash(pin, salt)).apply()
    }

    fun clear() {
        prefs.edit().remove(K_SALT).remove(K_PIN_HASH).remove(K_R_SALT).remove(K_R_HASH)
            .putInt(K_FAILS, 0).putLong(K_BLOCKED, 0L).putBoolean(K_SETUP_DONE, true).apply()
    }

    /** Result of an attempt: null = accepted, otherwise a message for the screen. */
    fun checkPin(pin: String, now: Long = System.currentTimeMillis(), elapsed: Long = SystemClock.elapsedRealtime()): String? =
        check(pin, K_SALT, K_PIN_HASH, "Wrong PIN", now, elapsed)

    fun checkRecovery(code: String, now: Long = System.currentTimeMillis(), elapsed: Long = SystemClock.elapsedRealtime()): String? =
        check(code.filter { it in '0'..'9' }, K_R_SALT, K_R_HASH, "Wrong recovery code", now, elapsed)

    private fun check(secret: String, saltKey: String, hashKey: String, wrong: String, now: Long, elapsed: Long): String? {
        val wait = remainingWaitMs(now, elapsed)
        if (wait > 0) return "Too many attempts. Try again in ${(wait + 999) / 1000} seconds"
        val salt = prefs.getString(saltKey, null)
        val hash = prefs.getString(hashKey, null)
        if (salt != null && hash != null && PinCrypto.matches(secret, salt, hash)) {
            failures = 0
            blockedUntil = 0L
            blockedUntilElapsed = 0L
            return null
        }
        val f = failures + 1
        failures = f
        val w = PinPolicy.waitAfter(f)
        if (w > 0) {
            blockedUntil = now + w
            blockedUntilElapsed = elapsed + w
            blockStartElapsed = elapsed
        }
        return wrong
    }

    private companion object {
        const val K_SALT = "salt"
        const val K_PIN_HASH = "pin_hash"
        const val K_R_SALT = "recovery_salt"
        const val K_R_HASH = "recovery_hash"
        const val K_FAILS = "failures"
        const val K_BLOCKED = "blocked_until"
        const val K_BLOCKED_E = "blocked_until_elapsed"
        const val K_BLOCK_START_E = "block_start_elapsed"
        const val K_SETUP_DONE = "setup_done"
    }
}

/** Remembers when the last backup file was made, so the app can remind the owner. */
class BackupPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("backup", Context.MODE_PRIVATE)

    var lastBackupAt: Long
        get() = prefs.getLong("last_backup_at", 0L)
        set(v) { prefs.edit().putLong("last_backup_at", v).apply() }
}
