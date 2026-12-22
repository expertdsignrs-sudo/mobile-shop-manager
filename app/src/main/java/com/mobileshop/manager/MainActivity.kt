package com.mobileshop.manager

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import com.mobileshop.manager.security.Gate
import com.mobileshop.manager.security.LockController
import com.mobileshop.manager.ui.navigation.AppNav
import com.mobileshop.manager.ui.screens.AccountGateScreen
import com.mobileshop.manager.ui.screens.LockScreen
import com.mobileshop.manager.ui.screens.PinSetupScreen
import com.mobileshop.manager.ui.screens.UpdateDialogHost
import com.mobileshop.manager.ui.theme.LocalThemePrefs
import com.mobileshop.manager.ui.theme.ShopTheme
import com.mobileshop.manager.ui.theme.isDarkFor

class MainActivity : ComponentActivity() {
    private lateinit var lock: LockController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Hide the app contents in the recent-apps list and block screenshots of money screens.
        window.setFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE, android.view.WindowManager.LayoutParams.FLAG_SECURE)
        val app = application as ShopApp
        lock = app.lock
        setContent {
            val dark = isDarkFor(app.themePrefs.mode)
            // Keep the status and navigation bar icons readable on the chosen theme.
            androidx.compose.runtime.DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                    navigationBarStyle = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                )
                onDispose { }
            }
            val baseDensity = androidx.compose.ui.platform.LocalDensity.current
            val density = androidx.compose.ui.unit.Density(baseDensity.density, baseDensity.fontScale * (if (app.themePrefs.largeText) 1.2f else 1f))
            ShopTheme(darkTheme = dark) {
              androidx.compose.runtime.CompositionLocalProvider(LocalThemePrefs provides app.themePrefs, androidx.compose.ui.platform.LocalDensity provides density) {
                when (lock.gate) {
                    Gate.OPEN -> {
                        // Records stay viewable even when the account cannot be confirmed; changes are blocked in the
                        // repository (WriteGate) and the screens show a read-only strip with a Sign in button.
                        androidx.compose.runtime.CompositionLocalProvider(
                            com.mobileshop.manager.ui.components.LocalReadOnly provides app.account.readOnly
                        ) {
                            AppNav(app.repository, lock, app.backupPrefs, app.updates, app.account)
                            UpdateDialogHost(app.updates)
                            if (app.account.signInOpen) {
                                GateBox { AccountGateScreen(app.account, onCancel = { app.account.dismissSignIn() }) }
                            }
                        }
                    }
                    Gate.LOCKED -> GateBox { LockScreen(lock) }
                    Gate.OFFER_SETUP -> GateBox { PinSetupScreen(lock) }
                }
              }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        lock.onAppStarted()
        (application as ShopApp).account.onAppStart()
        (application as ShopApp).updates.onAppStart()
    }

    override fun onStop() {
        super.onStop()
        lock.onAppStopped()
    }
}

@androidx.compose.runtime.Composable
private fun GateBox(content: @androidx.compose.runtime.Composable () -> Unit) {
    com.mobileshop.manager.ui.components.GlassBackdrop(Modifier.fillMaxSize()) { Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        content()
    } }
}
