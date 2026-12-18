package com.mobileshop.manager.ui.screens

import com.mobileshop.manager.ui.theme.Radius
import com.mobileshop.manager.ui.theme.glassBorder
import com.mobileshop.manager.ui.theme.glassCardColors
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mobileshop.manager.ui.components.AppTopBar
import com.mobileshop.manager.ui.components.PrimaryButton
import com.mobileshop.manager.ui.components.SectionTitle
import com.mobileshop.manager.update.UpdateController
import com.mobileshop.manager.update.UpdatePhase
import com.mobileshop.manager.util.Fmt

@Composable
private fun Line(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * The update dialog. Shown over any screen when a newer version is waiting. A normal update can be postponed with
 * "Remind me later"; a forced update has no way to dismiss it.
 */
@Composable
fun UpdateDialogHost(updates: UpdateController) {
    val state by updates.dialog.collectAsState()
    val phase by updates.phase.collectAsState()
    val d = state ?: return
    val info = d.info
    val working = phase is UpdatePhase.Downloading || phase is UpdatePhase.Verifying

    AlertDialog(
        onDismissRequest = { if (!d.forced && !working) updates.remindLater() },
        title = { Text(if (d.forced) "Update required" else "Update available") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Line("Current version", updates.installedName)
                Line("Latest version", info.versionName)
                if (d.forced) {
                    Text(
                        "This update is required to keep using the app.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error
                    )
                }
                if (info.releaseNotes.isNotBlank()) {
                    Text("What's new", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Column(Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState())) {
                        Text(info.releaseNotes, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
                Text(
                    "Your shop data stays on this phone. The update installs over the current app and Android will ask you to confirm.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                when (val p = phase) {
                    is UpdatePhase.Downloading -> {
                        if (p.total > 0) {
                            LinearProgressIndicator(progress = { p.done.toFloat() / p.total }, modifier = Modifier.fillMaxWidth())
                            Text("Downloading… ${(p.done * 100 / p.total)}%", style = MaterialTheme.typography.bodySmall)
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text("Downloading…", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    is UpdatePhase.Verifying -> {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text("Checking the file…", style = MaterialTheme.typography.bodySmall)
                    }
                    is UpdatePhase.Ready -> Text(
                        if (p.needsPermission) "Allow this app to install updates in the Android screen that opened, come back, then tap Install."
                        else "Downloaded and checked. Tap Install to continue.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface
                    )
                    is UpdatePhase.Failed -> Text(p.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    UpdatePhase.Idle -> Unit
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { updates.startUpdate() }, enabled = !working) {
                Text(
                    when (phase) {
                        is UpdatePhase.Ready -> "Install"
                        is UpdatePhase.Failed -> "Try again"
                        else -> "Update now"
                    }
                )
            }
        },
        dismissButton = {
            when {
                working -> TextButton(onClick = { updates.cancelDownload() }) { Text("Cancel") }
                !d.forced -> TextButton(onClick = { updates.remindLater() }) { Text("Remind me later") }
            }
        }
    )
}

/** Settings → Version & updates. */
@Composable
fun VersionScreen(updates: UpdateController, onBack: () -> Unit) {
    val latest by updates.latest.collectAsState()
    val checking by updates.checking.collectAsState()
    val status by updates.status.collectAsState()
    val last by updates.lastCheckAt.collectAsState()
    val scheme = MaterialTheme.colorScheme
    val newer = latest?.let { it.versionCode > updates.installedCode } == true

    Scaffold(containerColor = scheme.background, topBar = { AppTopBar("Version & updates", onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionTitle("This app")
            Card(
                shape = Radius.medium,
                colors = glassCardColors(),
                border = glassBorder()
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Line("Version", updates.installedName)
                    Line("Build number", updates.installedCode.toString())
                    Line("Latest known", latest?.versionName ?: "not checked yet")
                    Line("Last checked", if (last > 0L) Fmt.dateTime(last) else "never")
                    status?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = if (newer) scheme.primary else scheme.onSurface)
                    }
                }
            }
            PrimaryButton("Check for updates", busy = checking, onClick = { updates.checkNow() })
            if (newer) {
                OutlinedButton(
                    onClick = { updates.showUpdate() },
                    modifier = Modifier.fillMaxWidth().padding(top = 0.dp), shape = RoundedCornerShape(14.dp)
                ) { Text("View update ${latest?.versionName}") }
            }
            Text(
                "Updates are downloaded from this app's GitHub Releases, checked with a SHA-256 checksum and then opened in Android's " +
                    "installer, which asks you to confirm. Your shop data is not touched. The app checks when it opens and about twice a day " +
                    "when the phone has internet.",
                style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant
            )
        }
    }
}
