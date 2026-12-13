package com.mobileshop.manager.update

import com.mobileshop.manager.util.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest

/*
 * Everything in this file is plain Kotlin/Java (no Android classes) so it is covered by ordinary unit tests.
 * The Android parts (notifications of state, installer intent, background worker) are in UpdateAndroid.kt.
 */

class UpdateException(message: String) : Exception(message)

/** The update metadata published as version.json next to every GitHub Release. */
data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkDownloadUrl: String,
    val sha256: String,
    val releaseNotes: String,
    val minimumSupportedVersion: Int,
    val forceUpdate: Boolean
)

object UpdateConfig {
    const val OWNER_REPO = "expertdsignrs-sudo/mobile-shop-manager"

    /** GitHub serves the newest non-draft, non-prerelease release's asset at this fixed address. */
    const val GITHUB_METADATA_URL = "https://github.com/$OWNER_REPO/releases/latest/download/version.json"

    /** Our own address (GitHub Pages on the knowlixa.com subdomain). Survives a repository rename; GitHub is the fallback. */
    const val DOMAIN_HOST = "app.knowlixa.com"
    const val DOMAIN_METADATA_URL = "https://$DOMAIN_HOST/version.json"

    /** Tried in this order; the first that answers with valid information wins. */
    val METADATA_URLS = listOf(DOMAIN_METADATA_URL, GITHUB_METADATA_URL)

    const val CHECK_INTERVAL_MS = 6L * 60 * 60 * 1000          // automatic launch checks at most every 6 hours
    const val BACKGROUND_INTERVAL_HOURS = 12L                  // background worker period
    const val SNOOZE_MS = 24L * 60 * 60 * 1000                 // "Remind me later" hides that version for a day
    const val FORCE_CACHE_MAX_AGE_MS = 3L * 24 * 60 * 60 * 1000 // a remembered force-update stops blocking after 3 days offline
    const val MAX_APK_BYTES = 150L * 1024 * 1024
    const val MAX_METADATA_BYTES = 64L * 1024
    const val MAX_NOTES_CHARS = 4000
}

/** Which web addresses the updater may talk to. Anything else is refused, even if version.json asks for it. */
class UrlPolicy(
    private val start: (URI) -> Boolean,
    private val redirect: (URI) -> Boolean,
    /** Addresses allowed for the small version.json file only (never for the APK). Defaults to the same as [start]. */
    private val metadata: (URI) -> Boolean = start
) {
    fun isTrustedStart(url: String): Boolean = test(url, start)
    fun isTrustedMetadata(url: String): Boolean = test(url, metadata)
    fun isTrustedRedirect(url: String): Boolean = test(url, redirect)

    private fun test(url: String, rule: (URI) -> Boolean): Boolean = try {
        val u = URI(url)
        u.isAbsolute && u.userInfo == null && u.host != null && !(u.path ?: "").contains("..") && rule(u)
    } catch (e: Exception) {
        false
    }

    companion object {
        private val REDIRECT_HOSTS = setOf(
            "github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com",
            "github-releases.githubusercontent.com"
        )

        private fun https(u: URI) = u.scheme == "https" && (u.port == -1 || u.port == 443)

        /** Release files must come from this repository's own releases on github.com. */
        fun github(ownerRepo: String = UpdateConfig.OWNER_REPO) = UrlPolicy(
            start = { u ->
                https(u) && u.host.lowercase() == "github.com" &&
                    (u.path ?: "").startsWith("/$ownerRepo/releases/")
            },
            redirect = { u -> https(u) && u.host.lowercase() in REDIRECT_HOSTS },
            metadata = { u ->
                https(u) && (
                    (u.host.lowercase() == "github.com" && (u.path ?: "").startsWith("/$ownerRepo/releases/")) ||
                        (u.host.lowercase() == UpdateConfig.DOMAIN_HOST && u.path == "/version.json")
                    )
            }
        )
    }
}

object Sha256 {
    private const val DIGITS = "0123456789abcdef"

    fun toHex(bytes: ByteArray): String {
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xff
            sb.append(DIGITS[v shr 4]).append(DIGITS[v and 15])
        }
        return sb.toString()
    }

    fun hex(bytes: ByteArray): String = toHex(MessageDigest.getInstance("SHA-256").digest(bytes))

    fun ofFile(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return toHex(md.digest())
    }

    fun matches(a: String, b: String): Boolean = a.trim().equals(b.trim(), ignoreCase = true)
}

object UpdateParser {
    private val HEX64 = Regex("^[0-9a-f]{64}$")

    /** Reads and validates version.json. Anything missing, malformed or pointing at an untrusted address is rejected. */
    fun parse(text: String, policy: UrlPolicy): UpdateInfo {
        val root = try {
            Json.parse(text)
        } catch (e: Exception) {
            throw UpdateException("The update information is not valid.")
        } as? Map<*, *> ?: throw UpdateException("The update information is not valid.")

        fun long(key: String, required: Boolean, default: Long = 0L): Long = when (val v = root[key]) {
            null -> if (required) throw UpdateException("Update information is missing \"$key\".") else default
            is Long -> v
            else -> throw UpdateException("Update information has a bad \"$key\".")
        }

        fun str(key: String, required: Boolean): String = when (val v = root[key]) {
            null -> if (required) throw UpdateException("Update information is missing \"$key\".") else ""
            is String -> v
            else -> throw UpdateException("Update information has a bad \"$key\".")
        }

        val code = long("versionCode", true)
        if (code < 1 || code > Int.MAX_VALUE) throw UpdateException("Update information has a bad version number.")
        val name = str("versionName", true).trim()
        if (name.isEmpty() || name.length > 40) throw UpdateException("Update information has a bad version name.")
        val url = str("apkDownloadUrl", true).trim()
        if (!policy.isTrustedStart(url)) throw UpdateException("The update address is not a trusted GitHub release address.")
        val sha = str("sha256", true).trim().lowercase()
        if (!HEX64.matches(sha)) throw UpdateException("The update checksum is not a valid SHA-256 value.")
        val notes = str("releaseNotes", false).trim().take(UpdateConfig.MAX_NOTES_CHARS)
        val min = long("minimumSupportedVersion", false, 1L).coerceIn(1L, code)
        val force = when (val v = root["forceUpdate"]) {
            null -> false
            is Boolean -> v
            else -> throw UpdateException("Update information has a bad \"forceUpdate\".")
        }
        return UpdateInfo(code.toInt(), name, url, sha, notes, min.toInt(), force)
    }

    fun toJson(info: UpdateInfo): String = Json.write(
        linkedMapOf(
            "versionCode" to info.versionCode.toLong(),
            "versionName" to info.versionName,
            "apkDownloadUrl" to info.apkDownloadUrl,
            "sha256" to info.sha256,
            "releaseNotes" to info.releaseNotes,
            "minimumSupportedVersion" to info.minimumSupportedVersion.toLong(),
            "forceUpdate" to info.forceUpdate
        )
    )
}

sealed class UpdateDecision {
    object None : UpdateDecision()
    data class Optional(val info: UpdateInfo) : UpdateDecision()
    data class Forced(val info: UpdateInfo) : UpdateDecision()
}

/** When to check and when to show the dialog, so a user is never nagged about an update they already postponed. */
object UpdatePolicy {
    fun isNewer(installedCode: Int, info: UpdateInfo): Boolean = info.versionCode > installedCode

    /** Forced when the release says so, or when this installed version is older than the minimum still supported. */
    fun isForced(installedCode: Int, info: UpdateInfo): Boolean =
        isNewer(installedCode, info) && (info.forceUpdate || installedCode < info.minimumSupportedVersion)

    fun shouldCheck(lastCheckAt: Long, now: Long, userInitiated: Boolean): Boolean =
        userInitiated || lastCheckAt <= 0L || lastCheckAt > now || now - lastCheckAt >= UpdateConfig.CHECK_INTERVAL_MS

    fun decide(
        installedCode: Int,
        info: UpdateInfo?,
        fetchedAt: Long,
        now: Long,
        snoozedCode: Int,
        snoozedUntil: Long,
        userInitiated: Boolean
    ): UpdateDecision {
        if (info == null || !isNewer(installedCode, info)) return UpdateDecision.None
        if (isForced(installedCode, info)) {
            // A forced update remembered from days ago must not lock someone out while they are offline.
            val stale = fetchedAt > now || now - fetchedAt > UpdateConfig.FORCE_CACHE_MAX_AGE_MS
            return if (stale && !userInitiated) UpdateDecision.Optional(info) else UpdateDecision.Forced(info)
        }
        if (!userInitiated && snoozedCode == info.versionCode && now < snoozedUntil) return UpdateDecision.None
        return UpdateDecision.Optional(info)
    }
}

/** Who signed an app: the certificate(s) it is signed with now, and every certificate in its rotation history (including the current one). */
data class SignerInfo(val current: Set<String>, val history: Set<String> = current) {
    companion object { val NONE = SignerInfo(emptySet(), emptySet()) }
}

/**
 * Which signing certificates the updater accepts for a downloaded APK. Fingerprints are SHA-256 of the public certificate
 * (not secret) and come from update/legacy-cert.sha256 and update/signing-cert.sha256 at build time.
 *
 * - [legacy]: the original key every installed phone has. Android 8.1 and older cannot rotate keys, so on those versions
 *   even a rotated APK still presents this certificate.
 * - [current]: the new private key. From [rotationMinSdk] (Android 9 by default) the APK presents this certificate, and the
 *   old key alone is no longer accepted, so someone holding only the old, public key cannot push an update.
 * Nothing set = no pin (the old behaviour: the update must be signed like the installed app).
 */
class SigningPolicy(val legacy: String?, val current: String?, val rotationMinSdk: Int) {
    fun allowedFor(sdk: Int): Set<String> = when {
        current == null -> setOfNotNull(legacy)
        sdk >= rotationMinSdk -> setOf(current)
        else -> setOfNotNull(legacy, current)
    }

    companion object {
        private val HEX = Regex("[0-9a-f]{64}")
        fun of(legacy: String, current: String, rotationMinSdk: Int) =
            SigningPolicy(legacy.lowercase().takeIf { HEX.matches(it) }, current.lowercase().takeIf { HEX.matches(it) }, rotationMinSdk)
    }
}

/** Checks that the downloaded file really is this app, the announced build, officially signed, and a legal update of the installed app. */
object ApkIdentity {
    fun problem(
        expectedPackage: String,
        installed: SignerInfo,
        info: UpdateInfo,
        apkPackage: String?,
        apkVersionCode: Long,
        apk: SignerInfo,
        allowed: Set<String> = emptySet()
    ): String? = when {
        apkPackage == null -> "The downloaded file is not a valid Android app."
        apkPackage != expectedPackage -> "The downloaded file is for a different app."
        apkVersionCode != info.versionCode.toLong() -> "The downloaded file is not the version that was announced."
        allowed.isNotEmpty() && apk.current.isEmpty() ->
            "Could not check who signed the downloaded file, so nothing was installed. Install the update from the website instead."
        allowed.isNotEmpty() && !allowed.containsAll(apk.current) ->
            "The downloaded file is not signed with this app's official key. Nothing was installed."
        // If the installed app's certificates cannot be read here, Android's own installer still enforces the match.
        apk.current.isNotEmpty() && installed.current.isNotEmpty() && !continues(installed, apk) ->
            "The downloaded file is signed with a different key, so Android would refuse it. Nothing was installed."
        else -> null
    }

    /** Same signer, or the new file proves (rotation lineage) that it descends from the installed signer. */
    fun continues(installed: SignerInfo, apk: SignerInfo): Boolean =
        installed.current == apk.current || apk.history.containsAll(installed.current)
}

/** Small HTTPS client that follows redirects only to trusted GitHub hosts. */
class SecureHttp(
    private val policy: UrlPolicy,
    private val connectTimeoutMs: Int = 15_000,
    private val readTimeoutMs: Int = 30_000
) {
    private fun open(url: String, metadata: Boolean = false): HttpURLConnection {
        var current = url
        val ok = if (metadata) policy.isTrustedMetadata(current) else policy.isTrustedStart(current)
        if (!ok) throw UpdateException("Refused an untrusted address.")
        repeat(6) {
            val c = URL(current).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.useCaches = false
            c.connectTimeout = connectTimeoutMs
            c.readTimeout = readTimeoutMs
            c.setRequestProperty("User-Agent", "MobileShopManager-Updater")
            c.setRequestProperty("Accept", "*/*")
            val code = c.responseCode
            if (code in 300..399) {
                val loc = c.getHeaderField("Location") ?: throw UpdateException("The server sent a bad redirect.")
                c.disconnect()
                val next = try { URI(current).resolve(loc).toString() } catch (e: Exception) { throw UpdateException("The server sent a bad redirect.") }
                if (!policy.isTrustedRedirect(next)) throw UpdateException("The server redirected to an untrusted address.")
                current = next
                return@repeat
            }
            if (code != 200) {
                c.disconnect()
                throw UpdateException(if (code == 404) "No release has been published yet." else "The update server answered with error $code.")
            }
            return c
        }
        throw UpdateException("Too many redirects.")
    }

    fun fetchText(url: String, maxBytes: Long = UpdateConfig.MAX_METADATA_BYTES): String {
        val c = open(url, metadata = true)
        try {
            val out = ByteArrayOutputStream()
            c.inputStream.use { input ->
                val buf = ByteArray(8 * 1024)
                var total = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > maxBytes) throw UpdateException("The update information is too large.")
                    out.write(buf, 0, n)
                }
            }
            return String(out.toByteArray(), Charsets.UTF_8)
        } finally {
            c.disconnect()
        }
    }

    /**
     * Downloads to [dest] and keeps the file only if its SHA-256 equals [expectedSha256]. A wrong, short or oversized
     * download is deleted and an error is thrown, so a bad file is never handed to the installer.
     */
    fun downloadVerified(
        url: String,
        dest: File,
        expectedSha256: String,
        maxBytes: Long = UpdateConfig.MAX_APK_BYTES,
        onProgress: (done: Long, total: Long) -> Unit = { _, _ -> },
        isCancelled: () -> Boolean = { false }
    ): File {
        dest.parentFile?.mkdirs()
        val part = File(dest.parentFile, dest.name + ".part")
        part.delete()
        dest.delete()
        val c = open(url)
        try {
            val total = c.contentLengthLong
            if (total > maxBytes) throw UpdateException("The update file is larger than allowed.")
            val md = MessageDigest.getInstance("SHA-256")
            var done = 0L
            try {
                c.inputStream.use { input ->
                    FileOutputStream(part).use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            if (isCancelled()) throw UpdateException("Download cancelled.")
                            val n = input.read(buf)
                            if (n < 0) break
                            done += n
                            if (done > maxBytes) throw UpdateException("The update file is larger than allowed.")
                            md.update(buf, 0, n)
                            out.write(buf, 0, n)
                            onProgress(done, total)
                        }
                        out.fd.sync()
                    }
                }
            } catch (e: UpdateException) {
                part.delete(); throw e
            } catch (e: Exception) {
                part.delete(); throw UpdateException("The download was interrupted. Please try again.")
            }
            if (total >= 0 && done != total) {
                part.delete(); throw UpdateException("The download was incomplete. Please try again.")
            }
            if (done == 0L) {
                part.delete(); throw UpdateException("The downloaded file is empty.")
            }
            val actual = Sha256.toHex(md.digest())
            if (!Sha256.matches(actual, expectedSha256)) {
                part.delete()
                throw UpdateException("The downloaded file failed the SHA-256 check and was deleted. Nothing was installed.")
            }
            if (!part.renameTo(dest)) {
                part.delete(); throw UpdateException("Could not save the update file.")
            }
            return dest
        } finally {
            c.disconnect()
        }
    }
}

/** Reads version.json from the first address that works, so a problem with one host never stops updates. */
object MetadataFetcher {
    fun fetch(urls: List<String>, http: SecureHttp, policy: UrlPolicy): UpdateInfo {
        var last: UpdateException? = null
        for (u in urls) {
            try {
                return UpdateParser.parse(http.fetchText(u), policy)
            } catch (e: UpdateException) {
                last = e
            } catch (e: java.io.IOException) {
                last = UpdateException("Could not reach the update server. Check your internet connection.")
            }
        }
        throw last ?: UpdateException("No update address is configured.")
    }
}
