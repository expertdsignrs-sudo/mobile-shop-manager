package com.mobileshop.manager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mobileshop.manager.security.LockController
import com.mobileshop.manager.security.PinCrypto
import com.mobileshop.manager.security.PinStore
import com.mobileshop.manager.ui.components.AppTextField
import com.mobileshop.manager.ui.components.PrimaryButton

/** Checks a new PIN and its confirmation; returns an error message or null when fine. */
private fun newPinError(pin: String, confirm: String): String? = when {
    !PinCrypto.isValidPin(pin) -> "Use ${PinCrypto.MIN_LENGTH} to ${PinCrypto.MAX_LENGTH} digits"
    pin != confirm -> "The two PINs do not match"
    else -> null
}

@Composable
private fun PinNumberField(value: String, onChange: (String) -> Unit, label: String, error: String? = null, last: Boolean = false) {
    AppTextField(
        value = value,
        onValueChange = { onChange(it.filter { c -> c in '0'..'9' }.take(PinCrypto.MAX_LENGTH)) },
        label = label, error = error, keyboardType = KeyboardType.NumberPassword,
        imeAction = if (last) ImeAction.Done else ImeAction.Next, secret = true
    )
}

@Composable
private fun GateLayout(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Mobile Shop Manager", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        com.mobileshop.manager.ui.components.GlassPanel(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
        }
    }
}

/** Shown at start (and after the app was in the background a while) when a PIN is set. */
@Composable
fun LockScreen(lock: LockController) {
    var pin by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var forgot by rememberSaveable { mutableStateOf(false) }

    if (forgot) {
        RecoveryScreen(lock.store, onUnlocked = { lock.unlock() }, onBack = { forgot = false })
        return
    }
    GateLayout("Enter your PIN", "Your shop data is protected") {
        PinNumberField(pin, { pin = it; error = null }, "PIN", error, last = true)
        PrimaryButton("Unlock", onClick = {
            val result = lock.store.checkPin(pin)
            if (result == null) lock.unlock() else { error = result; pin = "" }
        }, enabled = pin.length >= PinCrypto.MIN_LENGTH)
        TextButton(onClick = { forgot = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Forgot PIN?")
        }
    }
}

/** Reset the PIN with the recovery code that was shown when the PIN was created. */
@Composable
private fun RecoveryScreen(store: PinStore, onUnlocked: () -> Unit, onBack: () -> Unit) {
    var code by rememberSaveable { mutableStateOf("") }
    var pin by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    GateLayout("Reset PIN", "Enter the 10-digit recovery code you were shown when you set the PIN") {
        AppTextField(
            code, { code = it.filter { c -> c in '0'..'9' }.take(PinCrypto.RECOVERY_LENGTH); error = null },
            "Recovery code", keyboardType = KeyboardType.NumberPassword, secret = true
        )
        PinNumberField(pin, { pin = it; error = null }, "New PIN")
        PinNumberField(confirm, { confirm = it; error = null }, "Repeat new PIN", error, last = true)
        PrimaryButton("Reset PIN and unlock", onClick = {
            val problem = newPinError(pin, confirm)
            if (problem != null) {
                error = problem
            } else {
                val result = store.checkRecovery(code)
                if (result == null) { store.changePin(pin); onUnlocked() } else error = result
            }
        })
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Back") }
    }
}

/** First-run offer to protect the app with a PIN. */
@Composable
fun PinSetupScreen(lock: LockController) {
    var pin by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var recovery by rememberSaveable { mutableStateOf<String?>(null) }

    val shownCode = recovery
    if (shownCode != null) {
        RecoveryCodeDialog(shownCode, onDone = { lock.pinCreated() })
    }
    GateLayout("Protect your shop data", "Set a PIN so only your staff can open the app. You can also do this later in Settings.") {
        PinNumberField(pin, { pin = it; error = null }, "New PIN (4-8 digits)")
        PinNumberField(confirm, { confirm = it; error = null }, "Repeat PIN", error, last = true)
        PrimaryButton("Set PIN", onClick = {
            val problem = newPinError(pin, confirm)
            if (problem != null) error = problem else recovery = lock.store.setPin(pin)
        })
        TextButton(onClick = { lock.skipSetup() }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("Skip for now")
        }
    }
}

/** The recovery code is shown once; the owner must note it down. */
@Composable
fun RecoveryCodeDialog(code: String, onDone: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Your recovery code") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    code.chunked(5).joinToString("  "),
                    style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "Write this down and keep it safe. If you forget your PIN this code is the only way back in " +
                        "without losing your data. It will not be shown again.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text("I have written it down") } }
    )
}

/** Settings dialogs: turn the PIN on, change it, or turn it off. */
@Composable
fun SetPinDialog(store: PinStore, onDone: (recoveryCode: String) -> Unit, onDismiss: () -> Unit) {
    var pin by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Turn on PIN lock") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PinNumberField(pin, { pin = it; error = null }, "New PIN (4-8 digits)")
                PinNumberField(confirm, { confirm = it; error = null }, "Repeat PIN", error, last = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val problem = newPinError(pin, confirm)
                if (problem != null) error = problem else onDone(store.setPin(pin))
            }) { Text("Turn on") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ChangePinDialog(store: PinStore, onDone: () -> Unit, onDismiss: () -> Unit) {
    var current by rememberSaveable { mutableStateOf("") }
    var pin by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PinNumberField(current, { current = it; error = null }, "Current PIN")
                PinNumberField(pin, { pin = it; error = null }, "New PIN (4-8 digits)")
                PinNumberField(confirm, { confirm = it; error = null }, "Repeat new PIN", error, last = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val problem = newPinError(pin, confirm)
                if (problem != null) {
                    error = problem
                } else {
                    val wrong = store.checkPin(current)
                    if (wrong == null) { store.changePin(pin); onDone() } else error = wrong
                }
            }) { Text("Change") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun RemovePinDialog(store: PinStore, onDone: () -> Unit, onDismiss: () -> Unit) {
    var current by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Turn off PIN lock") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Anyone holding this phone will be able to open the app.", style = MaterialTheme.typography.bodyMedium)
                PinNumberField(current, { current = it; error = null }, "Current PIN", error, last = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val wrong = store.checkPin(current)
                if (wrong == null) { store.clear(); onDone() } else error = wrong
            }) { Text("Turn off", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
