package com.mobileshop.manager.security

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Which gate screen (if any) stands in front of the app. */
enum class Gate { LOCKED, OFFER_SETUP, OPEN }

/**
 * Holds the lock state for the whole app. The app is locked on a cold start, and again when it
 * comes back after being in the background longer than [RELOCK_AFTER_MS].
 */
class LockController(val store: PinStore) {
    var gate by mutableStateOf(initialGate())
        private set

    private var stoppedAt = 0L

    private fun initialGate(): Gate = when {
        store.isEnabled -> Gate.LOCKED
        !store.setupDone -> Gate.OFFER_SETUP
        else -> Gate.OPEN
    }

    fun onAppStopped() { stoppedAt = SystemClock.elapsedRealtime() }

    fun onAppStarted() {
        if (gate == Gate.OPEN && store.isEnabled && stoppedAt != 0L &&
            SystemClock.elapsedRealtime() - stoppedAt > RELOCK_AFTER_MS
        ) {
            gate = Gate.LOCKED
        }
    }

    fun unlock() { gate = Gate.OPEN }
    fun skipSetup() { store.setupDone = true; gate = Gate.OPEN }

    /** Called after a PIN has been created from the first-run offer or from Settings. */
    fun pinCreated() { gate = Gate.OPEN }

    companion object {
        const val RELOCK_AFTER_MS = 30_000L
    }
}
