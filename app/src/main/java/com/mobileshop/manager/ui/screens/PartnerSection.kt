package com.mobileshop.manager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.mobileshop.manager.domain.Field
import com.mobileshop.manager.ui.components.AppTextField
import com.mobileshop.manager.ui.components.ChipRow
import com.mobileshop.manager.ui.components.MoneyField
import com.mobileshop.manager.ui.components.NumberField
import com.mobileshop.manager.ui.components.SwitchRow

/**
 * Optional partner / investor deal. Switched off it takes one line, so solo deals stay quick.
 * The partner receives [share]% of the profit of the deal; the rest stays with the shop.
 */
@Composable
fun PartnerSection(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    name: String,
    capital: String,
    share: String,
    errors: Map<Field, String>,
    onName: (String) -> Unit,
    onCapital: (String) -> Unit,
    onShare: (String) -> Unit,
    knownNames: List<String> = emptyList()
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SwitchRow(
            "Partner / investor deal", enabled, onToggle,
            hint = if (enabled) null else "Off = solo deal"
        )
        if (enabled) {
            AppTextField(
                name, onName, "Partner name", error = errors[Field.PARTNER_NAME],
                capitalization = KeyboardCapitalization.Words
            )
            if (knownNames.isNotEmpty()) {
                ChipRow(knownNames, name, { it }, onName)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MoneyField(
                    capital, onCapital, "Capital put in", Modifier.weight(1f),
                    error = errors[Field.PARTNER_CAPITAL]
                )
                NumberField(
                    share, onShare, "Partner share %", Modifier.weight(1f),
                    error = errors[Field.PARTNER_SHARE], maxLength = 2,
                    hint = "of the profit"
                )
            }
        }
    }
}
