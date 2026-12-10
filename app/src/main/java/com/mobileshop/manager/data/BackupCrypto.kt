package com.mobileshop.manager.data

import com.mobileshop.manager.util.Json
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Optional password protection for backup files: AES-256-GCM with a key derived by PBKDF2-HMAC-SHA256.
 * A forgotten password cannot be recovered, so the screen says so. Plain (unprotected) backups still load as before.
 */
object BackupCrypto {
    const val MIN_PASSWORD = 6
    private const val ITERATIONS = 150_000
    private const val MARKER = "msmEncrypted"
    private val AAD = "msm-backup-1".toByteArray(Charsets.UTF_8)

    fun isEncrypted(text: String): Boolean {
        val head = text.trimStart().take(80)
        return head.startsWith("{") && head.contains("\"$MARKER\"")
    }

    fun isValidPassword(p: String): Boolean = p.length >= MIN_PASSWORD

    fun encrypt(plain: String, password: String, random: SecureRandom = SecureRandom()): String {
        if (!isValidPassword(password)) throw BackupException("The password must have at least $MIN_PASSWORD characters.")
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val key = pbkdf2(password, salt, ITERATIONS)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        cipher.updateAAD(AAD)
        val data = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Json.write(
            linkedMapOf(
                MARKER to 1L, "kdf" to "PBKDF2-HMAC-SHA256", "iterations" to ITERATIONS.toLong(),
                "salt" to hex(salt), "iv" to hex(iv), "data" to hex(data)
            )
        )
    }

    fun decrypt(text: String, password: String): String {
        val m = try { Json.parse(text) as? Map<*, *> } catch (e: Exception) { null } ?: throw BackupException("This is not a valid protected backup file.")
        val iterations = (m["iterations"] as? Long)?.toInt()
        val salt = (m["salt"] as? String)?.let { unhex(it) }
        val iv = (m["iv"] as? String)?.let { unhex(it) }
        val data = (m["data"] as? String)?.let { unhex(it) }
        if (m[MARKER] != 1L || iterations == null || iterations !in 10_000..2_000_000 || salt == null || iv == null || iv.size != 12 || data == null) {
            throw BackupException("This is not a valid protected backup file.")
        }
        return try {
            val key = pbkdf2(password, salt, iterations)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
            cipher.updateAAD(AAD)
            String(cipher.doFinal(data), Charsets.UTF_8)
        } catch (e: Exception) {
            throw BackupException("Wrong password, or the file is damaged.")
        }
    }

    /** RFC 8018 PBKDF2 with HMAC-SHA256, one 32-byte block (works on every Android version we support). */
    internal fun pbkdf2(password: String, salt: ByteArray, iterations: Int): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(password.toByteArray(Charsets.UTF_8).let { if (it.isEmpty()) ByteArray(1) else it }, "HmacSHA256"))
        mac.update(salt)
        mac.update(byteArrayOf(0, 0, 0, 1))
        var u = mac.doFinal()
        val t = u.copyOf()
        for (i in 2..iterations) {
            u = mac.doFinal(u)
            for (j in t.indices) t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
        }
        return t
    }

    private const val HEX = "0123456789abcdef"
    private fun hex(b: ByteArray): String {
        val sb = StringBuilder(b.size * 2)
        for (x in b) { val v = x.toInt() and 0xff; sb.append(HEX[v shr 4]).append(HEX[v and 15]) }
        return sb.toString()
    }
    private fun unhex(s: String): ByteArray? {
        if (s.length % 2 != 0) return null
        val out = ByteArray(s.length / 2)
        for (i in out.indices) {
            val h = HEX.indexOf(s[2 * i].lowercaseChar()); val l = HEX.indexOf(s[2 * i + 1].lowercaseChar())
            if (h < 0 || l < 0) return null
            out[i] = ((h shl 4) or l).toByte()
        }
        return out
    }
}
