package com.mobileshop.manager.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobileshop.manager.data.CapitalEntry
import com.mobileshop.manager.data.Distribution
import com.mobileshop.manager.data.Expense
import com.mobileshop.manager.data.Sale
import com.mobileshop.manager.data.SaleReturn
import com.mobileshop.manager.data.InvestorPayout
import com.mobileshop.manager.data.ShopProfile
import com.mobileshop.manager.data.ShopRepository
import com.mobileshop.manager.domain.Field
import com.mobileshop.manager.domain.InvestmentMath
import com.mobileshop.manager.domain.InvestorMonth
import com.mobileshop.manager.domain.InvestorTotals
import com.mobileshop.manager.domain.MonthReport
import com.mobileshop.manager.domain.PeriodMath
import com.mobileshop.manager.domain.ProfitMath
import com.mobileshop.manager.domain.ReportPeriod
import com.mobileshop.manager.domain.SaveResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val WhileShown = SharingStarted.WhileSubscribed(5_000)

/** Shop name, address, contact and invoice footer: printed on every invoice. */
class ShopProfileViewModel(private val repo: ShopRepository) : ViewModel() {
    val profile: StateFlow<ShopProfile?> = repo.shopProfile.stateIn(viewModelScope, WhileShown, null)
    var message by mutableStateOf<String?>(null)
        private set
    fun consumeMessage() { message = null }

    fun save(p: ShopProfile, onSaved: () -> Unit) {
        viewModelScope.launch {
            val r = try { repo.saveShopProfile(p) } catch (e: CancellationException) { throw e } catch (e: Exception) {
                SaveResult.Rejected(Field.PARTNER_NAME, "Could not save - nothing was changed")
            }
            when (r) {
                is SaveResult.Success -> { message = "Shop details saved"; onSaved() }
                is SaveResult.Rejected -> message = r.errors.values.firstOrNull()
            }
        }
    }
}

data class PartnersState(
    val monthReport: MonthReport,
    val month: InvestorMonth,
    val totals: List<InvestorTotals>,
    val finished: List<InvestorMonth>,
    val entries: List<CapitalEntry>,
    val payouts: List<InvestorPayout>,
    val isCurrentMonth: Boolean,
    val totalCapital: Long
)

class PartnersViewModel(private val repo: ShopRepository) : ViewModel() {
    var anchor by mutableStateOf(System.currentTimeMillis())
        private set
    var message by mutableStateOf<String?>(null)
        private set

    private val anchorFlow = kotlinx.coroutines.flow.MutableStateFlow(anchor)

    val state: StateFlow<PartnersState?> =
        combine(
            combine(repo.allSales, repo.allExpenses, repo.allDistributions, repo.allReturns) { s, e, d, r -> listOf(s, e, d, r) },
            combine(repo.allInvestors, repo.allCapital, repo.allInvestorPayouts) { i, c, p -> Triple(i, c, p) },
            anchorFlow
        ) { l, (inv, cap, pay), a ->
            @Suppress("UNCHECKED_CAST") val s = l[0] as List<Sale>
            @Suppress("UNCHECKED_CAST") val e = l[1] as List<Expense>
            @Suppress("UNCHECKED_CAST") val d = l[2] as List<Distribution>
            @Suppress("UNCHECKED_CAST") val ret = l[3] as List<SaleReturn>
            val now = System.currentTimeMillis()
            val range = ProfitMath.monthRange(a)
            val report = ProfitMath.month(range, s, e, d, ret)
            val month = InvestmentMath.month(range, report.shopShare, inv, cap, pay)
            val finished = InvestmentMath.finishedMonths(now, s, e, d, ret, inv, cap, pay)
            val totals = inv.map { InvestmentMath.totals(it, finished, cap, pay) }.sortedByDescending { it.currentCapital }
            PartnersState(
                report, month, totals, finished, cap, pay,
                isCurrentMonth = ProfitMath.monthRange(now).startInclusive == range.startInclusive,
                totalCapital = InvestmentMath.totalCapital(cap)
            ) as PartnersState?
        }.stateIn(viewModelScope, WhileShown, null)

    fun shift(steps: Int) {
        anchor = PeriodMath.shift(ReportPeriod.MONTH, anchor, steps)
        anchorFlow.value = anchor
    }

    fun consumeMessage() { message = null }

    private fun write(block: suspend () -> SaveResult) {
        viewModelScope.launch {
            val r = try { block() } catch (e: CancellationException) { throw e } catch (e: Exception) {
                SaveResult.Rejected(Field.AMOUNT_PAID, "Something went wrong - nothing was changed")
            }
            if (r is SaveResult.Rejected) message = r.errors.values.firstOrNull()
        }
    }

    fun addPartner(name: String, phone: String, initial: Long) =
        write { repo.addInvestor(name, phone, initial, null, System.currentTimeMillis()) }
    fun invest(investorId: Long, amount: Long, note: String) =
        write { repo.changeCapital(investorId, true, amount, null, System.currentTimeMillis(), note) }
    fun withdraw(investorId: Long, amount: Long, note: String) =
        write { repo.changeCapital(investorId, false, amount, null, System.currentTimeMillis(), note) }
    fun voidCapital(id: Long) = write { repo.voidCapitalEntry(id) }
    fun payProfit(investorId: Long, monthStart: Long, amount: Long) =
        write { repo.payInvestorProfit(investorId, monthStart, amount, null, System.currentTimeMillis()) }
    fun voidPayout(id: Long) = write { repo.voidInvestorPayout(id) }
}
