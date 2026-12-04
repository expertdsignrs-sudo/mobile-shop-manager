package com.mobileshop.manager

import com.mobileshop.manager.data.Product
import com.mobileshop.manager.domain.Inventory
import com.mobileshop.manager.domain.StockFilter
import org.junit.Assert.assertEquals
import org.junit.Test

class InventoryFilterTest {
    private fun p(id: Long, brand: String, model: String, qty: Int, imei1: String? = null, imei2: String? = null) =
        Product(id, brand, model, 8, 128, "Black", imei1, imei2, 50_000, 60_000, qty, 0, 0)

    private val list = listOf(
        p(1, "Samsung", "Galaxy S23", 1, "356938035643809", "356938035643817"),
        p(2, "Apple", "iPhone 14", 0, "490154203237518"),
        p(3, "Oppo", "A17 Case", 5)
    )

    @Test fun searchMatchesBrandModelAndEitherImei() {
        assertEquals(listOf(1L), Inventory.filter(list, "samsung", StockFilter.ALL).map { it.id })
        assertEquals(listOf(2L), Inventory.filter(list, " IPHONE ", StockFilter.ALL).map { it.id })
        assertEquals(listOf(1L), Inventory.filter(list, "5643817", StockFilter.ALL).map { it.id })
    }

    @Test fun stockFilters() {
        assertEquals(listOf(1L, 3L), Inventory.filter(list, "", StockFilter.IN_STOCK).map { it.id })
        assertEquals(listOf(2L), Inventory.filter(list, "", StockFilter.SOLD_OUT).map { it.id })
        assertEquals(3, Inventory.filter(list, "", StockFilter.ALL).size)
    }

    @Test fun queryAndStockCombine() {
        assertEquals(emptyList<Long>(), Inventory.filter(list, "apple", StockFilter.IN_STOCK).map { it.id })
    }
}
