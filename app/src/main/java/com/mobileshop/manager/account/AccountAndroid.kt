package com.mobileshop.manager.account

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Keeps the signed-in account and decides whether the shop screens may open.
 * The session lives in the app's private storage (backups of it are switched off in the manifest).
 * The password is never stored; only the signed token the server handed out.
 */
class AccountController(
    context: Context,
    private val client: AccountClient = AccountClient(),
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private val prefs = context.applicationContext.getSharedPreferences("account", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var refreshing = false

    /** Copy readable from any thread, so the repository can ask [canWrite] before every change. */
    @Volatile private var snapshot: AccountSession? = load()

    var session by mutableStateOf(snapshot)
        private set

    /**
     * True when the records may be viewed, backed up and exported but not changed: nobody is signed in, the offline
     * period has run out, or the account was blocked or declined. The PIN lock is unaffected.
     */
    var readOnly by mutableStateOf(!canWrite())
        private set

    /** The sign-in screen is shown on top of the read-only app. */
    var signInOpen by mutableStateOf(false)
        private set

    var busy by mutableStateOf(false)
        private set

    var message by mutableStateOf<String?>(null)
        private set

    /** Asked by the repository before every change, so it holds even while a screen still looks editable. */
    fun canWrite(): Boolean = !AccountConfig.REQUIRED || AccountPolicy.access(snapshot, clock()) == Access.ALLOWED

    fun requestSignIn() { message = null; signInOpen = true }
    fun dismissSignIn() { signInOpen = false; message = null }

    private fun load(): AccountSession? {
        val token = prefs.getString("token", null) ?: return null
        val email = prefs.getString("email", null) ?: return null
        return AccountSession(
            email = email,
            name = prefs.getString("name", "").orEmpty(),
            shop = prefs.getString("shop", "").orEmpty(),
            token = token,
            expiresAtMs = prefs.getLong("expires", 0L),
            refreshedAtMs = prefs.getLong("refreshed", 0L)
        )
    }

    private fun store(s: AccountSession) {
        prefs.edit()
            .putString("email", s.email).putString("name", s.name).putString("shop", s.shop).putString("token", s.token)
            .putLong("expires", s.expiresAtMs).putLong("refreshed", s.refreshedAtMs)
            .apply()
        snapshot = s
        session = s
        readOnly = !canWrite()
        if (!readOnly) signInOpen = false
    }

    /** Called whenever the app comes to the front: re-checks the offline period and, when due, asks the server again. */
    fun onAppStart() {
        readOnly = !canWrite()
        val s = session ?: return
        if (!readOnly && AccountPolicy.refreshDue(s, clock())) refresh(s)
    }

    private fun refresh(s: AccountSession) {
        if (refreshing) return
        refreshing = true
        scope.launch {
            try {
                when (val r = withContext(Dispatchers.IO) { client.refresh(s) }) {
                    is AccountResult.Ok -> store(r.session)
                    is AccountResult.Denied -> if (AccountPolicy.endsSession(r.status)) signOut(r.message)
                    is AccountResult.Failed -> Unit // no connection: the offline period keeps running
                }
            } finally {
                refreshing = false
            }
        }
    }

    fun signIn(email: String, password: String) {
        if (busy) return
        if (email.isBlank() || password.isEmpty()) {
            message = "Enter your email and password."
            return
        }
        busy = true
        message = null
        scope.launch {
            try {
                when (val r = withContext(Dispatchers.IO) { client.login(email, password) }) {
                    is AccountResult.Ok -> { message = null; store(r.session) }
                    is AccountResult.Denied -> message = r.message
                    is AccountResult.Failed -> message = r.message
                }
            } finally {
                busy = false
            }
        }
    }

    fun signOut(reason: String? = null) {
        prefs.edit().clear().apply()
        snapshot = null
        session = null
        readOnly = !canWrite()
        message = reason
    }

    fun clearMessage() { message = null }
}
