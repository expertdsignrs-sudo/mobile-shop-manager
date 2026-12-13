package com.mobileshop.manager.update

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.mobileshop.manager.BuildConfig
import com.mobileshop.manager.ShopApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** Small private store for the update check: when it last ran, what it found, and what the user postponed. */
class UpdatePrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("updates", Context.MODE_PRIVATE)

    var lastCheckAt: Long
        get() = prefs.getLong("last_check_at", 0L)
        set(v) { prefs.edit().putLong("last_check_at", v).apply() }

    var snoozedCode: Int
        get() = prefs.getInt("snoozed_code", 0)
        private set(v) { prefs.edit().putInt("snoozed_code", v).apply() }

    var snoozedUntil: Long
        get() = prefs.getLong("snoozed_until", 0L)
        private set(v) { prefs.edit().putLong("snoozed_until", v).apply() }

    fun snooze(code: Int, until: Long) { snoozedCode = code; snoozedUntil = until }

    fun saveInfo(info: UpdateInfo, fetchedAt: Long) {
        prefs.edit().putString("info", UpdateParser.toJson(info)).putLong("fetched_at", fetchedAt).apply()
    }

    val fetchedAt: Long get() = prefs.getLong("fetched_at", 0L)

    /** The remembered answer, re-validated every time it is read. */
    fun info(policy: UrlPolicy): UpdateInfo? = try {
        prefs.getString("info", null)?.let { UpdateParser.parse(it, policy) }
    } catch (e: Exception) {
        null
    }
}

sealed interface UpdatePhase {
    object Idle : UpdatePhase
    data class Downloading(val done: Long, val total: Long) : UpdatePhase
    object Verifying : UpdatePhase
    /** Downloaded and checked. [needsPermission] is true when Android still has to allow this app to install updates. */
    data class Ready(val file: File, val needsPermission: Boolean) : UpdatePhase
    data class Failed(val message: String) : UpdatePhase
}

data class UpdateDialogState(val info: UpdateInfo, val forced: Boolean)

/**
 * Owns the whole update flow. Android never lets an ordinary app install silently, so the last step always hands the
 * checked APK to the system installer, which asks the person to confirm.
 */
class UpdateController(
    private val app: Application,
    private val prefs: UpdatePrefs = UpdatePrefs(app),
    private val policy: UrlPolicy = UrlPolicy.github(),
    private val http: SecureHttp = SecureHttp(policy),
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val checkLock = Mutex()
    private val cancelled = AtomicBoolean(false)

    val installedCode: Int = readInstalledCode()
    val installedName: String = try { app.packageManager.getPackageInfo(app.packageName, 0).versionName ?: "?" } catch (e: Exception) { "?" }

    private val _dialog = MutableStateFlow<UpdateDialogState?>(null)
    val dialog: StateFlow<UpdateDialogState?> = _dialog

    private val _phase = MutableStateFlow<UpdatePhase>(UpdatePhase.Idle)
    val phase: StateFlow<UpdatePhase> = _phase

    private val _checking = MutableStateFlow(false)
    val checking: StateFlow<Boolean> = _checking

    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status

    private val _lastCheckAt = MutableStateFlow(prefs.lastCheckAt)
    val lastCheckAt: StateFlow<Long> = _lastCheckAt

    private val _latest = MutableStateFlow(prefs.info(policy))
    val latest: StateFlow<UpdateInfo?> = _latest

    private fun readInstalledCode(): Int = try {
        val p = app.packageManager.getPackageInfo(app.packageName, 0)
        (if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else @Suppress("DEPRECATION") p.versionCode.toLong()).toInt()
    } catch (e: Exception) {
        0
    }

    /** Called when the app comes to the front: tidy up, show a remembered update, and check if it is time to. */
    fun onAppStart() {
        cleanup()
        refreshDialog(userInitiated = false)
        if (UpdatePolicy.shouldCheck(prefs.lastCheckAt, clock(), userInitiated = false)) {
            scope.launch { check(userInitiated = false) }
        }
    }

    /** Runs a check now. Returns quietly if one is already running. */
    suspend fun check(userInitiated: Boolean) {
        if (!checkLock.tryLock()) return
        _checking.value = true
        try {
            if (userInitiated) _status.value = null
            val info = withContext(Dispatchers.IO) { MetadataFetcher.fetch(UpdateConfig.METADATA_URLS, http, policy) }
            val now = clock()
            prefs.saveInfo(info, now)
            prefs.lastCheckAt = now
            _lastCheckAt.value = now
            _latest.value = info
            _status.value = if (UpdatePolicy.isNewer(installedCode, info)) "Version ${info.versionName} is available."
            else "You have the latest version."
            refreshDialog(userInitiated)
        } catch (e: UpdateException) {
            _status.value = e.message ?: "Could not check for updates."
        } catch (e: IOException) {
            _status.value = "Could not reach the update server. Check your internet connection."
        } catch (e: Exception) {
            _status.value = "Could not check for updates."
        } finally {
            _checking.value = false
            checkLock.unlock()
        }
    }

    fun checkNow() { scope.launch { check(userInitiated = true) } }

    private fun refreshDialog(userInitiated: Boolean) {
        val busy = _phase.value is UpdatePhase.Downloading || _phase.value is UpdatePhase.Verifying
        val decision = UpdatePolicy.decide(
            installedCode, prefs.info(policy), prefs.fetchedAt, clock(), prefs.snoozedCode, prefs.snoozedUntil, userInitiated
        )
        if (busy) return
        _dialog.value = when (decision) {
            is UpdateDecision.None -> null
            is UpdateDecision.Optional -> UpdateDialogState(decision.info, false)
            is UpdateDecision.Forced -> UpdateDialogState(decision.info, true)
        }
    }

    /** Shows the dialog for the remembered update again (from the Version screen). */
    fun showUpdate() = refreshDialog(userInitiated = true)

    fun remindLater() {
        val d = _dialog.value ?: return
        if (d.forced) return
        prefs.snooze(d.info.versionCode, clock() + UpdateConfig.SNOOZE_MS)
        _dialog.value = null
        _phase.value = UpdatePhase.Idle
    }

    fun cancelDownload() { cancelled.set(true) }

    fun startUpdate() {
        val d = _dialog.value ?: return
        when (val ph = _phase.value) {
            is UpdatePhase.Downloading, is UpdatePhase.Verifying -> return
            is UpdatePhase.Ready -> { install(ph.file); return }
            else -> Unit
        }
        cancelled.set(false)
        scope.launch { downloadAndInstall(d.info) }
    }

    private suspend fun downloadAndInstall(info: UpdateInfo) {
        _phase.value = UpdatePhase.Downloading(0, -1)
        val file = File(File(app.cacheDir, "updates"), "MobileShopManager-${info.versionCode}.apk")
        try {
            var lastPercent = -1
            withContext(Dispatchers.IO) {
                http.downloadVerified(
                    info.apkDownloadUrl, file, info.sha256,
                    onProgress = { done, total ->
                        val pct = if (total > 0) (done * 100 / total).toInt() else -1
                        if (pct != lastPercent || total <= 0) {
                            lastPercent = pct
                            _phase.value = UpdatePhase.Downloading(done, total)
                        }
                    },
                    isCancelled = { cancelled.get() }
                )
            }
            _phase.value = UpdatePhase.Verifying
            val problem = withContext(Dispatchers.IO) { identityProblem(file, info) }
            if (problem != null) {
                file.delete()
                _phase.value = UpdatePhase.Failed(problem)
                return
            }
            _phase.value = UpdatePhase.Ready(file, needsPermission = false)
            install(file)
        } catch (e: UpdateException) {
            file.delete()
            _phase.value = if (cancelled.get()) UpdatePhase.Idle else UpdatePhase.Failed(e.message ?: "Update failed.")
        } catch (e: Exception) {
            file.delete()
            _phase.value = UpdatePhase.Failed("Update failed. Please try again.")
        }
    }

    private fun hex(sig: android.content.pm.Signature) = Sha256.toHex(MessageDigest.getInstance("SHA-256").digest(sig.toByteArray()))

    private fun signerInfo(pi: android.content.pm.PackageInfo?): SignerInfo {
        if (pi == null) return SignerInfo.NONE
        if (Build.VERSION.SDK_INT >= 28) {
            val si = pi.signingInfo ?: return SignerInfo.NONE
            val current = si.apkContentsSigners?.map { hex(it) }?.toSet() ?: emptySet()
            val history = if (si.hasMultipleSigners()) current
            else si.signingCertificateHistory?.map { hex(it) }?.toSet()?.plus(current) ?: current
            return SignerInfo(current, history)
        }
        @Suppress("DEPRECATION")
        val current = pi.signatures?.map { hex(it) }?.toSet() ?: emptySet()
        return SignerInfo(current, current)
    }

    private fun identityProblem(file: File, info: UpdateInfo): String? {
        val pm = app.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        val installed = try { pm.getPackageInfo(app.packageName, flags) } catch (e: Exception) { null }
        var archive = pm.getPackageArchiveInfo(file.path, flags)
        var apk = signerInfo(archive)
        if (apk.current.isEmpty() && Build.VERSION.SDK_INT >= 28) {
            // Some Android versions only fill the older field for files that are not installed yet.
            @Suppress("DEPRECATION")
            archive = pm.getPackageArchiveInfo(file.path, PackageManager.GET_SIGNATURES) ?: archive
            @Suppress("DEPRECATION")
            val legacy = archive?.signatures?.map { hex(it) }?.toSet() ?: emptySet()
            apk = SignerInfo(legacy, legacy)
        }
        val apkCode = archive?.let { if (Build.VERSION.SDK_INT >= 28) it.longVersionCode else @Suppress("DEPRECATION") it.versionCode.toLong() } ?: -1L
        val policy = SigningPolicy.of(BuildConfig.LEGACY_CERT_SHA256, BuildConfig.CURRENT_CERT_SHA256, BuildConfig.ROTATION_MIN_SDK)
        return ApkIdentity.problem(app.packageName, signerInfo(installed), info, archive?.packageName, apkCode, apk, policy.allowedFor(Build.VERSION.SDK_INT))
    }

    /** Hands the checked APK to Android's installer. Android shows its own confirmation screen. */
    private fun install(file: File) {
        try {
            if (Build.VERSION.SDK_INT >= 26 && !app.packageManager.canRequestPackageInstalls()) {
                _phase.value = UpdatePhase.Ready(file, needsPermission = true)
                app.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + app.packageName))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                return
            }
            val uri = FileProvider.getUriForFile(app, app.packageName + ".files", file)
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            _phase.value = UpdatePhase.Ready(file, needsPermission = false)
            app.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            _phase.value = UpdatePhase.Failed("This phone has no app installer that can open the update.")
        } catch (e: Exception) {
            _phase.value = UpdatePhase.Failed("Could not start the installer.")
        }
    }

    /** Removes leftovers once the downloaded version (or a newer one) is installed. */
    private fun cleanup() {
        try {
            val dir = File(app.cacheDir, "updates")
            if (!dir.exists()) return
            val cached = prefs.info(policy)
            if (cached == null || installedCode >= cached.versionCode) dir.listFiles()?.forEach { it.delete() }
        } catch (e: Exception) {
            // Leftover files are harmless.
        }
    }

    /** Used by the background worker: a silent check that never shows anything until the app is opened. */
    suspend fun backgroundCheck() = check(userInitiated = false)
}

/** Runs the check in the background about twice a day, only while the phone has internet. */
class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        (applicationContext as? ShopApp)?.updates?.backgroundCheck()
        return Result.success() // the next period simply tries again
    }
}

object UpdateScheduler {
    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<UpdateWorker>(UpdateConfig.BACKGROUND_INTERVAL_HOURS, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork("update-check", ExistingPeriodicWorkPolicy.KEEP, request)
    }
}
