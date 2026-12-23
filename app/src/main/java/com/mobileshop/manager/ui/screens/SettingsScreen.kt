package com.mobileshop.manager.ui.screens

import com.mobileshop.manager.ui.theme.Radius
import com.mobileshop.manager.ui.theme.glassBorder
import com.mobileshop.manager.ui.theme.glassCardColors
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.material3.TextButton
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
import com.mobileshop.manager.ui.components.SwitchRow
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

private fun backupFileName(protected: Boolean = false): String =
    "mobile-shop-backup-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date()) + (if (protected) "-protected" else "") + ".json"

@Composable
fun SettingsScreen(
    vm: SettingsViewModel,
    lock: LockController,
    shop: com.mobileshop.manager.ui.viewmodel.ShopProfileViewModel,
    account: com.mobileshop.manager.account.AccountController,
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
    var protectBackup by rememberSaveable { mutableStateOf(false) }
    // password dialog: what to do once a password has been typed
    var askPassword by remember { mutableStateOf<((String) -> Unit)?>(null) }
    var askPasswordConfirm by remember { mutableStateOf(false) }
    var encryptedRestoreText by remember { mutableStateOf<String?>(null) }
    var restorePinNeeded by remember { mutableStateOf(false) }

    /** Builds the backup (asking for a password first if protection is on) and hands the text on. */
    fun runBackup(onReady: (String) -> Unit) {
        if (protectBackup) {
            askPasswordConfirm = true
            askPassword = { pw -> vm.buildBackup(pw, onReady) }
        } else {
            vm.buildBackup(null, onReady)
        }
    }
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
                else if (com.mobileshop.manager.data.BackupCrypto.isEncrypted(text)) {
                    encryptedRestoreText = text
                    askPasswordConfirm = false
                    askPassword = { pw -> vm.prepareRestore(text, pw) }
                } else vm.prepareRestore(text)
            }
        }
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = { AppTopBar("Settings", onBack) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val themePrefs = com.mobileshop.manager.ui.theme.LocalThemePrefs.current
            if (themePrefs != null) {
                SectionTitle("Appearance")
                SettingsCard {
                    Text("Theme", style = MaterialTheme.typography.titleSmall)
                    com.mobileshop.manager.ui.components.GlassSegmentedControl(
                        options = listOf(
                            com.mobileshop.manager.ui.theme.ThemeMode.System to "System",
                            com.mobileshop.manager.ui.theme.ThemeMode.Light to "Light",
                            com.mobileshop.manager.ui.theme.ThemeMode.Dark to "Dark"
                        ),
                        selected = themePrefs.mode,
                        onSelect = { themePrefs.set(it) }
                    )
                    Text(
                        "System follows your phone. Your choice is kept when the app restarts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    com.mobileshop.manager.ui.components.SwitchRow(
                        "Larger text", themePrefs.largeText, { themePrefs.enableLargeText(it) },
                        hint = "Makes all text 20 percent bigger. Easier to read at the shop counter."
                    )
                }
            }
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
                AccountSection(account)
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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.Checkbox(checked = protectBackup, onCheckedChange = { protectBackup = it })
                    Text("Protect the backup file with a password", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
                if (protectBackup) {
                    Text(
                        "Without the password the file cannot be opened by anyone, including us. Write it down somewhere safe.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                PrimaryButton("Back up and share", busy = vm.busy, onClick = {
                    runBackup { text ->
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
                        runBackup { text ->
                            pendingSave = text
                            saveLauncher.launch(backupFileName(protectBackup))
                        }
                    },
                    enabled = !vm.busy,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Save backup to this phone") }
            }

            AutoBackupSection()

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
                if (vm.hasSafetyCopy) {
                    Text(
                        "Before every restore the app saves your current data inside itself. If the restore was a mistake you can go back.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { vm.prepareUndo() },
                        enabled = !vm.busy,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Undo the last restore") }
                }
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
        RestoreConfirmDialog(
            summary = vm.pendingSummary,
            pinStore = if (lock.store.isEnabled) lock.store else null,
            onConfirm = { vm.confirmRestore() },
            onDismiss = { vm.cancelRestore() }
        )
    }
    val pwAction = askPassword
    if (pwAction != null) {
        PasswordDialog(
            title = if (askPasswordConfirm) "Backup password" else "Backup password needed",
            confirm = askPasswordConfirm,
            onSubmit = { pw -> askPassword = null; encryptedRestoreText = null; pwAction(pw) },
            onDismiss = { askPassword = null; encryptedRestoreText = null }
        )
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Card(
        shape = Radius.medium,
        colors = glassCardColors(),
        border = glassBorder()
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

/** The restore confirmation. If a PIN is set, it must be typed first, so a borrowed unlocked phone cannot wipe the shop's data. */
@Composable
private fun RestoreConfirmDialog(
    summary: String,
    pinStore: com.mobileshop.manager.security.PinStore?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Replace all data?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("This backup contains $summary.\n\nEverything currently in the app will be replaced by it. A copy of the current data is saved first, so you can undo.")
                if (pinStore != null) {
                    com.mobileshop.manager.ui.components.AppTextField(
                        value = pin, onValueChange = { pin = it.filter { c -> c in '0'..'9' }.take(8); error = null },
                        label = "Enter your PIN to continue", error = error,
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword, secret = true
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (pinStore != null) {
                    val problem = pinStore.checkPin(pin)
                    if (problem != null) { error = problem; return@TextButton }
                }
                onConfirm()
            }) { Text("Restore", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Back") } }
    )
}

/** Asks for a backup password (twice when creating a protected backup). */
@Composable
private fun PasswordDialog(title: String, confirm: Boolean, onSubmit: (String) -> Unit, onDismiss: () -> Unit) {
    var pw by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                com.mobileshop.manager.ui.components.AppTextField(
                    value = pw, onValueChange = { pw = it; error = null }, label = "Password", error = if (!confirm) error else null,
                    hint = if (confirm) "At least ${com.mobileshop.manager.data.BackupCrypto.MIN_PASSWORD} characters" else null,
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Password, secret = true
                )
                if (confirm) {
                    com.mobileshop.manager.ui.components.AppTextField(
                        value = again, onValueChange = { again = it; error = null }, label = "Repeat password", error = error,
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Password, secret = true
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    !com.mobileshop.manager.data.BackupCrypto.isValidPassword(pw) ->
                        error = "Use at least ${com.mobileshop.manager.data.BackupCrypto.MIN_PASSWORD} characters"
                    confirm && pw != again -> error = "The two passwords are different"
                    else -> onSubmit(pw)
                }
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}


/** Daily automatic backup into a folder the owner chooses. */
@Composable
private fun AutoBackupSection() {
    val context = LocalContext.current
    val app = context.applicationContext as com.mobileshop.manager.ShopApp
    val prefs = app.autoBackupPrefs
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(prefs.enabled) }
    var folder by remember { mutableStateOf(prefs.folderUri) }
    var keep by remember { mutableStateOf(prefs.keep) }
    var protectedOn by remember { mutableStateOf(prefs.protectedByPassword) }
    var lastOk by remember { mutableStateOf(prefs.lastSuccessAt) }
    var lastError by remember { mutableStateOf(prefs.lastError) }
    var busy by remember { mutableStateOf(false) }
    var askPassword by remember { mutableStateOf(false) }
    var wantEnableAfterPick by remember { mutableStateOf(false) }

    fun refresh() { lastOk = prefs.lastSuccessAt; lastError = prefs.lastError }
    fun turnOn() {
        prefs.enabled = true; enabled = true
        com.mobileshop.manager.backup.AutoBackupScheduler.apply(context)
    }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            try {
                com.mobileshop.manager.backup.AutoBackupScheduler.keepAccess(context, uri)
                prefs.folderUri = uri.toString(); folder = uri.toString()
                if (wantEnableAfterPick) turnOn()
            } catch (e: Exception) {
                lastError = "The phone would not give the app access to that folder. Choose another one."
            }
        }
        wantEnableAfterPick = false
    }

    SettingsCard {
        Text("Automatic backup", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        SwitchRow(
            "Back up every day", enabled,
            { on ->
                if (!on) {
                    prefs.enabled = false; enabled = false
                    com.mobileshop.manager.backup.AutoBackupScheduler.apply(context)
                } else if (folder == null) {
                    wantEnableAfterPick = true
                    pick.launch(null)
                } else turnOn()
            },
            hint = "Saves a backup file into a folder on this phone once a day, and keeps only the newest ones."
        )
        if (folder != null) {
            val shown = try {
                android.provider.DocumentsContract.getTreeDocumentId(Uri.parse(folder)).substringAfter(':').ifBlank { "Phone storage" }
            } catch (e: Exception) { "Chosen folder" }
            Text("Folder: $shown", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        OutlinedButton(
            onClick = { wantEnableAfterPick = false; pick.launch(null) },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp)
        ) { Text(if (folder == null) "Choose backup folder" else "Change folder") }

        Text("Keep the newest", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.mobileshop.manager.data.AutoBackupCore.KEEP_CHOICES.forEach { n ->
                androidx.compose.material3.FilterChip(
                    selected = keep == n,
                    onClick = { prefs.keep = n; keep = n },
                    label = { Text("$n") }
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            androidx.compose.material3.Checkbox(
                checked = protectedOn,
                onCheckedChange = { on -> if (on) askPassword = true else { prefs.clearPassword(); protectedOn = false } }
            )
            Text("Protect these files with a password", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        Text(
            if (protectedOn) "Files are locked. You will need this password to restore. If you forget it, the files cannot be opened by anyone."
            else "Without a password, anyone who can open that folder can read the shop data. A password is recommended.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        val overdue = com.mobileshop.manager.data.AutoBackupCore.isOverdue(lastOk, System.currentTimeMillis())
        Text(
            when {
                lastError != null -> "Last attempt failed: $lastError"
                lastOk > 0L -> "Last automatic backup: " + Fmt.dateTime(lastOk)
                else -> "No automatic backup made yet"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (lastError != null || (enabled && overdue)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
        if (enabled && overdue && lastError == null) {
            Text("No good backup for several days. Open this screen and tap Back up now.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        PrimaryButton("Back up now", busy = busy, onClick = {
            if (folder == null) { lastError = "Choose a backup folder first."; return@PrimaryButton }
            busy = true
            scope.launch {
                withContext(Dispatchers.IO) { com.mobileshop.manager.backup.AutoBackupRunner.run(app) }
                refresh(); busy = false
            }
        })
    }

    if (askPassword) {
        PasswordDialog(
            title = "Backup password", confirm = true,
            onSubmit = { pw -> prefs.setPassword(pw); protectedOn = true; askPassword = false },
            onDismiss = { askPassword = false }
        )
    }
}
