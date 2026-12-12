package com.mobileshop.manager.account

import com.mobileshop.manager.util.Json
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Sign-in with the account the shopkeeper asked for on knowlixa.com and the admin approved.
 * Pure Kotlin (no Android types) so it can be tested on a plain JVM. Only the account is checked online;
 * the shop's own data never leaves the phone.
 */
object AccountConfig {
    /**
     * When false the app opens without asking for an account. Keep it false until the account service
     * on knowlixa.com is deployed and tested, otherwise nobody could get past the sign-in screen.
     */
    const val REQUIRED = false

    const val API_URL = "https://knowlixa.com/api/"
    const val LOGIN_URL = API_URL + "?a=login"
    const val REFRESH_URL = API_URL + "?a=refresh"
    const val SIGNUP_URL = "https://knowlixa.com/account/"

    /** Ask the server again at most this often while the app is in use. */
    const val REFRESH_INTERVAL_MS = 6L * 60 * 60 * 1000

    /** The phone's clock may be this far behind the last server contact before the app asks for a fresh sign-in. */
    const val CLOCK_SLACK_MS = 24L * 60 * 60 * 1000

    const val CONNECT_TIMEOUT_MS = 10_000
    const val READ_TIMEOUT_MS = 15_000
    const val MAX_RESPONSE_BYTES = 16 * 1024
    const val MAX_TOKEN_LIFETIME_MS = 31L * 24 * 60 * 60 * 1000

    /** The only addresses the app will send a password or token to. */
    fun isApiUrl(url: String): Boolean = url == LOGIN_URL || url == REFRESH_URL
}

/** What the phone remembers after a successful sign-in. The password itself is never stored. */
data class AccountSession(
    val email: String,
    val name: String,
    val shop: String,
    val token: String,
    /** When the server said this sign-in stops working without going online again (about 14 days). */
    val expiresAtMs: Long,
    /** Last time the server confirmed the account. */
    val refreshedAtMs: Long
)

sealed class AccountResult {
    data class Ok(val session: AccountSession) : AccountResult()

    /** The server answered and said no. [status] is pending, declined, blocked, invalid or expired. */
    data class Denied(val status: String, val message: String) : AccountResult()

    /** There was no usable answer (no internet, server busy). The current session is left alone. */
    data class Failed(val message: String) : AccountResult()
}

enum class Access { ALLOWED, SIGN_IN_REQUIRED }

object AccountPolicy {
    fun access(session: AccountSession?, now: Long): Access = when {
        session == null -> Access.SIGN_IN_REQUIRED
        now >= session.expiresAtMs -> Access.SIGN_IN_REQUIRED
        // The clock was set back to stretch the offline period.
        now < session.refreshedAtMs - AccountConfig.CLOCK_SLACK_MS -> Access.SIGN_IN_REQUIRED
        else -> Access.ALLOWED
    }

    fun refreshDue(session: AccountSession, now: Long): Boolean =
        now < session.refreshedAtMs || now - session.refreshedAtMs >= AccountConfig.REFRESH_INTERVAL_MS

    /** A denial that ends the sign-in. Busy or broken servers never do. */
    fun endsSession(status: String): Boolean = status in setOf("pending", "declined", "blocked", "invalid", "expired")

    /** Days of offline use left, for the Settings screen. */
    fun daysLeft(session: AccountSession, now: Long): Int =
        (((session.expiresAtMs - now) + 86_399_999L) / 86_400_000L).toInt().coerceAtLeast(0)
}

object AccountParser {
    private const val BAD = "The account service gave an unexpected answer. Please try again."

    fun parse(httpCode: Int, body: String, now: Long, askedEmail: String): AccountResult {
        val root = try {
            Json.parse(body)
        } catch (e: Exception) {
            return AccountResult.Failed(BAD)
        } as? Map<*, *> ?: return AccountResult.Failed(BAD)

        val ok = root["ok"] as? Boolean ?: return AccountResult.Failed(BAD)
        val status = (root["status"] as? String)?.take(20).orEmpty()
        val message = (root["error"] as? String)?.take(200).orEmpty()

        if (!ok) {
            return when (status) {
                "pending", "declined", "blocked", "invalid", "expired" ->
                    AccountResult.Denied(status, message.ifEmpty { defaultMessage(status) })
                "limited" -> AccountResult.Failed(message.ifEmpty { "Too many attempts. Please wait and try again." })
                else -> AccountResult.Failed(message.ifEmpty { BAD })
            }
        }
        if (httpCode != 200 || status != "approved") return AccountResult.Failed(BAD)

        val token = root["token"] as? String ?: return AccountResult.Failed(BAD)
        if (token.length !in 20..400 || token.any { it.isWhitespace() }) return AccountResult.Failed(BAD)
        val expiresSeconds = root["expiresAt"] as? Long ?: return AccountResult.Failed(BAD)
        val expiresMs = expiresSeconds * 1000L
        // A server mistake must not give an open-ended sign-in.
        if (expiresMs <= now || expiresMs > now + AccountConfig.MAX_TOKEN_LIFETIME_MS) return AccountResult.Failed(BAD)

        return AccountResult.Ok(
            AccountSession(
                email = (root["email"] as? String)?.take(190)?.ifBlank { null } ?: askedEmail,
                name = (root["name"] as? String)?.take(120).orEmpty(),
                shop = (root["shop"] as? String)?.take(160).orEmpty(),
                token = token,
                expiresAtMs = expiresMs,
                refreshedAtMs = now
            )
        )
    }

    fun defaultMessage(status: String): String = when (status) {
        "pending" -> "Your account is waiting for approval."
        "declined" -> "Your account request was declined."
        "blocked" -> "Your account has been blocked."
        "expired" -> "Please sign in again."
        else -> "Email or password is wrong."
    }
}

data class AccountResponse(val code: Int, val body: String)

fun interface AccountTransport {
    @Throws(IOException::class)
    fun post(url: String, jsonBody: String): AccountResponse
}

/** Plain HTTPS POST. No redirects are followed and only the two account addresses are allowed. */
object HttpAccountTransport : AccountTransport {
    override fun post(url: String, jsonBody: String): AccountResponse {
        require(AccountConfig.isApiUrl(url)) { "Not an account address." }
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.instanceFollowRedirects = false
            c.connectTimeout = AccountConfig.CONNECT_TIMEOUT_MS
            c.readTimeout = AccountConfig.READ_TIMEOUT_MS
            c.requestMethod = "POST"
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            c.setRequestProperty("Accept", "application/json")
            c.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val stream = if (code >= 400) c.errorStream else c.inputStream
            val out = ByteArrayOutputStream()
            stream?.use { input ->
                val buf = ByteArray(4096)
                var total = 0
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > AccountConfig.MAX_RESPONSE_BYTES) throw IOException("The answer was too large.")
                    out.write(buf, 0, n)
                }
            }
            return AccountResponse(code, String(out.toByteArray(), Charsets.UTF_8))
        } finally {
            c.disconnect()
        }
    }
}

class AccountClient(
    private val transport: AccountTransport = HttpAccountTransport,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    fun login(email: String, password: String): AccountResult {
        val e = email.trim().lowercase()
        return call(AccountConfig.LOGIN_URL, mapOf("email" to e, "password" to password), e)
    }

    fun refresh(session: AccountSession): AccountResult =
        call(AccountConfig.REFRESH_URL, mapOf("token" to session.token), session.email)

    private fun call(url: String, body: Map<String, String>, email: String): AccountResult = try {
        val r = transport.post(url, Json.write(body))
        AccountParser.parse(r.code, r.body, clock(), email)
    } catch (e: IOException) {
        AccountResult.Failed("Could not reach the account service. Check your internet connection.")
    }
}
