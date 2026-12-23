package com.mobileshop.manager.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.mobileshop.manager.ShopApp
import com.mobileshop.manager.data.AutoBackupCore
import com.mobileshop.manager.data.BackupCodec
import com.mobileshop.manager.data.BackupCrypto
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/** Writes one backup file into the folder the owner chose, checks it, and removes the oldest ones. Returns null on success, or a plain-language reason. */
object AutoBackupRunner {
    suspend fun run(app: ShopApp): String? {
        val prefs = app.autoBackupPrefs
        val now = System.currentTimeMillis()
        prefs.lastAttemptAt = now
        val error = try { attempt(app, now) } catch (e: CancellationException) { throw e } catch (e: Exception) { "Could not write the backup (${e.javaClass.simpleName})." }
        if (error == null) {
            prefs.lastSuccessAt = now
            prefs.lastError = null
        } else {
            prefs.lastError = error
        }
        return error
    }

    private suspend fun attempt(app: ShopApp, now: Long): String? {
        val prefs = app.autoBackupPrefs
        val resolver = app.contentResolver
        val tree = prefs.folderUri?.let { Uri.parse(it) } ?: return "No backup folder is chosen."
        if (resolver.persistedUriPermissions.none { it.uri == tree && it.isWritePermission }) {
            return "The phone no longer lets the app use that folder. Choose the folder again."
        }
        val protected = prefs.protectedByPassword
        val text = BackupCodec.encode(app.repository.exportAll(), now).let { plain ->
            if (protected) {
                val pw = prefs.password() ?: return "The backup password cannot be read any more. Set the password again."
                BackupCrypto.encrypt(plain, pw)
            } else plain
        }
        val bytes = text.toByteArray(Charsets.UTF_8)
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val name = AutoBackupCore.fileName(now, protected)
        val doc = DocumentsContract.createDocument(resolver, parent, "application/json", name) ?: return "The folder would not accept a new file."
        val written = try {
            resolver.openOutputStream(doc, "wt")?.use { it.write(bytes) } != null
        } catch (e: Exception) { false }
        // Read the file back and compare, so a "successful" backup is really there.
        val ok = written && try {
            resolver.openInputStream(doc)?.use { it.readBytes().contentEquals(bytes) } == true
        } catch (e: Exception) { false }
        if (!ok) {
            try { DocumentsContract.deleteDocument(resolver, doc) } catch (e: Exception) { }
            return "The backup file could not be saved completely (is the storage full?)."
        }
        prune(app, tree, prefs.keep)
        return null
    }

    private fun prune(app: ShopApp, tree: Uri, keep: Int) {
        val resolver = app.contentResolver
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val found = ArrayList<Pair<String, String>>() // display name to document id
        try {
            resolver.query(children, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
                while (c.moveToNext()) found.add(c.getString(1) to c.getString(0))
            }
        } catch (e: Exception) { return }
        val remove = AutoBackupCore.namesToDelete(found.map { it.first }, keep).toSet()
        for ((display, id) in found) {
            if (display in remove) {
                try { DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(tree, id)) } catch (e: Exception) { }
            }
        }
    }
}

class AutoBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as ShopApp
        if (app.autoBackupPrefs.enabled) AutoBackupRunner.run(app)
        // The result (good or not) is recorded in the settings and shown on the Settings screen; the next day's run tries again.
        return Result.success()
    }
}

object AutoBackupScheduler {
    private const val DAILY = "auto-backup-daily"
    private const val CATCH_UP = "auto-backup-catch-up"

    /** Turns the daily job on or off to match the saved setting. */
    fun apply(context: Context) {
        val app = context.applicationContext as ShopApp
        val wm = WorkManager.getInstance(app)
        if (!app.autoBackupPrefs.enabled) {
            wm.cancelUniqueWork(DAILY)
            return
        }
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(24, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiresStorageNotLow(true).build())
            .build()
        wm.enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** Some phones hold back background jobs to save battery, so when the app opens and a day has passed, one backup is queued at once. */
    fun catchUp(context: Context) {
        val app = context.applicationContext as ShopApp
        val prefs = app.autoBackupPrefs
        if (!prefs.enabled || prefs.folderUri == null) return
        if (!AutoBackupCore.isDue(prefs.lastSuccessAt, System.currentTimeMillis())) return
        WorkManager.getInstance(app).enqueueUniqueWork(CATCH_UP, ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<AutoBackupWorker>().build())
    }

    /** Keeps access to the chosen folder across restarts. */
    fun keepAccess(context: Context, tree: Uri) {
        context.contentResolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
    }
}
