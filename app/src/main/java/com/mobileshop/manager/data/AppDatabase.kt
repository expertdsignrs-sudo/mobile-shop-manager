package com.mobileshop.manager.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * The single on-device database. All business records live here (never in memory-only state).
 *
 * No destructive fallback migration is configured on purpose: a schema change must ship with a
 * real Migration so existing shop data is never wiped.
 */
@Database(
    entities = [Product::class, Sale::class, Purchase::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun saleDao(): SaleDao
    abstract fun purchaseDao(): PurchaseDao

    companion object {
        const val FILE_NAME = "mobile_shop.db"

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, FILE_NAME).build()
    }
}
