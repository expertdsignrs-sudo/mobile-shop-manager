package com.mobileshop.manager

import com.mobileshop.manager.update.ApkIdentity
import com.mobileshop.manager.update.MetadataFetcher
import com.mobileshop.manager.update.SecureHttp
import com.mobileshop.manager.update.Sha256
import com.mobileshop.manager.update.SignerInfo
import com.mobileshop.manager.update.SigningPolicy
import com.mobileshop.manager.update.UpdateConfig
import com.mobileshop.manager.update.UpdateDecision
import com.mobileshop.manager.update.UpdateException
import com.mobileshop.manager.update.UpdateInfo
import com.mobileshop.manager.update.UpdateParser
import com.mobileshop.manager.update.UpdatePolicy
import com.mobileshop.manager.update.UrlPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

class UpdateTest {
    private val gh = UrlPolicy.github()
    private val sha = "a".repeat(64)
    private val goodUrl = "https://github.com/expertdsignrs-sudo/mobile-shop-manager/releases/download/v1.2.0/app.apk"

    private fun json(code: String = "26", url: String = goodUrl, s: String = sha, extra: String = "") =
        """{"versionCode":$code,"versionName":"1.2.0","apkDownloadUrl":"$url","sha256":"$s","releaseNotes":"Fixes","minimumSupportedVersion":1,"forceUpdate":false$extra}"""

    private fun info(code: Int = 26, min: Int = 1, force: Boolean = false) =
        UpdateInfo(code, "1.2.0", goodUrl, sha, "n", min, force)

    // ---- metadata parsing
    @Test fun parsesAllSevenFields() {
        val i = UpdateParser.parse(json(), gh)
        assertEquals(26, i.versionCode); assertEquals("1.2.0", i.versionName); assertEquals(goodUrl, i.apkDownloadUrl)
        assertEquals(sha, i.sha256); assertEquals("Fixes", i.releaseNotes); assertEquals(1, i.minimumSupportedVersion); assertFalse(i.forceUpdate)
    }
    @Test fun roundTripsThroughJson() {
        val i = info(force = true)
        assertEquals(i, UpdateParser.parse(UpdateParser.toJson(i), gh))
    }
    @Test fun rejectsBadMetadata() {
        val bad = listOf(
            "not json", "[]", json(code = "0"), json(code = "\"x\""), json(s = "zz"), json(s = "a".repeat(63)),
            json(url = "http://github.com/expertdsignrs-sudo/mobile-shop-manager/releases/download/v1/a.apk"),
            json(url = "https://evil.example.com/expertdsignrs-sudo/mobile-shop-manager/releases/download/v1/a.apk"),
            json(url = "https://github.com/someone-else/other/releases/download/v1/a.apk"),
            json(url = "https://github.com/expertdsignrs-sudo/mobile-shop-manager/releases/../../../evil/a.apk"),
            json(url = "https://user@github.com/expertdsignrs-sudo/mobile-shop-manager/releases/download/v1/a.apk"),
            """{"versionName":"1","apkDownloadUrl":"$goodUrl","sha256":"$sha"}"""
        )
        for (b in bad) {
            var rejected = false
            try { UpdateParser.parse(b, gh) } catch (e: UpdateException) { rejected = true }
            assertTrue("should reject: $b", rejected)
        }
    }
    @Test fun optionalFieldsDefaultSafely() {
        val i = UpdateParser.parse("""{"versionCode":5,"versionName":"1.5","apkDownloadUrl":"$goodUrl","sha256":"$sha"}""", gh)
        assertFalse(i.forceUpdate); assertEquals(1, i.minimumSupportedVersion); assertEquals("", i.releaseNotes)
    }
    @Test fun minimumIsClampedToTheReleaseItself() {
        assertEquals(26, UpdateParser.parse(json(extra = "").replace("\"minimumSupportedVersion\":1", "\"minimumSupportedVersion\":999"), gh).minimumSupportedVersion)
    }
    @Test fun uppercaseChecksumIsNormalised() {
        assertEquals(sha, UpdateParser.parse(json(s = "A".repeat(64)), gh).sha256)
    }

    // ---- version logic
    @Test fun newerOnlyWhenHigherBuildNumber() {
        assertTrue(UpdatePolicy.isNewer(25, info(26)))
        assertFalse(UpdatePolicy.isNewer(26, info(26)))
        assertFalse(UpdatePolicy.isNewer(30, info(26)))
    }
    @Test fun forcedByFlagOrByMinimumVersion() {
        assertFalse(UpdatePolicy.isForced(25, info(26)))
        assertTrue(UpdatePolicy.isForced(25, info(26, force = true)))
        assertTrue(UpdatePolicy.isForced(10, info(26, min = 20)))
        assertFalse(UpdatePolicy.isForced(20, info(26, min = 20)))
        assertFalse(UpdatePolicy.isForced(26, info(26, force = true))) // already current: nothing to force
    }
    @Test fun noDialogWhenUpToDate() {
        assertTrue(UpdatePolicy.decide(26, info(26), 0, 1000, 0, 0, false) is UpdateDecision.None)
        assertTrue(UpdatePolicy.decide(26, null, 0, 1000, 0, 0, false) is UpdateDecision.None)
    }
    @Test fun optionalUpdateShowsThenRemindLaterHidesForADay() {
        val now = 10_000_000_000L
        assertTrue(UpdatePolicy.decide(25, info(26), now, now, 0, 0, false) is UpdateDecision.Optional)
        val until = now + UpdateConfig.SNOOZE_MS
        assertTrue(UpdatePolicy.decide(25, info(26), now, now + 1000, 26, until, false) is UpdateDecision.None)
        // a day later it asks again
        assertTrue(UpdatePolicy.decide(25, info(26), now, until + 1, 26, until, false) is UpdateDecision.Optional)
        // a newer release is not hidden by the old snooze
        assertTrue(UpdatePolicy.decide(25, info(27), now, now + 1000, 26, until, false) is UpdateDecision.Optional)
        // a person pressing "Check for updates" always sees it
        assertTrue(UpdatePolicy.decide(25, info(26), now, now + 1000, 26, until, true) is UpdateDecision.Optional)
    }
    @Test fun forcedUpdateCannotBeSnoozed() {
        val now = 10_000_000_000L
        assertTrue(UpdatePolicy.decide(25, info(26, force = true), now, now, 26, now + 999999, false) is UpdateDecision.Forced)
    }
    @Test fun staleForcedUpdateDoesNotLockSomeoneOutWhileOffline() {
        val fetched = 10_000_000_000L
        val later = fetched + UpdateConfig.FORCE_CACHE_MAX_AGE_MS + 1
        assertTrue(UpdatePolicy.decide(25, info(26, force = true), fetched, later, 0, 0, false) is UpdateDecision.Optional)
        assertTrue(UpdatePolicy.decide(25, info(26, force = true), fetched, later, 0, 0, true) is UpdateDecision.Forced)
    }
    @Test fun launchCheckIsThrottled() {
        val now = 100_000_000_000L
        assertTrue(UpdatePolicy.shouldCheck(0, now, false))
        assertFalse(UpdatePolicy.shouldCheck(now - 1000, now, false))
        assertFalse(UpdatePolicy.shouldCheck(now - UpdateConfig.CHECK_INTERVAL_MS + 1, now, false))
        assertTrue(UpdatePolicy.shouldCheck(now - UpdateConfig.CHECK_INTERVAL_MS, now, false))
        assertTrue(UpdatePolicy.shouldCheck(now + 5000, now, false)) // clock moved back
        assertTrue(UpdatePolicy.shouldCheck(now - 1, now, true))
    }

    // ---- checksum
    @Test fun sha256MatchesKnownVectors() {
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", Sha256.hex(ByteArray(0)))
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Sha256.hex("abc".toByteArray()))
        assertTrue(Sha256.matches("BA7816BF8F01CFEA414140DE5DAE2223B00361A396177A9CB410FF61F20015AD", "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"))
    }

    // ---- APK identity
    @Test fun identityChecks() {
        val i = info(26)
        val k = SignerInfo(setOf("cert1"))
        assertNull(ApkIdentity.problem("p.app", k, i, "p.app", 26, k))
        assertTrue(ApkIdentity.problem("p.app", k, i, "p.other", 26, k)!!.contains("different app"))
        assertTrue(ApkIdentity.problem("p.app", k, i, "p.app", 25, k)!!.contains("not the version"))
        assertTrue(ApkIdentity.problem("p.app", k, i, "p.app", 26, SignerInfo(setOf("cert2")))!!.contains("different key"))
        assertTrue(ApkIdentity.problem("p.app", k, i, null, 26, k)!!.contains("not a valid"))
        assertNull(ApkIdentity.problem("p.app", k, i, "p.app", 26, SignerInfo.NONE)) // unpinned and unreadable: Android enforces at install
    }

    private val old = "a".repeat(64)
    private val new = "b".repeat(64)
    private val evil = "c".repeat(64)

    @Test fun policyAllowsWhatEachAndroidVersionCanShow() {
        val unpinned = SigningPolicy.of(old, "NOT-SET", 28)
        assertEquals(setOf(old), unpinned.allowedFor(24))
        assertEquals(setOf(old), unpinned.allowedFor(34))
        val rotated = SigningPolicy.of(old, new, 28)
        assertEquals(setOf(old, new), rotated.allowedFor(24))   // Android 7 / 8: cannot rotate, still shows the old certificate
        assertEquals(setOf(old, new), rotated.allowedFor(27))
        assertEquals(setOf(new), rotated.allowedFor(28))        // Android 9 and newer: only the new key
        assertEquals(setOf(new), rotated.allowedFor(34))
        assertTrue(SigningPolicy.of("", "", 28).allowedFor(30).isEmpty()) // nothing configured: no pin
    }

    @Test fun rotatedUpdateIsAcceptedByPhonesThatHaveTheOldKey() {
        val i = info(30)
        val installedOld = SignerInfo(setOf(old))
        val rotatedApk = SignerInfo(setOf(new), setOf(old, new))           // new key, lineage old -> new
        val allowed = SigningPolicy.of(old, new, 28).allowedFor(30)
        assertNull(ApkIdentity.problem("p.app", installedOld, i, "p.app", 30, rotatedApk, allowed))
        // Already rotated phone updating to the next rotated build.
        assertNull(ApkIdentity.problem("p.app", SignerInfo(setOf(new), setOf(old, new)), i, "p.app", 30, rotatedApk, allowed))
    }

    @Test fun oldKeyAloneIsRefusedOnceTheNewKeyIsPinned() {
        val i = info(30)
        val oldOnly = SignerInfo(setOf(old))
        val allowed = SigningPolicy.of(old, new, 28).allowedFor(30)
        assertTrue(ApkIdentity.problem("p.app", oldOnly, i, "p.app", 30, oldOnly, allowed)!!.contains("official key"))
        // ...but on Android 8.1 and older the same file is the only kind that can exist, so it is accepted there.
        assertNull(ApkIdentity.problem("p.app", oldOnly, i, "p.app", 30, oldOnly, SigningPolicy.of(old, new, 28).allowedFor(26)))
    }

    @Test fun strangerWhoHoldsTheOldKeyCannotRotateToTheirOwnKey() {
        val i = info(30)
        val forged = SignerInfo(setOf(evil), setOf(old, evil)) // lineage signed with the public old key, current signer is the attacker's
        val allowed = SigningPolicy.of(old, new, 28).allowedFor(30)
        assertTrue(ApkIdentity.problem("p.app", SignerInfo(setOf(old)), i, "p.app", 30, forged, allowed)!!.contains("official key"))
    }

    @Test fun rotatedPhoneRefusesAnApkThatIsNotItsDescendant() {
        val i = info(30)
        val installedRotated = SignerInfo(setOf(new), setOf(old, new))
        val oldOnly = SignerInfo(setOf(old))
        // Unpinned build (policy not set): the continuity rule alone must still reject going back to the old key.
        assertTrue(ApkIdentity.problem("p.app", installedRotated, i, "p.app", 30, oldOnly)!!.contains("different key"))
    }

    @Test fun pinnedBuildRefusesWhenTheDownloadedSignatureCannotBeRead() {
        val allowed = SigningPolicy.of(old, new, 28).allowedFor(30)
        assertTrue(ApkIdentity.problem("p.app", SignerInfo(setOf(old)), info(30), "p.app", 30, SignerInfo.NONE, allowed)!!.contains("Could not check"))
    }

    // ---- real downloads against a local server
    /** A tiny HTTP server on plain sockets (Android's unit-test classpath has no com.sun HTTP server). */
    private class TestServer : AutoCloseable {
        val socket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        val port get() = socket.localPort
        private val big = ByteArray(300_000) { (it * 31).toByte() }
        private val worker = thread(isDaemon = true) {
            while (!socket.isClosed) {
                val c = try { socket.accept() } catch (e: Exception) { break }
                thread(isDaemon = true) {
                    try {
                        c.use {
                            val reader = it.getInputStream().bufferedReader()
                            val path = reader.readLine().split(" ")[1]
                            while (reader.readLine().let { l -> l != null && l.isNotEmpty() }) { /* skip headers */ }
                            val out = it.getOutputStream()
                            fun head(status: String, vararg h: String) {
                                out.write(("HTTP/1.1 $status\r\n" + h.joinToString("") { x -> "$x\r\n" } + "Connection: close\r\n\r\n").toByteArray())
                            }
                            when (path) {
                                "/ok" -> { head("200 OK", "Content-Length: ${big.size}"); out.write(big) }
                                "/short" -> { head("200 OK", "Content-Length: ${big.size}"); out.write(big, 0, 1000) }
                                "/hop" -> head("302 Found", "Location: /ok", "Content-Length: 0")
                                "/evil" -> head("302 Found", "Location: http://example.invalid/x.apk", "Content-Length: 0")
                                else -> head("404 Not Found", "Content-Length: 0")
                            }
                            out.flush()
                        }
                    } catch (e: Exception) { /* client closed early */ }
                }
            }
        }
        override fun close() { socket.close() }
    }

    private fun withServer(block: (TestServer, String) -> Unit) {
        TestServer().use { block(it, "http://127.0.0.1:${it.port}") }
    }
    private val local = UrlPolicy(
        start = { it.host == "127.0.0.1" },
        redirect = { it.host == "127.0.0.1" }
    )
    private fun tmp(): File = File.createTempFile("upd", ".apk").also { it.delete() }
    private fun bigSha(): String = Sha256.hex(ByteArray(300_000) { (it * 31).toByte() })

    @Test fun goodDownloadIsKeptAndProgressReported() = withServer { _, base ->
        val dest = tmp(); var last = 0L
        SecureHttp(local).downloadVerified("$base/ok", dest, bigSha(), onProgress = { d, _ -> last = d })
        assertTrue(dest.exists()); assertEquals(300_000L, dest.length()); assertEquals(300_000L, last)
        assertEquals(bigSha(), Sha256.ofFile(dest)); dest.delete()
    }
    @Test fun followsTrustedRedirect() = withServer { _, base ->
        val dest = tmp()
        SecureHttp(local).downloadVerified("$base/hop", dest, bigSha())
        assertTrue(dest.exists()); dest.delete()
    }
    @Test fun wrongChecksumDeletesTheFile() = withServer { _, base ->
        val dest = tmp(); var msg = ""
        try { SecureHttp(local).downloadVerified("$base/ok", dest, "0".repeat(64)) } catch (e: UpdateException) { msg = e.message ?: "" }
        assertTrue(msg, msg.contains("SHA-256"))
        assertFalse(dest.exists()); assertFalse(File(dest.path + ".part").exists())
    }
    @Test fun truncatedDownloadIsRejected() = withServer { _, base ->
        val dest = tmp(); var failed = false
        try { SecureHttp(local).downloadVerified("$base/short", dest, bigSha()) } catch (e: UpdateException) { failed = true }
        assertTrue(failed); assertFalse(dest.exists()); assertFalse(File(dest.path + ".part").exists())
    }
    @Test fun oversizedDownloadIsRejected() = withServer { _, base ->
        val dest = tmp(); var failed = false
        try { SecureHttp(local).downloadVerified("$base/ok", dest, bigSha(), maxBytes = 1000) } catch (e: UpdateException) { failed = true }
        assertTrue(failed); assertFalse(dest.exists())
    }
    @Test fun redirectToUntrustedHostIsRefused() = withServer { _, base ->
        val dest = tmp(); var msg = ""
        try { SecureHttp(local).downloadVerified("$base/evil", dest, bigSha()) } catch (e: UpdateException) { msg = e.message ?: "" }
        assertTrue(msg, msg.contains("untrusted")); assertFalse(dest.exists())
    }
    @Test fun missingReleaseGivesFriendlyMessage() = withServer { _, base ->
        var msg = ""
        try { SecureHttp(local).fetchText("$base/missing") } catch (e: UpdateException) { msg = e.message ?: "" }
        assertTrue(msg, msg.contains("No release"))
    }
    @Test fun refusesStartUrlOutsidePolicy() {
        var failed = false
        try { SecureHttp(gh).fetchText("https://example.com/version.json") } catch (e: UpdateException) { failed = true }
        assertTrue(failed)
    }
    @Test fun metadataSizeIsCapped() = withServer { _, base ->
        var failed = false
        try { SecureHttp(local).fetchText("$base/ok", maxBytes = 1000) } catch (e: UpdateException) { failed = true }
        assertTrue(failed)
    }
}

class UpdateDomainTest {
    private val gh = UrlPolicy.github()

    @Test fun domainIsAcceptedOnlyForVersionJson() {
        assertTrue(gh.isTrustedMetadata("https://app.knowlixa.com/version.json"))
        assertTrue(gh.isTrustedMetadata(UpdateConfig.GITHUB_METADATA_URL))
        assertFalse(gh.isTrustedMetadata("http://app.knowlixa.com/version.json"))
        assertFalse(gh.isTrustedMetadata("https://app.knowlixa.com/other.json"))
        assertFalse(gh.isTrustedMetadata("https://app.knowlixa.com/version.json/../x"))
        assertFalse(gh.isTrustedMetadata("https://evil-knowlixa.com/version.json"))
        assertFalse(gh.isTrustedMetadata("https://knowlixa.com/version.json"))
        assertFalse(gh.isTrustedMetadata("https://app.knowlixa.com.evil.com/version.json"))
    }

    @Test fun apkMustStillComeFromGithubReleases() {
        assertFalse(gh.isTrustedStart("https://app.knowlixa.com/version.json"))
        assertFalse(gh.isTrustedStart("https://app.knowlixa.com/app.apk"))
        val sha = "a".repeat(64)
        var rejected = false
        try {
            UpdateParser.parse("""{"versionCode":5,"versionName":"1.5","apkDownloadUrl":"https://app.knowlixa.com/app.apk","sha256":"$sha"}""", gh)
        } catch (e: UpdateException) { rejected = true }
        assertTrue(rejected)
    }

    @Test fun domainComesFirstThenGithub() {
        assertEquals(listOf(UpdateConfig.DOMAIN_METADATA_URL, UpdateConfig.GITHUB_METADATA_URL), UpdateConfig.METADATA_URLS)
    }

    // ---- fallback against a local server
    private fun serve(vararg routes: Pair<String, Pair<Int, String>>, block: (String) -> Unit) {
        val socket = java.net.ServerSocket(0, 50, java.net.InetAddress.getByName("127.0.0.1"))
        val map = routes.toMap()
        val t = kotlin.concurrent.thread(isDaemon = true) {
            while (!socket.isClosed) {
                val c = try { socket.accept() } catch (e: Exception) { break }
                kotlin.concurrent.thread(isDaemon = true) {
                    try {
                        c.use {
                            val r = it.getInputStream().bufferedReader()
                            val path = r.readLine().split(" ")[1]
                            while (r.readLine().let { l -> l != null && l.isNotEmpty() }) { }
                            val (code, body) = map[path] ?: (404 to "")
                            val bytes = body.toByteArray()
                            it.getOutputStream().write(("HTTP/1.1 $code X\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n").toByteArray() + bytes)
                            it.getOutputStream().flush()
                        }
                    } catch (e: Exception) { }
                }
            }
        }
        try { block("http://127.0.0.1:${socket.localPort}") } finally { socket.close(); t.interrupt() }
    }

    private val local = UrlPolicy(start = { it.host == "127.0.0.1" }, redirect = { it.host == "127.0.0.1" })
    private val sha = "b".repeat(64)
    private val good = """{"versionCode":9,"versionName":"1.9","apkDownloadUrl":"https://github.com/expertdsignrs-sudo/mobile-shop-manager/releases/download/v1.9/a.apk","sha256":"$sha"}"""

    // the parser checks the APK address with the real GitHub policy, so use it for parsing and the local one only to fetch
    private fun fetchFirst(urls: List<String>): UpdateInfo =
        MetadataFetcher.fetch(urls, SecureHttp(local), UrlPolicy.github().let { real ->
            UrlPolicy(start = { u -> real.isTrustedStart(u.toString()) }, redirect = { true }, metadata = { true })
        }.let { parsePolicy -> parsePolicy })

    @Test fun fallsBackToGithubWhenTheDomainIsDown() = serve("/a" to (500 to ""), "/b" to (200 to good)) { base ->
        val info = fetchFirst(listOf("$base/a", "$base/b"))
        assertEquals(9, info.versionCode)
    }

    @Test fun fallsBackWhenTheDomainAnswersGarbage() = serve("/a" to (200 to "<html>parked domain</html>"), "/b" to (200 to good)) { base ->
        assertEquals(9, fetchFirst(listOf("$base/a", "$base/b")).versionCode)
    }

    @Test fun usesTheDomainWhenItWorks() = serve("/a" to (200 to good.replace("\"versionCode\":9", "\"versionCode\":10")), "/b" to (200 to good)) { base ->
        assertEquals(10, fetchFirst(listOf("$base/a", "$base/b")).versionCode)
    }

    @Test fun failsClearlyWhenBothAreDown() = serve("/a" to (500 to ""), "/b" to (404 to "")) { base ->
        var msg = ""
        try { fetchFirst(listOf("$base/a", "$base/b")) } catch (e: UpdateException) { msg = e.message ?: "" }
        assertTrue(msg, msg.isNotEmpty())
    }
}
