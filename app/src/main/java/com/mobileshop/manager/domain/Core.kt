package com.mobileshop.manager.domain

/** Identifies which input a validation message belongs to. */
enum class Field {
    BRAND, MODEL, RAM, STORAGE, COLOUR, IMEI1, IMEI2,
    PURCHASE_PRICE, SELLING_PRICE, QUANTITY,
    PRODUCT, CUSTOMER_NAME, CUSTOMER_PHONE, UNIT_PRICE, AMOUNT_PAID,
    SUPPLIER_NAME, SUPPLIER_PHONE, DATE, NOTE,
    PARTNER_NAME, PARTNER_CAPITAL, PARTNER_SHARE, CATEGORY,
    /** Not about an input: the account does not allow changes right now (read-only mode). */
    ACCOUNT
}

sealed interface Validated<out T> {
    data class Valid<T>(val value: T) : Validated<T>
    data class Invalid(val errors: Map<Field, String>) : Validated<Nothing>
}

/** Outcome of a write operation. Nothing is saved when the result is [Rejected]. */
sealed interface SaveResult {
    data class Success(val id: Long = 0) : SaveResult
    data class Rejected(val errors: Map<Field, String>) : SaveResult {
        constructor(field: Field, message: String) : this(mapOf(field to message))
    }
}

enum class PaymentStatus(val label: String) {
    PAID("Paid"), PARTIAL("Partial"), PENDING("Pending");

    companion object {
        fun of(total: Long, paid: Long): PaymentStatus = when {
            paid >= total -> PAID
            paid <= 0L -> PENDING
            else -> PARTIAL
        }
    }
}

enum class PurchaseMode { NEW_PHONE, RESTOCK }

/** Small pure helpers shared by repository, UI and tests. */
/** A partner / investor taking [sharePct]% of the profit of a deal (the rest stays with the shop). */
data class PartnerDeal(val name: String, val capital: Long, val sharePct: Int)

object Labels {
    /** "Apple 13 Pro · 8/256 GB · Red"; details that were not entered are simply left out. */
    fun product(brand: String, model: String, ramGb: Int, storageGb: Int, colour: String): String {
        val name = listOf(brand.trim(), model.trim()).filter { it.isNotEmpty() }.joinToString(" ")
        val specs = when {
            ramGb > 0 && storageGb > 0 -> "$ramGb/$storageGb GB"
            storageGb > 0 -> "$storageGb GB"
            ramGb > 0 -> "$ramGb GB RAM"
            else -> ""
        }
        return listOf(name, specs, colour.trim()).filter { it.isNotEmpty() }.joinToString(" · ")
    }

    /** Short name for lists: brand and model. */
    fun name(brand: String, model: String): String =
        listOf(brand.trim(), model.trim()).filter { it.isNotEmpty() }.joinToString(" ")
}

object Costing {
    /** Weighted-average unit cost after adding stock, rounded to the nearest rupee. */
    fun weightedAverage(oldQty: Int, oldCost: Long, addQty: Int, addCost: Long): Long {
        val total = oldQty.toLong() + addQty
        if (total <= 0L) return addCost
        val value = oldQty.toLong() * oldCost + addQty.toLong() * addCost
        return (value + total / 2) / total
    }
}
