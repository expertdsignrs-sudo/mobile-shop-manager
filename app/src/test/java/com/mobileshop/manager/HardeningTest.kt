package com.mobileshop.manager

import com.mobileshop.manager.data.BackupCrypto
import com.mobileshop.manager.data.BackupException
import com.mobileshop.manager.security.Lockout
import com.mobileshop.manager.security.PinPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class HardeningTest {
    private val sample = """{"format":"x","note":"Rs 1,000 اردو ünï"}"""

    @Test fun encryptedBackupRoundTrips() {
        val enc = BackupCrypto.encrypt(sample, "secret1")
        assertTrue(BackupCrypto.isEncrypted(enc))
        assertFalse(enc.contains("Rs 1,000"))
        assertEquals(sample, BackupCrypto.decrypt(enc, "secret1"))
    }
    @Test fun wrongPasswordIsRefused() {
        val enc = BackupCrypto.encrypt(sample, "secret1")
        var msg = ""
        try { BackupCrypto.decrypt(enc, "secret2") } catch (e: BackupException) { msg = e.message ?: "" }
        assertTrue(msg, msg.contains("Wrong password"))
    }
    @Test fun tamperedFileIsRefused() {
        val enc = BackupCrypto.encrypt(sample, "secret1")
        val i = enc.indexOf("\"data\":\"") + 8
        val flipped = enc.substring(0, i) + (if (enc[i] == 'a') 'b' else 'a') + enc.substring(i + 1)
        var failed = false
        try { BackupCrypto.decrypt(flipped, "secret1") } catch (e: BackupException) { failed = true }
        assertTrue(failed)
    }
    @Test fun eachEncryptionIsDifferent() {
        assertTrue(BackupCrypto.encrypt(sample, "secret1") != BackupCrypto.encrypt(sample, "secret1"))
    }
    @Test fun shortPasswordIsRefused() {
        var failed = false
        try { BackupCrypto.encrypt(sample, "abc") } catch (e: BackupException) { failed = true }
        assertTrue(failed)
    }
    @Test fun plainBackupIsNotMistakenForProtected() {
        assertFalse(BackupCrypto.isEncrypted("""{"format":"mobile-shop-backup","version":6}"""))
        assertFalse(BackupCrypto.isEncrypted(""))
    }
    @Test fun garbageProtectedFileIsRefused() {
        var failed = false
        try { BackupCrypto.decrypt("""{"msmEncrypted":1,"iterations":5,"salt":"zz","iv":"00","data":"00"}""", "secret1") } catch (e: BackupException) { failed = true }
        assertTrue(failed)
    }
    @Test fun keyDerivationMatchesTheStandardPbkdf2() {
        val salt = ByteArray(16) { it.toByte() }
        val mine = BackupCrypto.pbkdf2("correct horse", salt, 3000)
        val ref = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec("correct horse".toCharArray(), salt, 3000, 256)).encoded
        assertTrue(mine.contentEquals(ref))
    }

    // ---- PIN lockout clock
    private val minute = 60_000L
    @Test fun lockoutCannotBeSkippedByMovingTheDateForward() {
        // blocked for 10 min at wall 1_000_000 / elapsed 500_000; person sets the phone date a day ahead
        val left = Lockout.remainingMs(1_000_000 + 10 * minute, 500_000 + 10 * minute, 500_000, 1_000_000 + 86_400_000, 500_000 + 2 * minute)
        assertEquals(8 * minute, left)
    }
    @Test fun lockoutCountsDownNormally() {
        assertEquals(0L, Lockout.remainingMs(1000 + 30_000, 5000 + 30_000, 5000, 1000 + 31_000, 5000 + 31_000))
        assertEquals(20_000L, Lockout.remainingMs(1000 + 30_000, 5000 + 30_000, 5000, 1000 + 10_000, 5000 + 10_000))
    }
    @Test fun clockSetBackDoesNotLockForDays() {
        val left = Lockout.remainingMs(1_000_000 + 30_000, 500_000 + 30_000, 500_000, 1_000_000 - 3 * 86_400_000, 500_000 + 30_000)
        assertTrue(left <= PinPolicy.MAX_WAIT_MS)
    }
    @Test fun afterRebootTheWallClockStillApplies() {
        val left = Lockout.remainingMs(1_000_000 + 5 * minute, 900_000_000, 800_000_000, 1_000_000 + 1 * minute, 10_000)
        assertEquals(4 * minute, left)
    }
}
