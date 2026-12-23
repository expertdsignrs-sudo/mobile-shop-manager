package com.mobileshop.manager

import android.app.Application
import com.mobileshop.manager.data.AppDatabase
import com.mobileshop.manager.data.ShopRepository
import com.mobileshop.manager.security.BackupPrefs
import com.mobileshop.manager.security.LockController
import com.mobileshop.manager.security.PinStore
import com.mobileshop.manager.update.UpdateController
import com.mobileshop.manager.update.UpdateScheduler

class ShopApp : Application() {
    val repository: ShopRepository by lazy { ShopRepository(AppDatabase.create(this), writeGate = { account.canWrite() }) }
    val pinStore: PinStore by lazy { PinStore(this) }
    val backupPrefs: BackupPrefs by lazy { BackupPrefs(this) }
    val autoBackupPrefs: com.mobileshop.manager.security.AutoBackupPrefs by lazy { com.mobileshop.manager.security.AutoBackupPrefs(this) }

    /** Light, dark or follow-the-phone; chosen in Settings. */
    val themePrefs: com.mobileshop.manager.ui.theme.ThemePrefs by lazy { com.mobileshop.manager.ui.theme.ThemePrefs(this) }

    /** Lives as long as the process, so rotating the phone does not ask for the PIN again. */
    val lock: LockController by lazy { LockController(pinStore) }

    /** Checks GitHub Releases for a newer version; see docs/AUTO_UPDATE.md. */
    val updates: UpdateController by lazy { UpdateController(this) }

    /** The account the shopkeeper signs in with (asked for on knowlixa.com, approved by the admin). */
    val account: com.mobileshop.manager.account.AccountController by lazy { com.mobileshop.manager.account.AccountController(this) }

    override fun onCreate() {
        super.onCreate()
        UpdateScheduler.schedule(this)
        com.mobileshop.manager.backup.AutoBackupScheduler.apply(this)
        com.mobileshop.manager.backup.AutoBackupScheduler.catchUp(this)
    }
}
