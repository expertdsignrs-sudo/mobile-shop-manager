package com.mobileshop.manager

import android.app.Application
import com.mobileshop.manager.data.AppDatabase
import com.mobileshop.manager.data.ShopRepository
import com.mobileshop.manager.security.BackupPrefs
import com.mobileshop.manager.security.LockController
import com.mobileshop.manager.security.PinStore

class ShopApp : Application() {
    val repository: ShopRepository by lazy { ShopRepository(AppDatabase.create(this)) }
    val pinStore: PinStore by lazy { PinStore(this) }
    val backupPrefs: BackupPrefs by lazy { BackupPrefs(this) }

    /** Lives as long as the process, so rotating the phone does not ask for the PIN again. */
    val lock: LockController by lazy { LockController(pinStore) }
}
