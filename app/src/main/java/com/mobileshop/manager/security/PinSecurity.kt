package com.mobileshop.manager.security

import java.security.MessageDigest
import java.security.SecureRandom

/** Pure PIN logic (no Android classes) so it can be unit tested. */
object PinCrypto {
    const val MIN_LENGTH = 4
    const val MAX_LENGTH = 8
    const val RECOVERY_LENGTH = 10

    fun isValidPin(pin: String): Boolean = pin.length in MIN_LENGTH..MAX_LENGTH && pin.all { it in '0'..'9' }

    fun newSalt(random: SecureRandom = SecureRandom()): String {
        val b = ByteArray(16)
        random.nextBytes(b)
        return hex(b)
    }

    /** A random one-time recovery code of digits, shown to the owner once when the PIN is set. */
    fun newRecoveryCode(random: SecureRandom = SecureRandom()): String =
        buildString { repeat(RECOVERY_LENGTH) { append(random.nextInt(10)) } }

    fun hash(secret: String, salt: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        // Slow the hash down a little (many rounds) so a stolen backup of the settings is hard to brute force.
        var d = md.digest((salt + ":" + secret).toByteArray(Charsets.UTF_8))
        repeat(5_000) { d = md.digest(d + salt.toByteArray(Charsets.UTF_8)) }
        return hex(d)
    }

    fun matches(secret: String, salt: String, expectedHash: String): Boolean =
        MessageDigest.isEqual(hash(secret, salt).toByteArray(), expectedHash.toByteArray())

    private fun hex(b: ByteArray): String = b.joinToString("") { String.format("%02x", it.toInt() and 0xff) }
}

/** How long to make someone wait after wrong PIN attempts. */
object PinPolicy {
    const val FREE_ATTEMPTS = 4
    private const val STEP_MS = 30_000L
    const val MAX_WAIT_MS = 15 * 60_000L

    /** Wait (in ms) imposed after [failures] consecutive wrong attempts; 0 while attempts remain free. */
    fun waitAfter(failures: Int): Long {
        if (failures < FREE_ATTEMPTS) return 0L
        val steps = failures - FREE_ATTEMPTS + 1
        return minOf(MAX_WAIT_MS, STEP_MS * (1L shl minOf(steps - 1, 5)))
    }
}

/**
 * Remaining lockout time that cannot be shortened by changing the phone's date. It trusts the larger of the wall-clock
 * wait (capped, so a clock set far back does not lock someone out for days) and the since-boot clock wait. After a
 * reboot the since-boot clock restarts, so only the wall clock is available then.
 */
object Lockout {
    fun remainingMs(
        blockedUntilWall: Long, blockedUntilElapsed: Long, startedElapsed: Long, nowWall: Long, nowElapsed: Long
    ): Long {
        val wall = minOf(maxOf(0L, blockedUntilWall - nowWall), PinPolicy.MAX_WAIT_MS)
        val rebooted = nowElapsed < startedElapsed
        val mono = if (rebooted) 0L else maxOf(0L, blockedUntilElapsed - nowElapsed)
        return maxOf(wall, mono)
    }
}
