package com.mobileshop.manager

import android.app.Application
import com.mobileshop.manager.data.AppDatabase
import com.mobileshop.manager.data.ShopRepository

/** Application class: owns the single database and repository for the whole process. */
class ShopApp : Application() {
    val repository: ShopRepository by lazy { ShopRepository(AppDatabase.create(this)) }
}
