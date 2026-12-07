package com.mobileshop.manager

import com.mobileshop.manager.data.BackupCodec
import com.mobileshop.manager.data.BackupData
import com.mobileshop.manager.data.BackupException
import com.mobileshop.manager.data.Partner
import com.mobileshop.manager.data.Product
import com.mobileshop.manager.data.Purchase
import com.mobileshop.manager.data.Sale
import com.mobileshop.manager.domain.Calc
import com.mobileshop.manager.domain.partnerShare
import com.mobileshop.manager.domain.shopProfit
import com.mobileshop.manager.security.PinCrypto
import com.mobileshop.manager.security.PinPolicy
import com.mobileshop.manager.util.Json
import com.mobileshop.manager.util.JsonException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupAndSecurityTest {
    private val product = Product(
        id = 3, brand = "Apple", model = "13 \"Pro\"", ramGb = 8, storageGb = 256, colour = "Red\nGraphite",
        imei1 = "354648879797994", imei2 = null, purchasePrice = 90_000, sellingPrice = 0, quantity = 1,
        createdAt = 10, updatedAt = 11, partnerName = "Asad ڈ", partnerCapital = 45_000, partnerSharePct = 40
    )
    private val sale = Sale(
        id = 9, productId = 3, itemLabel = "Apple 13", imei1 = "354648879797994", imei2 = null, customerName = "Walk-in customer",
        customerPhone = "", quantity = 1, unitCost = 90_000, unitPrice = 100_000, amountPaid = 60_000, soldAt = 20, note = "cash",
        voided = false, voidedAt = null, createdAt = 21, partnerName = "Asad ڈ", partnerCapital = 45_000, partnerSharePct = 40
    )
    private val purchase = Purchase(
        id = 4, productId = 3, itemLabel = "Apple 13", imei1 = "354648879797994", imei2 = null, supplierName = "",
        supplierPhone = "", quantity = 1, unitCost = 90_000, purchasedAt = 5, note = "", createdAt = 6
    )
    private val data = BackupData(listOf(product), listOf(sale), listOf(purchase), listOf(Partner(1, "Asad ڈ", 3)))

    @Test fun backupRoundTripKeepsEveryField() {
        val text = BackupCodec.encode(data, exportedAt = 123)
        val back = BackupCodec.decode(text)
        assertEquals(data, back)
        assertEquals("1 phones, 1 sales, 1 purchases, 1 partners, 0 accounts, 0 customers/suppliers, 0 payments, 0 returns, 0 expenses, 0 partner payouts, 0 capital partners, 0 capital entries", BackupCodec.summary(back))
    }

    @Test fun damagedOrForeignFilesAreRejected() {
        fun fails(text: String): String =
            try { BackupCodec.decode(text); "accepted" } catch (e: BackupException) { e.message ?: "" }
        assertTrue(fails("not json").startsWith("This is not a valid backup"))
        assertTrue(fails("[1,2]").contains("not a Mobile Shop Manager"))
        assertTrue(fails("{\"app\":\"Other\"}").contains("not a Mobile Shop Manager"))
        val good = BackupCodec.encode(data, 1)
        assertTrue(fails(good.replace("\"formatVersion\":6", "\"formatVersion\":99")).contains("newer version"))
        assertTrue(fails(good.replace("\"imei1\":\"354648879797994\"", "\"imei1\":\"123\"")).contains("imei1"))
        assertTrue(fails(good.replace("\"purchasePrice\":90000", "\"purchasePrice\":-5")).contains("purchasePrice"))
        assertTrue(fails(good.replace("\"partnerSharePct\":40", "\"partnerSharePct\":400")).contains("partnerSharePct"))
        assertTrue(fails(good.substring(0, good.length / 2)).startsWith("This is not a valid backup"))
    }

    @Test fun duplicateImeiAcrossPhonesIsRejected() {
        val two = data.copy(products = listOf(product, product.copy(id = 4)))
        try {
            BackupCodec.decode(BackupCodec.encode(two, 1)); throw AssertionError("should fail")
        } catch (e: BackupException) {
            assertTrue(e.message!!.contains("IMEI"))
        }
    }

    @Test fun jsonHandlesEscapesNumbersAndNesting() {
        val v = Json.parse("""{"a":[1,-2,3.5,true,null,"xé\n"],"b":{"c":"\\"}}""") as Map<*, *>
        assertEquals(listOf(1L, -2L, 3.5, true, null, "xé\n"), v["a"])
        assertEquals("\\", (v["b"] as Map<*, *>)["c"])
        assertEquals("{\"k\":[1,\"a\\\"b\",null]}", Json.write(mapOf("k" to listOf(1L, "a\"b", null))))
        for (bad in listOf("{", "{\"a\":}", "[1,]", "\"abc", "{\"a\" 1}", "[1] x", "")) {
            try { Json.parse(bad); throw AssertionError("accepted: $bad") } catch (_: JsonException) {}
        }
    }

    @Test fun partnerProfitIsSharedAndSummarised() {
        // profit 10,000; partner gets 40% = 4,000; the shop keeps 6,000
        assertEquals(4_000L, sale.partnerShare)
        assertEquals(6_000L, sale.shopProfit)
        // a loss is shared in the same proportion
        val loss = sale.copy(unitPrice = 80_000)
        assertEquals(-4_000L, loss.partnerShare)
        assertEquals(-6_000L, loss.shopProfit)
        // solo and cancelled sales add nothing
        val solo = sale.copy(partnerName = null, partnerSharePct = 0)
        assertEquals(0L, solo.partnerShare)
        val s = Calc.summarize(listOf(sale, solo, sale.copy(voided = true)), emptyList())
        assertEquals(4_000L, s.partnerShare)
        assertEquals(20_000L - 4_000L, s.shopProfit)
        val list = Calc.partnerSummaries(listOf(sale, sale.copy(id = 10), solo))
        assertEquals(1, list.size)
        assertEquals(2, list[0].deals)
        assertEquals(8_000L, list[0].share)
        assertEquals(90_000L, list[0].capital)
    }

    @Test fun pinRulesAndHashing() {
        assertTrue(PinCrypto.isValidPin("1234"))
        assertTrue(PinCrypto.isValidPin("12345678"))
        assertFalse(PinCrypto.isValidPin("123"))
        assertFalse(PinCrypto.isValidPin("123456789"))
        assertFalse(PinCrypto.isValidPin("12a4"))
        val salt = PinCrypto.newSalt()
        val h = PinCrypto.hash("4821", salt)
        assertTrue(PinCrypto.matches("4821", salt, h))
        assertFalse(PinCrypto.matches("4822", salt, h))
        assertNotEquals(h, PinCrypto.hash("4821", PinCrypto.newSalt()))
        assertFalse(h.contains("4821"))
        val code = PinCrypto.newRecoveryCode()
        assertEquals(PinCrypto.RECOVERY_LENGTH, code.length)
        assertTrue(code.all { it in '0'..'9' })
    }

    @Test fun wrongPinAttemptsGetSlower() {
        assertEquals(0L, PinPolicy.waitAfter(0))
        assertEquals(0L, PinPolicy.waitAfter(PinPolicy.FREE_ATTEMPTS - 1))
        val first = PinPolicy.waitAfter(PinPolicy.FREE_ATTEMPTS)
        assertTrue(first > 0)
        assertTrue(PinPolicy.waitAfter(PinPolicy.FREE_ATTEMPTS + 1) > first)
        assertEquals(15 * 60_000L, PinPolicy.waitAfter(500))
    }
}
