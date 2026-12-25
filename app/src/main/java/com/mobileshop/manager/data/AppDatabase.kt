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
    entities = [Product::class, Sale::class, Purchase::class, Partner::class, Account::class, Party::class, Payment::class, SaleReturn::class, Expense::class, Distribution::class,
        ShopProfile::class, Investor::class, CapitalEntry::class, InvestorPayout::class, InstallmentPlan::class],
    version = 8,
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
    abstract fun saleReturnDao(): SaleReturnDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun distributionDao(): DistributionDao
    abstract fun shopProfileDao(): ShopProfileDao
    abstract fun investorDao(): InvestorDao
    abstract fun capitalDao(): CapitalDao
    abstract fun investorPayoutDao(): InvestorPayoutDao
    abstract fun installmentPlanDao(): InstallmentPlanDao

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

        /** Version 4: customer returns. */
        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                for (m in MIGRATION_3_4_SQL) db.execSQL(m)
            }
        }

        /** Version 5: multi-item invoices. */
        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sales` ADD COLUMN `invoiceId` INTEGER")
            }
        }

        /** Version 6: expenses and partner payouts. */
        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                for (m in MIGRATION_5_6_SQL) db.execSQL(m)
            }
        }

        /** Version 7: shop profile, capital partners, cancelled purchases. */
        val MIGRATION_6_7: Migration = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                for (m in MIGRATION_6_7_SQL) db.execSQL(m)
            }
        }

        /** Version 8: instalment plans (a new table; nothing existing is touched). */
        val MIGRATION_7_8: Migration = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                for (m in MIGRATION_7_8_SQL) db.execSQL(m)
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, FILE_NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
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

/**
 * Version 3. The CREATE statements are copied verbatim from what Room generates so the schema
 * check after migration passes. The data statements convert existing records:
 *  - a default "Cash" account is created;
 *  - every non-voided sale with money received becomes a RECEIPT payment (voided sales get 0 paid);
 *  - every purchase is assumed to have been paid in full in cash (earlier versions did not track
 *    payment), recorded as a PAYOUT. The owner can set the Cash opening balance afterwards.
 */
val MIGRATION_2_3_SQL: List<String> = listOf(
    "ALTER TABLE `sales` ADD COLUMN `partyId` INTEGER",
    "ALTER TABLE `purchases` ADD COLUMN `partyId` INTEGER",
    "ALTER TABLE `purchases` ADD COLUMN `amountPaid` INTEGER NOT NULL DEFAULT 0",
    "CREATE TABLE IF NOT EXISTS `accounts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, `openingBalance` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_accounts_name` ON `accounts` (`name`)",
    "CREATE TABLE IF NOT EXISTS `parties` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `kind` TEXT NOT NULL, `name` TEXT NOT NULL, `phone` TEXT NOT NULL, `openingBalance` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
    "CREATE INDEX IF NOT EXISTS `index_parties_kind_name` ON `parties` (`kind`, `name`)",
    "CREATE TABLE IF NOT EXISTS `payments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `kind` TEXT NOT NULL, `amount` INTEGER NOT NULL, `saleId` INTEGER, `purchaseId` INTEGER, `partyId` INTEGER, `accountId` INTEGER NOT NULL, `method` TEXT NOT NULL, `reference` TEXT NOT NULL, `note` TEXT NOT NULL, `paidAt` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `createdBy` TEXT NOT NULL, `reversalOf` INTEGER, FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`saleId`) REFERENCES `sales`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`purchaseId`) REFERENCES `purchases`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`partyId`) REFERENCES `parties`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
    "CREATE INDEX IF NOT EXISTS `index_payments_accountId` ON `payments` (`accountId`)",
    "CREATE INDEX IF NOT EXISTS `index_payments_saleId` ON `payments` (`saleId`)",
    "CREATE INDEX IF NOT EXISTS `index_payments_purchaseId` ON `payments` (`purchaseId`)",
    "CREATE INDEX IF NOT EXISTS `index_payments_partyId` ON `payments` (`partyId`)",
    "CREATE INDEX IF NOT EXISTS `index_payments_reversalOf` ON `payments` (`reversalOf`)",
    // data conversion
    "INSERT INTO `accounts` (`name`, `type`, `openingBalance`, `createdAt`) VALUES ('Cash', 'CASH', 0, CAST(strftime('%s','now') AS INTEGER) * 1000)",
    "UPDATE `sales` SET `amountPaid` = 0 WHERE `voided` = 1",
    // customers: every named customer, plus an unnamed / walk-in sale that still owes money
    "INSERT INTO `parties` (`kind`, `name`, `phone`, `openingBalance`, `createdAt`) " +
        "SELECT 'CUSTOMER', CASE WHEN TRIM(`customerName`) = '' THEN 'Walk-in customer' ELSE TRIM(`customerName`) END, TRIM(`customerPhone`), 0, CAST(strftime('%s','now') AS INTEGER) * 1000 " +
        "FROM `sales` WHERE (LOWER(TRIM(`customerName`)) NOT IN ('', 'walk-in customer') OR (`voided` = 0 AND `unitPrice` * `quantity` > `amountPaid`)) " +
        "GROUP BY LOWER(CASE WHEN TRIM(`customerName`) = '' THEN 'Walk-in customer' ELSE TRIM(`customerName`) END), TRIM(`customerPhone`)",
    "UPDATE `sales` SET `partyId` = (SELECT `id` FROM `parties` WHERE `kind` = 'CUSTOMER' " +
        "AND LOWER(`name`) = LOWER(CASE WHEN TRIM(`sales`.`customerName`) = '' THEN 'Walk-in customer' ELSE TRIM(`sales`.`customerName`) END) AND `phone` = TRIM(`sales`.`customerPhone`)) " +
        "WHERE (LOWER(TRIM(`customerName`)) NOT IN ('', 'walk-in customer') OR (`voided` = 0 AND `unitPrice` * `quantity` > `amountPaid`))",
    "INSERT INTO `parties` (`kind`, `name`, `phone`, `openingBalance`, `createdAt`) " +
        "SELECT 'SUPPLIER', TRIM(`supplierName`), TRIM(`supplierPhone`), 0, CAST(strftime('%s','now') AS INTEGER) * 1000 " +
        "FROM `purchases` WHERE TRIM(`supplierName`) != '' GROUP BY LOWER(TRIM(`supplierName`)), TRIM(`supplierPhone`)",
    "UPDATE `purchases` SET `partyId` = (SELECT `id` FROM `parties` WHERE `kind` = 'SUPPLIER' " +
        "AND LOWER(`name`) = LOWER(TRIM(`purchases`.`supplierName`)) AND `phone` = TRIM(`purchases`.`supplierPhone`)) WHERE TRIM(`supplierName`) != ''",
    "INSERT INTO `payments` (`kind`, `amount`, `saleId`, `purchaseId`, `partyId`, `accountId`, `method`, `reference`, `note`, `paidAt`, `createdAt`, `createdBy`, `reversalOf`) " +
        "SELECT 'RECEIPT', `amountPaid`, `id`, NULL, NULL, (SELECT `id` FROM `accounts` WHERE `name` = 'Cash'), 'CASH', '', 'Carried over from earlier version', `soldAt`, `createdAt`, 'owner', NULL FROM `sales` WHERE `voided` = 0 AND `amountPaid` > 0",
    "UPDATE `purchases` SET `amountPaid` = `quantity` * `unitCost`",
    "INSERT INTO `payments` (`kind`, `amount`, `saleId`, `purchaseId`, `partyId`, `accountId`, `method`, `reference`, `note`, `paidAt`, `createdAt`, `createdBy`, `reversalOf`) " +
        "SELECT 'PAYOUT', `amountPaid`, NULL, `id`, NULL, (SELECT `id` FROM `accounts` WHERE `name` = 'Cash'), 'CASH', '', 'Assumed paid in cash (earlier version)', `purchasedAt`, `createdAt`, 'owner', NULL FROM `purchases` WHERE `amountPaid` > 0"
,
    "UPDATE `payments` SET `partyId` = (SELECT `partyId` FROM `sales` WHERE `sales`.`id` = `payments`.`saleId`) WHERE `saleId` IS NOT NULL",
    "UPDATE `payments` SET `partyId` = (SELECT `partyId` FROM `purchases` WHERE `purchases`.`id` = `payments`.`purchaseId`) WHERE `purchaseId` IS NOT NULL"
)

/** Version 4: returns. (Verified against Room's generated schema by the CI diagnostic.) */
val MIGRATION_3_4_SQL: List<String> = listOf(
    "ALTER TABLE `sales` ADD COLUMN `returnedQty` INTEGER NOT NULL DEFAULT 0",
    "CREATE TABLE IF NOT EXISTS `sale_returns` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `saleId` INTEGER NOT NULL, `quantity` INTEGER NOT NULL, `refundAmount` INTEGER NOT NULL, `reason` TEXT NOT NULL, `returnedAt` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`saleId`) REFERENCES `sales`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
    "CREATE INDEX IF NOT EXISTS `index_sale_returns_saleId` ON `sale_returns` (`saleId`)"
)

val MIGRATION_5_6_SQL: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS `expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `category` TEXT NOT NULL, `amount` INTEGER NOT NULL, `accountId` INTEGER NOT NULL, `note` TEXT NOT NULL, `spentAt` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `voided` INTEGER NOT NULL, `voidedAt` INTEGER, FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
    "CREATE INDEX IF NOT EXISTS `index_expenses_accountId` ON `expenses` (`accountId`)",
    "CREATE INDEX IF NOT EXISTS `index_expenses_spentAt` ON `expenses` (`spentAt`)",
    "CREATE TABLE IF NOT EXISTS `distributions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `partnerName` TEXT NOT NULL, `monthStart` INTEGER NOT NULL, `amount` INTEGER NOT NULL, `accountId` INTEGER NOT NULL, `paidAt` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `voided` INTEGER NOT NULL, `voidedAt` INTEGER, FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
    "CREATE INDEX IF NOT EXISTS `index_distributions_accountId` ON `distributions` (`accountId`)",
    "CREATE INDEX IF NOT EXISTS `index_distributions_monthStart` ON `distributions` (`monthStart`)"
)

val MIGRATION_6_7_SQL: List<String> = listOf(
    "ALTER TABLE `purchases` ADD COLUMN `voided` INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE `purchases` ADD COLUMN `voidedAt` INTEGER",
    "CREATE TABLE IF NOT EXISTS `shop_profile` (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, `owner` TEXT NOT NULL, `address` TEXT NOT NULL, `phone` TEXT NOT NULL, `whatsapp` TEXT NOT NULL, `ntn` TEXT NOT NULL, `footer` TEXT NOT NULL, `logoFile` TEXT, PRIMARY KEY(`id`))",
    "CREATE TABLE IF NOT EXISTS `investors` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `phone` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_investors_name` ON `investors` (`name`)",
    "CREATE TABLE IF NOT EXISTS `capital_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `investorId` INTEGER NOT NULL, `kind` TEXT NOT NULL, `amount` INTEGER NOT NULL, `accountId` INTEGER NOT NULL, `effectiveAt` INTEGER NOT NULL, `description` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `voided` INTEGER NOT NULL, `voidedAt` INTEGER, FOREIGN KEY(`investorId`) REFERENCES `investors`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
    "CREATE INDEX IF NOT EXISTS `index_capital_entries_investorId` ON `capital_entries` (`investorId`)",
    "CREATE INDEX IF NOT EXISTS `index_capital_entries_accountId` ON `capital_entries` (`accountId`)",
    "CREATE TABLE IF NOT EXISTS `investor_payouts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `investorId` INTEGER NOT NULL, `monthStart` INTEGER NOT NULL, `amount` INTEGER NOT NULL, `accountId` INTEGER NOT NULL, `paidAt` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `voided` INTEGER NOT NULL, `voidedAt` INTEGER, FOREIGN KEY(`investorId`) REFERENCES `investors`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
    "CREATE INDEX IF NOT EXISTS `index_investor_payouts_investorId` ON `investor_payouts` (`investorId`)",
    "CREATE INDEX IF NOT EXISTS `index_investor_payouts_accountId` ON `investor_payouts` (`accountId`)"
)

val MIGRATION_7_8_SQL: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS `installment_plans` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `saleId` INTEGER NOT NULL, `partyId` INTEGER NOT NULL, `downPayment` INTEGER NOT NULL, `financed` INTEGER NOT NULL, `months` INTEGER NOT NULL, `firstDueAt` INTEGER NOT NULL, `guarantorName` TEXT NOT NULL, `guarantorPhone` TEXT NOT NULL, `cnic` TEXT NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`saleId`) REFERENCES `sales`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`partyId`) REFERENCES `parties`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )",
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_installment_plans_saleId` ON `installment_plans` (`saleId`)",
    "CREATE INDEX IF NOT EXISTS `index_installment_plans_partyId` ON `installment_plans` (`partyId`)"
)
