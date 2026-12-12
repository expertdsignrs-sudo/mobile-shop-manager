package com.mobileshop.manager

import com.mobileshop.manager.account.Access
import com.mobileshop.manager.account.AccountClient
import com.mobileshop.manager.account.AccountConfig
import com.mobileshop.manager.account.AccountParser
import com.mobileshop.manager.account.AccountPolicy
import com.mobileshop.manager.account.AccountResponse
import com.mobileshop.manager.account.AccountResult
import com.mobileshop.manager.account.AccountSession
import com.mobileshop.manager.account.AccountTransport
import com.mobileshop.manager.account.HttpAccountTransport
import com.mobileshop.manager.util.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class AccountTest {
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private val token = "eyJ1IjoxLCJ2IjoxLCJlIjoxODAwMDAwMDAwfQ.abcdefghijklmnopqrstuvwxyz0123456789"

    private fun okBody(expiresSeconds: Long = now / 1000 + 14 * 86400, extra: String = "") =
        """{"ok":true,"status":"approved","name":"Ali Khan","shop":"Ali Mobiles","email":"ali@example.com","token":"$token","expiresAt":$expiresSeconds$extra}"""

    private fun session(expires: Long = now + 14 * day, refreshed: Long = now) =
        AccountSession("ali@example.com", "Ali Khan", "Ali Mobiles", token, expires, refreshed)

    // ---- parsing
    @Test fun okAnswerBecomesASession() {
        val r = AccountParser.parse(200, okBody(), now, "typed@example.com") as AccountResult.Ok
        assertEquals("ali@example.com", r.session.email)
        assertEquals("Ali Khan", r.session.name)
        assertEquals("Ali Mobiles", r.session.shop)
        assertEquals(token, r.session.token)
        assertEquals(now + 14 * day, r.session.expiresAtMs)
        assertEquals(now, r.session.refreshedAtMs)
    }

    @Test fun missingEmailFallsBackToWhatWasTyped() {
        val body = """{"ok":true,"status":"approved","token":"$token","expiresAt":${now / 1000 + 86400}}"""
        assertEquals("typed@example.com", (AccountParser.parse(200, body, now, "typed@example.com") as AccountResult.Ok).session.email)
    }

    @Test fun deniedStatusesKeepTheirMessage() {
        for (s in listOf("pending", "declined", "blocked", "invalid", "expired")) {
            val r = AccountParser.parse(403, """{"ok":false,"status":"$s","error":"msg $s"}""", now, "a@b.c") as AccountResult.Denied
            assertEquals(s, r.status); assertEquals("msg $s", r.message)
        }
        val blank = AccountParser.parse(403, """{"ok":false,"status":"pending"}""", now, "a@b.c") as AccountResult.Denied
        assertEquals("Your account is waiting for approval.", blank.message)
    }

    @Test fun busyOrBrokenServerIsNotADenial() {
        assertTrue(AccountParser.parse(429, """{"ok":false,"status":"limited","error":"slow down"}""", now, "a@b.c") is AccountResult.Failed)
        assertTrue(AccountParser.parse(500, """{"ok":false,"status":"error","error":"x"}""", now, "a@b.c") is AccountResult.Failed)
        assertTrue(AccountParser.parse(200, "<html>oops</html>", now, "a@b.c") is AccountResult.Failed)
        assertTrue(AccountParser.parse(200, "", now, "a@b.c") is AccountResult.Failed)
        assertTrue(AccountParser.parse(200, "[1,2]", now, "a@b.c") is AccountResult.Failed)
        assertTrue(AccountParser.parse(200, """{"status":"approved"}""", now, "a@b.c") is AccountResult.Failed)
    }

    @Test fun badSuccessAnswersAreRefused() {
        assertTrue(AccountParser.parse(200, okBody().replace(token, "short"), now, "a@b.c") is AccountResult.Failed)
        assertTrue(AccountParser.parse(200, okBody().replace(token, "has space in token has space in token"), now, "a@b.c") is AccountResult.Failed)
        assertTrue(AccountParser.parse(200, okBody(expiresSeconds = now / 1000 - 5), now, "a@b.c") is AccountResult.Failed)
        assertTrue("open-ended sign-in", AccountParser.parse(200, okBody(expiresSeconds = now / 1000 + 400 * 86400), now, "a@b.c") is AccountResult.Failed)
        assertTrue(AccountParser.parse(500, okBody(), now, "a@b.c") is AccountResult.Failed)
        assertTrue(AccountParser.parse(200, okBody().replace("approved", "pending"), now, "a@b.c") is AccountResult.Failed)
    }

    // ---- the 14 day rule
    @Test fun accessRules() {
        assertEquals(Access.SIGN_IN_REQUIRED, AccountPolicy.access(null, now))
        assertEquals(Access.ALLOWED, AccountPolicy.access(session(), now))
        assertEquals(Access.ALLOWED, AccountPolicy.access(session(), now + 13 * day))
        assertEquals(Access.SIGN_IN_REQUIRED, AccountPolicy.access(session(), now + 14 * day))
        assertEquals(Access.SIGN_IN_REQUIRED, AccountPolicy.access(session(), now + 30 * day))
    }

    @Test fun settingTheClockBackDoesNotStretchTheOfflinePeriod() {
        val s = session(refreshed = now + 10 * day, expires = now + 24 * day)
        assertEquals(Access.SIGN_IN_REQUIRED, AccountPolicy.access(s, now))            // 10 days behind
        assertEquals(Access.ALLOWED, AccountPolicy.access(s, now + 10 * day - 3_600_000)) // an hour of drift is fine
    }

    @Test fun refreshTiming() {
        val s = session()
        assertFalse(AccountPolicy.refreshDue(s, now + 5 * 3_600_000))
        assertTrue(AccountPolicy.refreshDue(s, now + 6 * 3_600_000))
        assertTrue(AccountPolicy.refreshDue(s, now - 1))
    }

    @Test fun onlyRealDenialsEndTheSession() {
        for (s in listOf("pending", "declined", "blocked", "invalid", "expired")) assertTrue(s, AccountPolicy.endsSession(s))
        for (s in listOf("limited", "error", "")) assertFalse(s, AccountPolicy.endsSession(s))
    }

    @Test fun daysLeft() {
        assertEquals(14, AccountPolicy.daysLeft(session(), now))
        assertEquals(1, AccountPolicy.daysLeft(session(expires = now + 1), now))
        assertEquals(0, AccountPolicy.daysLeft(session(expires = now - day), now))
    }

    // ---- addresses
    @Test fun onlyTheTwoAccountAddressesAreAllowed() {
        assertTrue(AccountConfig.isApiUrl(AccountConfig.LOGIN_URL))
        assertTrue(AccountConfig.isApiUrl(AccountConfig.REFRESH_URL))
        assertTrue(AccountConfig.LOGIN_URL.startsWith("https://"))
        for (bad in listOf("http://knowlixa.com/api/?a=login", "https://knowlixa.com.evil.test/api/?a=login", "https://evil.test/api/?a=login",
            "https://knowlixa.com/api/?a=login&x=1", "https://knowlixa.com/other", "https://app.knowlixa.com/api/?a=login", "")) {
            assertFalse(bad, AccountConfig.isApiUrl(bad))
        }
    }

    @Test fun transportRefusesOtherAddressesBeforeAnyNetworkUse() {
        val failed = try { HttpAccountTransport.post("https://evil.test/", "{}"); false } catch (e: IllegalArgumentException) { true }
        assertTrue(failed)
    }

    // ---- client with a fake transport
    private class Fake(val reply: () -> AccountResponse) : AccountTransport {
        var url = ""; var body = ""
        override fun post(url: String, jsonBody: String): AccountResponse { this.url = url; body = jsonBody; return reply() }
    }

    @Test fun loginSendsATidyEmailAndGetsASession() {
        val t = Fake { AccountResponse(200, okBody()) }
        val r = AccountClient(t) { now }.login("  Ali@Example.COM ", "pass word \"q\"")
        assertTrue(r is AccountResult.Ok)
        assertEquals(AccountConfig.LOGIN_URL, t.url)
        val sent = Json.parse(t.body) as Map<*, *>
        assertEquals("ali@example.com", sent["email"])
        assertEquals("pass word \"q\"", sent["password"])
    }

    @Test fun refreshSendsOnlyTheToken() {
        val t = Fake { AccountResponse(200, okBody()) }
        AccountClient(t) { now }.refresh(session())
        assertEquals(AccountConfig.REFRESH_URL, t.url)
        assertEquals(mapOf("token" to token), Json.parse(t.body))
    }

    @Test fun noInternetIsAFailureNotADenial() {
        val r = AccountClient(Fake { throw IOException("offline") }) { now }.login("a@b.c", "x")
        assertTrue(r is AccountResult.Failed)
        assertTrue((r as AccountResult.Failed).message.contains("internet"))
    }
}
