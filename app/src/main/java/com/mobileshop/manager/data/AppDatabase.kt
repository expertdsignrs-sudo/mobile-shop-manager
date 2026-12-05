package com.mobileshop.manager.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * The single on-device database. All business records live here (never in memory-only state).
 *
 * No destructive fallback migration is configured on purpose: a schema change must ship with a
 * real Migration so existing shop data is never wiped.
 */
@Database(
    entities = [Product::class, Sale::class, Purchase::class, Partner::class, Account::class, Party::class, Payment::class],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun saleDao(): SaleDao
    abstract fun purchaseDao(): PurchaseDao
    abstract fun partnerDao(): PartnerDao
    abstract fun accountDao(): AccountDao
    abstract fun partyDao(): PartyDao
    abstract fun paymentDao(): PaymentDao

    companion object {
        const val FILE_NAME = "mobile_shop.db"

        /** Version 2 adds the optional partner deal columns and the partners table. */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                for (m in MIGRATION_1_2_SQL) db.execSQL(m)
            }
        }

        /** Version 3: ledger tables (accounts, parties, payments). */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                for (m in MIGRATION_2_3_SQL) db.execSQL(m)
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, FILE_NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}

/** Kept as plain strings so the statements can be tested against a real SQLite. */
val MIGRATION_1_2_SQL: List<String> =
    listOf("products", "sales", "purchases").flatMap { t ->
        listOf(
            "ALTER TABLE `$t` ADD COLUMN `partnerName` TEXT",
            "ALTER TABLE `$t` ADD COLUMN `partnerCapital` INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE `$t` ADD COLUMN `partnerSharePct` INTEGER NOT NULL DEFAULT 0"
        )
    } + listOf(
        "CREATE TABLE IF NOT EXISTS `partners` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_partners_name` ON `partners` (`name`)"
    )

/** TEMPORARY placeholder; replaced by the exact SQL Room generates. */
val MIGRATION_2_3_SQL: List<String> = emptyList()
