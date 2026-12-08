package com.mobileshop.manager.domain

import com.mobileshop.manager.data.Party
import com.mobileshop.manager.data.Payment
import com.mobileshop.manager.data.Sale

data class InvoiceLine(val item: String, val imei: String, val quantity: Int, val unitPrice: Long, val total: Long)

/** What is printed on an invoice / receipt. Built only from saved records, so it always matches the ledger. */
data class Invoice(
    val number: String,
    val date: Long,
    val customerName: String,
    val customerPhone: String,
    val lines: List<InvoiceLine>,
    val total: Long,
    val paid: Long,
    /** Still unpaid on this invoice. */
    val due: Long,
    /** The customer's whole ledger balance now (only for named customers), null for walk-in. */
    val ledgerBalance: Long?,
    val cancelled: Boolean
)

object InvoiceBuilder {
    /** Builds the invoice that [sale] belongs to (all lines sharing its invoice number, or the sale alone). */
    fun forSale(sale: Sale, allSales: List<Sale>, payments: List<Payment>, parties: List<Party>): Invoice {
        val group = if (sale.invoiceId != null) allSales.filter { it.invoiceId == sale.invoiceId }.sortedBy { it.id } else listOf(sale)
        val lines = group.filter { !it.voided }.map {
            InvoiceLine(it.itemLabel, listOfNotNull(it.imei1, it.imei2).joinToString(" / "), it.netQuantity, it.unitPrice, Ledger.saleTotal(it))
        }
        val total = lines.sumOf { it.total }
        val paid = group.filter { !it.voided }.sumOf { Ledger.paidFor(it.id, payments) }
        val party = sale.partyId?.let { id -> parties.firstOrNull { it.id == id } }
        val first = group.first()
        return Invoice(
            number = "INV-" + (sale.invoiceId ?: sale.id).toString().padStart(5, '0'),
            date = first.soldAt,
            customerName = sale.customerName, customerPhone = sale.customerPhone,
            lines = lines, total = total, paid = paid, due = maxOf(0L, total - paid),
            ledgerBalance = party?.let { Ledger.customerBalance(it, allSales, payments) },
            cancelled = group.all { it.voided }
        )
    }
}
