package com.mobileshop.manager

import com.mobileshop.manager.domain.AccountType
import com.mobileshop.manager.domain.Ledger
import com.mobileshop.manager.domain.ProductData
import com.mobileshop.manager.domain.PurchaseData
import com.mobileshop.manager.domain.PurchaseInput
import com.mobileshop.manager.domain.SaleData
import com.mobileshop.manager.domain.SaleInput
import com.mobileshop.manager.domain.SaveResult
import com.mobileshop.manager.domain.Validated
import com.mobileshop.manager.domain.Validators
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The account chosen on a form must carry through to where the money actually lands. */
class AccountSelectionTest {
    private val s = Shop()
    private fun ok(r: SaveResult): Long { assertTrue("expected success but got $r", r is SaveResult.Success); return (r as SaveResult.Success).id }
    private fun balances() = Ledger.accountBalances(
        s.accounts.rows.value, s.payments.rows.value, s.expenses.rows.value, s.distributions.rows.value, s.capital.rows.value, s.investorPayouts.rows.value
    ).associate { it.account.id to it.balance }

    @Test fun saleValidationCarriesTheChosenAccount() {
        val input = SaleInput(productId = 1, quantity = "1", unitPrice = "1000", customerName = "Ali", accountId = 7)
        val v = Validators.validateSale(input)
        assertTrue(v is Validated.Valid)
        assertEquals(7L, (v as Validated.Valid).value.accountId)
        assertEquals(null, (Validators.validateSale(input.copy(accountId = null)) as Validated.Valid).value.accountId)
    }

    @Test fun purchaseValidationCarriesTheChosenAccount() {
        val input = PurchaseInput(
            product = com.mobileshop.manager.domain.ProductInput(brand = "Vivo", model = "Y20", purchasePrice = "20000", sellingPrice = "25000", quantity = "1"),
            supplierName = "Haji", accountId = 9
        )
        val v = Validators.validatePurchase(input)
        assertTrue(v.toString(), v is Validated.Valid)
        assertEquals(9L, (v as Validated.Valid).value.accountId)
    }

    @Test fun saleMoneyLandsInTheChosenBankAccountNotCash() = runBlocking {
        val bank = ok(s.repo.addAccount("HBL Bank", AccountType.BANK, 10_000))
        val pid = s.purchases.rows.value.let {
            ok(s.repo.recordPurchase(PurchaseData(null, ProductData("Vivo", "Y20", 4, 64, "Blue", "356938035643809", null, 20_000, 25_000, 1, null), 1, 20_000, "", "", 1000, "")))
            s.products.rows.value.first().id
        }
        val cashBefore = balances().filterKeys { it != bank }.values.sum()
        ok(s.repo.recordSale(SaleData(pid, 1, 25_000, 25_000, "Ali", "", null, 2000, "", null, accountId = bank)))
        assertEquals(35_000L, balances()[bank])                                  // 10,000 opening + 25,000 received
        assertEquals(cashBefore, balances().filterKeys { it != bank }.values.sum()) // cash untouched by this sale
    }

    @Test fun purchasePaymentLeavesTheChosenAccount() = runBlocking {
        val bank = ok(s.repo.addAccount("HBL Bank", AccountType.BANK, 100_000))
        ok(s.repo.recordPurchase(PurchaseData(null, ProductData("Vivo", "Y20", 4, 64, "Blue", "356938035643809", null, 20_000, 25_000, 1, null), 1, 20_000, "Haji", "", 1000, "", accountId = bank)))
        assertEquals(80_000L, balances()[bank])
    }

    @Test fun accountRulesStillHold() = runBlocking {
        ok(s.repo.addAccount("Meezan", AccountType.BANK, 0))
        assertTrue(s.repo.addAccount("meezan", AccountType.BANK, 0) is SaveResult.Rejected) // same name twice
        assertTrue(s.repo.addAccount("", AccountType.CASH, 0) is SaveResult.Rejected)
        val id = s.accounts.rows.value.first { it.name == "Meezan" }.id
        ok(s.repo.setAccountOpening(id, 5_000))
        assertEquals(5_000L, balances()[id])
    }
}
