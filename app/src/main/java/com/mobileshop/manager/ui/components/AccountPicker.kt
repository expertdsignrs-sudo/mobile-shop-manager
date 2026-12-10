package com.mobileshop.manager.ui.components

import androidx.compose.runtime.Composable
import com.mobileshop.manager.data.Account

/** Chips for choosing a cash or bank account. Hidden while there is only one account, so simple shops see nothing new. */
@Composable
fun AccountPicker(accounts: List<Account>, selectedId: Long?, onSelect: (Long) -> Unit) {
    if (accounts.size < 2) return
    val current = accounts.firstOrNull { it.id == selectedId } ?: accounts.first()
    ChipRow(accounts, current, { it.name + if (it.type == "BANK") " (bank)" else "" }, { onSelect(it.id) })
}
