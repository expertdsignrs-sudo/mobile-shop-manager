package com.mobileshop.manager.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mobileshop.manager.account.AccountConfig
import com.mobileshop.manager.account.AccountController
import com.mobileshop.manager.account.AccountPolicy
import com.mobileshop.manager.ui.components.AppTextField
import com.mobileshop.manager.ui.components.PrimaryButton

private fun openSignupPage(context: android.content.Context) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AccountConfig.SIGNUP_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        // no browser on the phone; the address is shown on screen
    }
}

/** The sign-in screen. Shown over the read-only app; "Not now" returns to the records. */
@Composable
fun AccountGateScreen(account: AccountController, onCancel: (() -> Unit)? = null) {
    val context = LocalContext.current
    var email by rememberSaveable { mutableStateOf(account.session?.email.orEmpty()) }
    var password by rememberSaveable { mutableStateOf("") }
    val hadSession = account.session != null

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Mobile Shop Manager", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Text("Sign in", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            if (hadSession) "Please sign in again. This needs an internet connection. Until then your records are read-only."
            else "Use the account that was approved for you. Your shop data stays on this phone.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppTextField(email, { email = it }, "Email", keyboardType = KeyboardType.Email)
            AppTextField(
                password, { password = it }, "Password", keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done, secret = true
            )
            account.message?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            PrimaryButton("Sign in", onClick = { account.signIn(email, password) }, busy = account.busy)
            OutlinedButton(
                onClick = { openSignupPage(context) },
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text("Ask for an account") }
            if (onCancel != null) {
                TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("Not now - keep looking at my records") }
            }
            Text(
                "Ask for an account or check its status at knowlixa.com/account",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** The signed-in account, with Sign out, for the Settings screen. */
@Composable
fun AccountSection(account: AccountController) {
    val s = account.session ?: return
    var confirm by remember { mutableStateOf(false) }
    val left = AccountPolicy.daysLeft(s, System.currentTimeMillis())
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Account", style = MaterialTheme.typography.titleMedium)
            if (s.name.isNotBlank()) Text(s.name, style = MaterialTheme.typography.bodyLarge)
            if (s.shop.isNotBlank()) Text(s.shop, style = MaterialTheme.typography.bodyMedium)
            Text(s.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "Checked with the server automatically. It keeps working without internet for up to $left more day" + (if (left == 1) "." else "s."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (account.readOnly) {
                Text(
                    "Your records are read-only until you sign in again.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error
                )
                PrimaryButton("Sign in again", onClick = { account.requestSignIn() })
            }
            OutlinedButton(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Sign out") }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Sign out?") },
            text = { Text("You will need internet and your email and password to sign in again. Your shop data stays on this phone.") },
            confirmButton = { TextButton(onClick = { confirm = false; account.signOut() }) { Text("Sign out") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
        )
    }
}

/** Strip shown on every screen while the records cannot be changed. */
@Composable
fun ReadOnlyBanner(onSignIn: () -> Unit) {
    androidx.compose.foundation.layout.Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "Read-only: sign in to add or change records. You can still view, back up and export.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onSignIn) { Text("Sign in") }
    }
}
