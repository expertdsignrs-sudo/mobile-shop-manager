package com.mobileshop.manager.domain

import com.mobileshop.manager.data.Product

enum class StockFilter(val label: String) { ALL("All"), IN_STOCK("In stock"), SOLD_OUT("Sold out") }

object Inventory {
    /** Search over brand, model, colour and both IMEIs, plus the stock filter. */
    fun filter(products: List<Product>, query: String, stock: StockFilter): List<Product> {
        val q = query.trim().lowercase()
        return products.filter { p ->
            val stockOk = when (stock) {
                StockFilter.ALL -> true
                StockFilter.IN_STOCK -> p.quantity > 0
                StockFilter.SOLD_OUT -> p.quantity == 0
            }
            val queryOk = q.isEmpty() || listOfNotNull(p.brand, p.model, p.colour, p.imei1, p.imei2)
                .joinToString(" ").lowercase().contains(q)
            stockOk && queryOk
        }
    }
}
