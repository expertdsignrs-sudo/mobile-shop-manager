package com.mobileshop.manager.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.mobileshop.manager.security.LockController
import com.mobileshop.manager.ui.components.AppTopBar
import com.mobileshop.manager.ui.components.ConfirmDialog
import com.mobileshop.manager.ui.components.MessageEffect
import com.mobileshop.manager.ui.components.PrimaryButton
import com.mobileshop.manager.ui.components.SectionTitle
import com.mobileshop.manager.ui.viewmodel.SettingsViewModel
import com.mobileshop.manager.util.Fmt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val MAX_BACKUP_BYTES = 50L * 1024 * 1024

private fun backupFileName(): String =
    "mobile-shop-backup-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date()) + ".json"

@Composable
fun SettingsScreen(
    vm: SettingsViewModel,
    lock: LockController,
    shop: com.mobileshop.manager.ui.viewmodel.ShopProfileViewModel,
    onPartners: () -> Unit,
    onExport: () -> Unit,
    onVersion: () -> Unit,
    onBack: () -> Unit
) {
    val shopProfile by shop.profile.collectAsState()
    var editShop by rememberSaveable { mutableStateOf(false) }
    MessageEffect(shop.message, shop::consumeMessage)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingSave by remember { mutableStateOf<String?>(null) }
    var showSetPin by rememberSaveable { mutableStateOf(false) }
    var showChangePin by rememberSaveable { mutableStateOf(false) }
    var showRemovePin by rememberSaveable { mutableStateOf(false) }
    var recoveryCode by rememberSaveable { mutableStateOf<String?>(null) }
    // Refreshes the "PIN is on" text after a change.
    var pinOn by rememberSaveable { mutableStateOf(lock.store.isEnabled) }
    MessageEffect(vm.message, vm::consumeMessage)

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        val text = pendingSave
        pendingSave = null
        if (uri != null && text != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) } != null
                    } catch (e: Exception) {
                        false
                    }
                }
                if (ok) {
                    vm.markBackedUp()
                    vm.reportMessage("Backup saved")
                } else {
                    vm.reportMessage("Could not save the file. Try another location.")
                }
            }
        }
    }

    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) { readSmallText(context, uri) }
                if (text == null) vm.reportMessage("Could not read that file, or it is too large to be a backup.")
                else vm.prepareRestore(text)
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar("Settings", onBack) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionTitle("Shop and partners")
            SettingsCard {
                Text(
                    shopProfile?.name?.ifBlank { null } ?: "Shop details not set",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "Name, address, contact and footer are printed on every invoice.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { editShop = true },
                    modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)
                ) { Text("Edit shop details") }
                OutlinedButton(
                    onClick = onPartners,
                    modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)
                ) { Text("Partners & investment") }
                OutlinedButton(
                    onClick = onExport,
                    modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)
                ) { Text("Export reports (PDF / Excel)") }
                OutlinedButton(
                    onClick = onVersion,
                    modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)
                ) { Text("Version & updates") }
            }
            if (editShop) {
                ShopDetailsDialog(shopProfile, onSave = { p -> shop.save(p) { editShop = false } }, onDismiss = { editShop = false })
            }

            SectionTitle("Backup and restore")
            SettingsCard {
                Text(
                    if (vm.lastBackupAt > 0L) "Last backup file made: " + Fmt.dateTime(vm.lastBackupAt) else "No backup made yet",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "A backup file holds all phones, purchases, sales, partners, accounts, expenses and capital records (shop logo not included). Share it to WhatsApp or Google Drive " +
                        "so it survives if this phone is lost or reset.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PrimaryButton("Back up and share", busy = vm.busy, onClick = {
                    vm.buildBackup { text ->
                        scope.launch {
                            val uri = withContext(Dispatchers.IO) { writeShareFile(context, text) }
                            if (uri == null) {
                                vm.reportMessage("Could not prepare the backup file.")
                            } else {
                                vm.markBackedUp()
                                shareFile(context, uri)
                            }
                        }
                    }
                })
                OutlinedButton(
                    onClick = {
                        vm.buildBackup { text ->
                            pendingSave = text
                            saveLauncher.launch(backupFileName())
                        }
                    },
                    enabled = !vm.busy,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Save backup to this phone") }
            }

            SettingsCard {
                Text("Restore", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    "Pick a backup file. Restoring replaces everything currently in the app, so back up first if unsure.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { openLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*")) },
                    enabled = !vm.busy,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Restore from a backup file") }
            }

            SectionTitle("App lock")
            SettingsCard {
                Text(
                    if (pinOn) "PIN lock is on" else "PIN lock is off",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "The app asks for the PIN when it opens and after it has been in the background for a while.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (pinOn) {
                    OutlinedButton(
                        onClick = { showChangePin = true },
                        modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)
                    ) { Text("Change PIN") }
                    OutlinedButton(
                        onClick = { showRemovePin = true },
                        modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)
                    ) { Text("Turn off PIN lock") }
                } else {
                    PrimaryButton("Turn on PIN lock", onClick = { showSetPin = true })
                }
            }

            SectionTitle("About")
            Text(
                "Data is stored only on this phone. Use backups to keep a copy elsewhere.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showSetPin) {
        SetPinDialog(lock.store, onDone = { code -> showSetPin = false; pinOn = true; recoveryCode = code }, onDismiss = { showSetPin = false })
    }
    if (showChangePin) {
        ChangePinDialog(lock.store, onDone = { showChangePin = false; vm.reportMessage("PIN changed") }, onDismiss = { showChangePin = false })
    }
    if (showRemovePin) {
        RemovePinDialog(lock.store, onDone = { showRemovePin = false; pinOn = false; vm.reportMessage("PIN lock turned off") }, onDismiss = { showRemovePin = false })
    }
    val code = recoveryCode
    if (code != null) {
        RecoveryCodeDialog(code, onDone = { recoveryCode = null })
    }
    if (vm.pendingRestore != null) {
        ConfirmDialog(
            title = "Replace all data?",
            text = "This backup contains ${vm.pendingSummary}.\n\nEverything currently in the app will be replaced by it.",
            confirmLabel = "Restore",
            destructive = true,
            onConfirm = { vm.confirmRestore() },
            onDismiss = { vm.cancelRestore() }
        )
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.5f))
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

private fun readSmallText(context: Context, uri: Uri): String? =
    try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                if (total > MAX_BACKUP_BYTES) return@use null
                out.write(buf, 0, n)
            }
            String(out.toByteArray(), Charsets.UTF_8)
        }
    } catch (e: Exception) {
        null
    }

/** Writes the backup to the app's cache and returns a shareable content:// address for it. */
private fun writeShareFile(context: Context, text: String): Uri? =
    try {
        val dir = File(context.cacheDir, "backup").also { it.mkdirs() }
        dir.listFiles()?.forEach { it.delete() } // keep only the newest copy
        val file = File(dir, backupFileName())
        file.writeText(text, Charsets.UTF_8)
        FileProvider.getUriForFile(context, context.packageName + ".files", file)
    } catch (e: Exception) {
        null
    }

private fun shareFile(context: Context, uri: Uri) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/json"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, "Mobile Shop Manager backup")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Send backup to").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
