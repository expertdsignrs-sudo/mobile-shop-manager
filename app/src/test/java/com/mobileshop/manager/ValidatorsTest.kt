package com.mobileshop.manager

import com.mobileshop.manager.domain.Field
import com.mobileshop.manager.domain.PaymentStatus
import com.mobileshop.manager.domain.ProductInput
import com.mobileshop.manager.domain.PurchaseInput
import com.mobileshop.manager.domain.PurchaseMode
import com.mobileshop.manager.domain.SaleInput
import com.mobileshop.manager.domain.Validated
import com.mobileshop.manager.domain.Validators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidatorsTest {
    private val now = 1_800_000_000_000L
    private val good = ProductInput(
        brand = "Samsung", model = "Galaxy A15", ram = "8", storage = "128", colour = "Black",
        imei1 = "490154203237518", imei2 = "", purchasePrice = "30,000", sellingPrice = "36000", quantity = "1"
    )

    private fun errorsOf(v: Validated<*>): Map<Field, String> =
        (v as? Validated.Invalid)?.errors ?: emptyMap()

    @Test fun validProductIsAccepted() {
        val v = Validators.validateProduct(good) as Validated.Valid
        assertEquals(30_000L, v.value.purchasePrice)
        assertEquals("490154203237518", v.value.imei1)
        assertNull(v.value.imei2)
        assertTrue(v.value.tracked)
    }

    @Test fun quickBuyNeedsOnlyNameAndPurchasePrice() {
        val e = errorsOf(Validators.validateProduct(ProductInput()))
        assertEquals(setOf(Field.MODEL, Field.PURCHASE_PRICE), e.keys)
        val quick = Validators.validateProduct(ProductInput(model = "iPhone 13 Pro", purchasePrice = "90000")) as Validated.Valid
        assertEquals(0, quick.value.ramGb)
        assertEquals(0L, quick.value.sellingPrice)
        assertEquals("", quick.value.brand)
        assertNull(quick.value.imei1)
        assertNull(quick.value.partner)
        assertEquals("iPhone 13 Pro", quick.value.label)
    }

    @Test fun badImeiCheckDigitNeverBlocksSaving() {
        // 15 digits with a wrong Luhn digit is only a warning in the UI; the validator accepts it
        val v = Validators.validateProduct(good.copy(imei1 = "354648879797994", imei2 = "576497646976494"))
        assertTrue(v is Validated.Valid)
    }

    @Test fun partnerDealIsOptionalButConsistent() {
        assertNull((Validators.validateProduct(good) as Validated.Valid).value.partner)
        val ok = Validators.validateProduct(good.copy(partnerName = " Asad ", partnerCapital = "20,000", partnerShare = "40")) as Validated.Valid
        assertEquals("Asad", ok.value.partner!!.name)
        assertEquals(20_000L, ok.value.partner!!.capital)
        assertEquals(40, ok.value.partner!!.sharePct)
        assertTrue(Field.PARTNER_SHARE in errorsOf(Validators.validateProduct(good.copy(partnerName = "Asad"))))
        assertTrue(Field.PARTNER_SHARE in errorsOf(Validators.validateProduct(good.copy(partnerName = "Asad", partnerShare = "100"))))
        assertTrue(Field.PARTNER_SHARE in errorsOf(Validators.validateProduct(good.copy(partnerName = "Asad", partnerShare = "0"))))
        assertTrue(Field.PARTNER_CAPITAL in errorsOf(Validators.validateProduct(good.copy(partnerName = "Asad", partnerShare = "50", partnerCapital = "x"))))
        assertTrue(Field.PARTNER_NAME in errorsOf(Validators.validateProduct(good.copy(partnerShare = "50"))))
    }

    @Test fun imeiRules() {
        assertTrue(Field.IMEI1 in errorsOf(Validators.validateProduct(good.copy(imei1 = "12345"))))
        assertTrue(Field.IMEI1 in errorsOf(Validators.validateProduct(good.copy(imei1 = "49015420323751A"))))
        assertTrue(Field.IMEI2 in errorsOf(Validators.validateProduct(good.copy(imei2 = good.imei1)))) // same as IMEI 1
        assertTrue(Field.IMEI1 in errorsOf(Validators.validateProduct(good.copy(imei1 = "", imei2 = "490154203237518"))))
        val spaced = Validators.validateProduct(good.copy(imei1 = "49015 4203 237518")) as Validated.Valid
        assertEquals("490154203237518", spaced.value.imei1)
    }

    @Test fun imeiPhoneIsASingleUnitButBulkStockIsNot() {
        assertTrue(Field.QUANTITY in errorsOf(Validators.validateProduct(good.copy(quantity = "5"))))
        assertTrue(Validators.validateProduct(good.copy(quantity = "0")) is Validated.Valid)
        assertTrue(Validators.validateProduct(good.copy(imei1 = "", quantity = "25")) is Validated.Valid)
    }

    @Test fun moneyAndNumberParsing() {
        assertEquals(1_250_000L, Validators.parseMoney("1,250,000"))
        assertNull(Validators.parseMoney("12.5"))
        assertNull(Validators.parseMoney("-5"))
        assertNull(Validators.parseMoney("abc"))
        assertNull(Validators.parseMoney(""))
        assertTrue(Field.PURCHASE_PRICE in errorsOf(Validators.validateProduct(good.copy(purchasePrice = "0"))))
        assertTrue(Field.SELLING_PRICE in errorsOf(Validators.validateProduct(good.copy(sellingPrice = "999999999999"))))
        assertTrue(Field.RAM in errorsOf(Validators.validateProduct(good.copy(ram = "0"))))
        assertTrue(Field.STORAGE in errorsOf(Validators.validateProduct(good.copy(storage = "5000"))))
    }

    @Test fun phoneRules() {
        assertNull(Validators.phoneError("0300 1234567", required = true))
        assertNull(Validators.phoneError("+92-300-1234567", required = true))
        assertNull(Validators.phoneError("", required = false))
        assertEquals("Enter a phone number", Validators.phoneError("", required = true))
        assertTrue(Validators.phoneError("12345", required = true) != null)
        assertTrue(Validators.phoneError("03001234abc", required = true) != null)
    }

    private val sale = SaleInput(
        productId = 1L, quantity = "1", unitPrice = "40000", paymentStatus = PaymentStatus.PAID,
        customerName = "Ali Raza", customerPhone = "03001234567", soldAt = now
    )

    @Test fun saleDerivesPaymentAmountsFromStatus() {
        val paid = Validators.validateSale(sale, now) as Validated.Valid
        assertEquals(40_000L, paid.value.amountPaid)
        val pending = Validators.validateSale(sale.copy(paymentStatus = PaymentStatus.PENDING), now) as Validated.Valid
        assertEquals(0L, pending.value.amountPaid)
        val partial = Validators.validateSale(sale.copy(paymentStatus = PaymentStatus.PARTIAL, amountPaid = "15000"), now) as Validated.Valid
        assertEquals(15_000L, partial.value.amountPaid)
        assertTrue(Field.AMOUNT_PAID in errorsOf(Validators.validateSale(sale.copy(paymentStatus = PaymentStatus.PARTIAL, amountPaid = "40000"), now)))
        assertTrue(Field.AMOUNT_PAID in errorsOf(Validators.validateSale(sale.copy(paymentStatus = PaymentStatus.PARTIAL, amountPaid = ""), now)))
    }

    @Test fun saleRequiresProductCustomerAndSaneDate() {
        val e = errorsOf(Validators.validateSale(SaleInput(soldAt = now), now))
        assertEquals(setOf(Field.PRODUCT, Field.UNIT_PRICE), e.keys)
        val walkIn = Validators.validateSale(sale.copy(customerName = "", customerPhone = ""), now) as Validated.Valid
        assertEquals("Walk-in customer", walkIn.value.customerName)
        assertTrue(Field.CUSTOMER_PHONE in errorsOf(Validators.validateSale(sale.copy(customerPhone = "123"), now)))
        val withPartner = Validators.validateSale(sale.copy(partnerName = "Kashif", partnerShare = "25"), now) as Validated.Valid
        assertEquals(25, withPartner.value.partner!!.sharePct)
        assertTrue(Field.DATE in errorsOf(Validators.validateSale(sale.copy(soldAt = now + 3_600_000), now)))
        assertTrue(Field.QUANTITY in errorsOf(Validators.validateSale(sale.copy(quantity = "0"), now)))
        assertTrue(Field.QUANTITY in errorsOf(Validators.validateSale(sale.copy(quantity = "2", imei = "490154203237518"), now)))
    }

    @Test fun purchaseNewPhoneAndRestockRules() {
        val newPhone = PurchaseInput(product = good, supplierName = "Hafiz Traders", purchasedAt = now)
        assertTrue(Validators.validatePurchase(newPhone, now) is Validated.Valid)
        assertTrue(Field.QUANTITY in errorsOf(Validators.validatePurchase(newPhone.copy(product = good.copy(quantity = "0")), now)))
        assertTrue(Validators.validatePurchase(newPhone.copy(supplierName = " "), now) is Validated.Valid) // supplier is optional
        assertTrue(Field.SUPPLIER_NAME in errorsOf(Validators.validatePurchase(newPhone.copy(supplierName = "x".repeat(61)), now)))
        assertTrue(Field.SUPPLIER_PHONE in errorsOf(Validators.validatePurchase(newPhone.copy(supplierPhone = "123"), now)))

        val restock = PurchaseInput(
            mode = PurchaseMode.RESTOCK, existingProductId = 7L, restockQuantity = "10", restockCost = "1200",
            supplierName = "Hafiz Traders", purchasedAt = now
        )
        val ok = Validators.validatePurchase(restock, now) as Validated.Valid
        assertEquals(7L, ok.value.existingProductId)
        assertEquals(12_000L, ok.value.quantity * ok.value.unitCost)
        assertTrue(Field.PRODUCT in errorsOf(Validators.validatePurchase(restock.copy(existingProductId = null), now)))
    }

    @Test fun paymentAmountDialogValidation() {
        assertEquals(Validated.Valid(500L), Validators.validatePaymentAmount("500", 1000))
        assertTrue(Validators.validatePaymentAmount("1001", 1000) is Validated.Invalid)
        assertTrue(Validators.validatePaymentAmount("x", 1000) is Validated.Invalid)
    }
}
