import com.mobileshop.manager.data.*

/** Prints every migration step as JSON so a real SQLite can run them (see check_migrations.py). */
fun main() {
    fun q(l: List<String>) = l.joinToString(",", "[", "]") { "\"" + it.replace("\\", "\\\\").replace("\"", "\\\"") + "\"" }
    println("{\"1_2\":" + q(MIGRATION_1_2_SQL) + ",\"2_3\":" + q(MIGRATION_2_3_SQL) + ",\"3_4\":" + q(MIGRATION_3_4_SQL) +
        ",\"4_5\":" + q(listOf("ALTER TABLE `sales` ADD COLUMN `invoiceId` INTEGER")) +
        ",\"5_6\":" + q(MIGRATION_5_6_SQL) + ",\"6_7\":" + q(MIGRATION_6_7_SQL) + ",\"7_8\":" + q(MIGRATION_7_8_SQL) + "}")
}
