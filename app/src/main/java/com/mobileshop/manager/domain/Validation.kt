package com.mobileshop.manager.domain

/* ---------- raw form input (everything is text, exactly as typed) ---------- */

data class ProductInput(
    val brand: String = "",
    val model: String = "",
    val ram: String = "",
    val storage: String = "",
    val colour: String = "",
    val imei1: String = "",
    val imei2: String = "",
    val purchasePrice: String = "",
    val sellingPrice: String = "",
    val quantity: String = "1"
)

data class SaleInput(
    val productId: Long? = null,
    val quantity: String = "1",
    val unitPrice: String = "",
    val paymentStatus: PaymentStatus = PaymentStatus.PAID,
    val amountPaid: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val imei: String = "",
    val soldAt: Long = System.currentTimeMillis(),
    val note: String = ""
)

data class PurchaseInput(
    val mode: PurchaseMode = PurchaseMode.NEW_PHONE,
    val existingProductId: Long? = null,
    val product: ProductInput = ProductInput(),
    val restockQuantity: String = "1",
    val restockCost: String = "",
    val supplierName: String = "",
    val supplierPhone: String = "",
    val purchasedAt: Long = System.currentTimeMillis(),
    val note: String = ""
)

/* ---------- validated data ---------- */

data class ProductData(
    val brand: String,
    val model: String,
    val ramGb: Int,
    val storageGb: Int,
    val colour: String,
    val imei1: String?,
    val imei2: String?,
    val purchasePrice: Long,
    val sellingPrice: Long,
    val quantity: Int
) {
    val tracked: Boolean get() = imei1 != null
    val label: String get() = Labels.product(brand, model, ramGb, storageGb, colour)
}

data class SaleData(
    val productId: Long,
    val quantity: Int,
    val unitPrice: Long,
    val amountPaid: Long,
    val customerName: String,
    val customerPhone: String,
    val imei: String?,
    val soldAt: Long,
    val note: String
)

/** [product] is set for a brand-new phone; [existingProductId] for a restock of a bulk item. */
data class PurchaseData(
    val existingProductId: Long?,
    val product: ProductData?,
    val quantity: Int,
    val unitCost: Long,
    val supplierName: String,
    val supplierPhone: String,
    val purchasedAt: Long,
    val note: String
)

/* ---------- validators ---------- */

object Validators {
    const val MAX_MONEY = 100_000_000L
    private const val FUTURE_GRACE_MS = 5 * 60 * 1000L

    /** Whole rupees only: digits with optional comma/space separators. Returns null if invalid. */
    fun parseMoney(raw: String): Long? {
        val s = raw.filter { it != ',' && it != ' ' }
        if (s.isEmpty() || s.length > 12 || !s.all { it in '0'..'9' }) return null
        return s.toLongOrNull()
    }

    private fun parseCount(raw: String): Int? {
        val s = raw.trim()
        if (s.isEmpty() || s.length > 7 || !s.all { it in '0'..'9' }) return null
        return s.toIntOrNull()
    }

    /** Returns an error message, or null when the phone number is acceptable (10-15 digits). */
    fun phoneError(raw: String, required: Boolean): String? {
        val t = raw.trim()
        if (t.isEmpty()) return if (required) "Enter a phone number" else null
        if (t.any { !(it in '0'..'9' || it == '+' || it == ' ' || it == '-' || it == '(' || it == ')') }) {
            return "Phone number can only contain digits, spaces, + and -"
        }
        val digits = t.count { it in '0'..'9' }
        return if (digits in 10..15) null else "Enter a valid phone number (10-15 digits)"
    }

    private fun imeiOrNull(raw: String, field: Field, errors: MutableMap<Field, String>): String? {
        val t = raw.trim()
        if (t.isEmpty()) return null
        if (t.any { !(it in '0'..'9' || it == ' ' || it == '-') }) {
            errors[field] = "IMEI must contain digits only"
            return null
        }
        val n = Imei.normalize(t)
        if (n.length != Imei.LENGTH) {
            errors[field] = "IMEI must be exactly 15 digits (you entered ${n.length})"
            return null
        }
        return n
    }

    private fun text(
        raw: String, field: Field, name: String, max: Int, errors: MutableMap<Field, String>
    ): String {
        val t = raw.trim().replace(Regex("\\s+"), " ")
        if (t.isEmpty()) errors[field] = "Enter the $name"
        else if (t.length > max) errors[field] = "$name is too long (max $max characters)"
        return t
    }

    private fun money(
        raw: String, field: Field, name: String, errors: MutableMap<Field, String>
    ): Long {
        val v = parseMoney(raw)
        if (v == null) errors[field] = "Enter $name as a whole number of rupees"
        else if (v <= 0L) errors[field] = "$name must be more than zero"
        else if (v > MAX_MONEY) errors[field] = "$name is too large"
        return v ?: 0L
    }

    fun validateProduct(input: ProductInput): Validated<ProductData> {
        val e = linkedMapOf<Field, String>()
        val brand = text(input.brand, Field.BRAND, "brand", 40, e)
        val model = text(input.model, Field.MODEL, "model", 60, e)
        val colour = text(input.colour, Field.COLOUR, "colour", 30, e)

        val ram = parseCount(input.ram)
        if (ram == null || ram !in 1..64) e[Field.RAM] = "Enter RAM in GB (1-64)"
        val storage = parseCount(input.storage)
        if (storage == null || storage !in 1..2048) e[Field.STORAGE] = "Enter storage in GB (1-2048)"

        val imei1 = imeiOrNull(input.imei1, Field.IMEI1, e)
        val imei2 = imeiOrNull(input.imei2, Field.IMEI2, e)
        val imei1Typed = input.imei1.isNotBlank()
        val imei2Typed = input.imei2.isNotBlank()
        if (imei2Typed && !imei1Typed && Field.IMEI2 !in e) e[Field.IMEI1] = "Enter IMEI 1 before IMEI 2"
        if (imei1 != null && imei1 == imei2) e[Field.IMEI2] = "IMEI 2 must be different from IMEI 1"

        val cost = money(input.purchasePrice, Field.PURCHASE_PRICE, "the purchase price", e)
        val price = money(input.sellingPrice, Field.SELLING_PRICE, "the selling price", e)

        val qty = parseCount(input.quantity)
        if (qty == null || qty > 100_000) {
            e[Field.QUANTITY] = "Enter the quantity (0 or more)"
        } else if ((imei1Typed || imei2Typed) && qty > 1) {
            e[Field.QUANTITY] = "A phone with an IMEI is a single unit: quantity must be 0 or 1"
        }

        if (e.isNotEmpty()) return Validated.Invalid(e)
        return Validated.Valid(
            ProductData(brand, model, ram!!, storage!!, colour, imei1, imei2, cost, price, qty!!)
        )
    }

    fun validateSale(input: SaleInput, now: Long = System.currentTimeMillis()): Validated<SaleData> {
        val e = linkedMapOf<Field, String>()
        if (input.productId == null) e[Field.PRODUCT] = "Choose the phone being sold"

        val qty = parseCount(input.quantity)
        if (qty == null || qty < 1 || qty > 100_000) e[Field.QUANTITY] = "Enter a quantity of 1 or more"

        val price = money(input.unitPrice, Field.UNIT_PRICE, "the selling price", e)
        val total = if (qty != null && price > 0) qty.toLong() * price else 0L

        var paid = 0L
        when (input.paymentStatus) {
            PaymentStatus.PAID -> paid = total
            PaymentStatus.PENDING -> paid = 0L
            PaymentStatus.PARTIAL -> {
                val p = parseMoney(input.amountPaid)
                if (p == null || p <= 0L) {
                    e[Field.AMOUNT_PAID] = "Enter the amount received so far"
                } else if (total > 0 && p >= total) {
                    e[Field.AMOUNT_PAID] = "Partial payment must be less than the total (${total})"
                } else {
                    paid = p
                }
            }
        }

        val name = text(input.customerName, Field.CUSTOMER_NAME, "customer name", 60, e)
        if (name.isNotEmpty() && name.length < 2) e[Field.CUSTOMER_NAME] = "Customer name is too short"
        phoneError(input.customerPhone, required = true)?.let { e[Field.CUSTOMER_PHONE] = it }

        val imei = imeiOrNull(input.imei, Field.IMEI1, e)
        if (imei != null && qty != null && qty != 1) e[Field.QUANTITY] = "When an IMEI is entered, quantity must be 1"

        if (input.soldAt > now + FUTURE_GRACE_MS) e[Field.DATE] = "The sale date cannot be in the future"
        if (input.note.trim().length > 200) e[Field.NOTE] = "Note is too long (max 200 characters)"

        if (e.isNotEmpty()) return Validated.Invalid(e)
        return Validated.Valid(
            SaleData(
                productId = input.productId!!,
                quantity = qty!!,
                unitPrice = price,
                amountPaid = paid,
                customerName = name,
                customerPhone = input.customerPhone.trim(),
                imei = imei,
                soldAt = input.soldAt,
                note = input.note.trim()
            )
        )
    }

    fun validatePurchase(input: PurchaseInput, now: Long = System.currentTimeMillis()): Validated<PurchaseData> {
        val e = linkedMapOf<Field, String>()
        var product: ProductData? = null
        var quantity = 0
        var unitCost = 0L

        if (input.mode == PurchaseMode.NEW_PHONE) {
            when (val r = validateProduct(input.product)) {
                is Validated.Valid -> {
                    product = r.value
                    quantity = r.value.quantity
                    unitCost = r.value.purchasePrice
                    if (quantity < 1) e[Field.QUANTITY] = "Enter how many were purchased (at least 1)"
                }
                is Validated.Invalid -> e.putAll(r.errors)
            }
        } else {
            if (input.existingProductId == null) e[Field.PRODUCT] = "Choose the item to restock"
            val q = parseCount(input.restockQuantity)
            if (q == null || q < 1 || q > 100_000) e[Field.QUANTITY] = "Enter the quantity received (at least 1)"
            else quantity = q
            unitCost = money(input.restockCost, Field.PURCHASE_PRICE, "the purchase price", e)
        }

        val supplier = text(input.supplierName, Field.SUPPLIER_NAME, "supplier name", 60, e)
        phoneError(input.supplierPhone, required = false)?.let { e[Field.SUPPLIER_PHONE] = it }
        if (input.purchasedAt > now + FUTURE_GRACE_MS) e[Field.DATE] = "The purchase date cannot be in the future"
        if (input.note.trim().length > 200) e[Field.NOTE] = "Note is too long (max 200 characters)"

        if (e.isNotEmpty()) return Validated.Invalid(e)
        return Validated.Valid(
            PurchaseData(
                existingProductId = if (input.mode == PurchaseMode.RESTOCK) input.existingProductId else null,
                product = product,
                quantity = quantity,
                unitCost = unitCost,
                supplierName = supplier,
                supplierPhone = input.supplierPhone.trim(),
                purchasedAt = input.purchasedAt,
                note = input.note.trim()
            )
        )
    }

    /** Validates a payment amount typed in the "update payment" dialog. */
    fun validatePaymentAmount(raw: String, total: Long): Validated<Long> {
        val v = parseMoney(raw)
        return when {
            v == null -> Validated.Invalid(mapOf(Field.AMOUNT_PAID to "Enter the amount received (whole rupees)"))
            v > total -> Validated.Invalid(mapOf(Field.AMOUNT_PAID to "Cannot be more than the total ($total)"))
            else -> Validated.Valid(v)
        }
    }
}
