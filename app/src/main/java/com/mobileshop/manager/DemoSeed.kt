package com.mobileshop.manager

import com.mobileshop.manager.data.ShopRepository
import com.mobileshop.manager.domain.PlanData
import com.mobileshop.manager.domain.ProductData
import com.mobileshop.manager.domain.PurchaseData
import com.mobileshop.manager.domain.SaleData

/** DEMO BUILD ONLY. Fills an empty database with invented sample shop data so screenshots can be taken. Never released. */
object DemoSeed {
    private fun imei(body14: String): String {
        var sum = 0
        body14.reversed().forEachIndexed { i, c ->
            var d = c - '0'
            if (i % 2 == 0) { d *= 2; if (d > 9) d -= 9 }
            sum += d
        }
        return body14 + ((10 - sum % 10) % 10)
    }

    suspend fun run(repo: ShopRepository) {
        if (repo.exportAll().products.isNotEmpty()) return
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        data class P(val brand: String, val model: String, val ram: Int, val rom: Int, val colour: String, val body: String, val cost: Long, val sell: Long)
        val phones = listOf(
            P("Samsung", "Galaxy A15", 6, 128, "Black", "35693803564380", 36000, 42500),
            P("Samsung", "Galaxy A35", 8, 256, "Navy", "35693803564381", 68000, 76500),
            P("Infinix", "Hot 40 Pro", 8, 256, "Green", "35480510234561", 31000, 36500),
            P("Tecno", "Spark 20", 8, 128, "Gold", "35480510234570", 27500, 32000),
            P("Vivo", "Y28", 6, 128, "Blue", "86412305678120", 34000, 39500),
            P("Oppo", "A38", 6, 128, "Black", "86412305678133", 33000, 38000),
            P("Xiaomi", "Redmi 13C", 4, 128, "Green", "86412305678146", 24500, 28500),
            P("Realme", "C55", 6, 128, "Gold", "86412305678159", 30000, 35000),
            P("iPhone", "11", 4, 64, "White", "35693803564392", 82000, 91000)
        )
        val ids = ArrayList<Pair<P, String>>()
        // Cash the shop already held before it started using the app, so the cash balance is not negative.
        repo.addAccount("Cash drawer", "CASH", 700000)
        repo.addAccount("Meezan Bank", "BANK", 350000)
        // Accessories first so the newest-first Stock list starts with phones.
        repo.recordPurchase(PurchaseData(null, ProductData("Zero", "20W Fast Charger", 0, 0, "White", null, null, 900, 1500, 40), 40, 900, "Al-Madina Traders", "03001112222", now - 6 * day, "", null))
        repo.recordPurchase(PurchaseData(null, ProductData("Zero", "Wireless Earbuds", 0, 0, "Black", null, null, 1400, 2400, 25), 25, 1400, "Al-Madina Traders", "03001112222", now - 6 * day, "", null))
        phones.forEachIndexed { k, p ->
            val im = imei(p.body)
            // The first phone is bought on credit: 20,000 paid, the rest owed to the supplier.
            repo.recordPurchase(PurchaseData(null, ProductData(p.brand, p.model, p.ram, p.rom, p.colour, im, null, p.cost, p.sell, 1), 1, p.cost,
                "Al-Madina Traders", "03001112222", now - 5 * day, "", if (k == 1) 40000L else null))
            ids += p to im
        }
        val all = repo.exportAll().products
        fun idOf(im: String) = all.first { it.imei1 == im }.id
        // Sales over the last days; some customers still owe money (udhaar).
        suspend fun sale(i: Int, paid: Long, who: String, phone: String, ago: Long) {
            val (p, im) = ids[i]
            repo.recordSale(SaleData(idOf(im), 1, p.sell, paid, who, phone, im, now - ago * 20 * 60_000L, ""))
        }
        sale(0, 42500, "Walk-in", "", 1)
        sale(2, 20000, "Usman Ali", "03001234567", 2)
        sale(4, 25000, "Bilal Ahmed", "03111234567", 3)
        sale(1, 76500, "Hamza Khan", "03211234567", 5)
        sale(6, 15000, "Usman Ali", "03001234567", 6)
        sale(3, 32000, "Walk-in", "", 7)
        // Instalment sales: one late, one due today, one on time.
        suspend fun plan(i: Int, price: Long, down: Long, months: Int, firstDueDays: Long, who: String, phone: String, soldDaysAgo: Long, guarantor: String) {
            val (_, im) = ids[i]
            repo.recordInstallmentSale(
                SaleData(idOf(im), 1, price, down, who, phone, im, now - soldDaysAgo * day, ""),
                PlanData(months, now + firstDueDays * day, guarantor, if (guarantor.isEmpty()) "" else "03451234567", "35201-1234567-1", "")
            )
        }
        plan(7, 42000, 12000, 6, -40, "Ahmed Raza", "03009876543", 70, "Tariq Mehmood")
        plan(8, 105000, 35000, 10, 0, "Kashif Mehmood", "03331234567", 30, "")
        plan(5, 45000, 15000, 5, 12, "Imran Sheikh", "03121234567", 3, "Waqas Ali")
        val late = repo.exportAll().sales.first { it.customerName == "Ahmed Raza" }
        repo.receivePayment(late.id, 5000, null, "CASH", "", "Instalment", now - 38 * day)
        repo.addExpense("Shop rent", 25000, null, "", now - 3 * day)
        repo.addExpense("Electricity", 6800, null, "", now - 2 * day)
    }
}
