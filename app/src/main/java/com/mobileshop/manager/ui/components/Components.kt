@file:OptIn(ExperimentalMaterial3Api::class)

package com.mobileshop.manager.ui.components

import com.mobileshop.manager.ui.theme.Radius
import com.mobileshop.manager.ui.theme.glassBorder
import com.mobileshop.manager.ui.theme.glassCardColors
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mobileshop.manager.domain.PaymentStatus
import com.mobileshop.manager.domain.TxnKind
import com.mobileshop.manager.domain.TxnRow
import com.mobileshop.manager.ui.theme.Danger
import com.mobileshop.manager.ui.theme.Info
import com.mobileshop.manager.ui.theme.Success
import com.mobileshop.manager.ui.theme.Warning
import com.mobileshop.manager.util.Dates
import com.mobileshop.manager.util.Fmt

/* ------------------------------------------------------------------ layout pieces */

@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: @Composable () -> Unit = {}
) {
    Row(modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing()
    }
}

/** The main "add" action of a list screen. It sits in the header, so it never covers a card's own buttons. */
@Composable
fun HeaderAddButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    if (LocalReadOnly.current) return
    Button(
        onClick = onClick,
        modifier = modifier,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 14.dp, end = 18.dp, top = 10.dp, bottom = 10.dp)
    ) {
        androidx.compose.material3.Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
        androidx.compose.foundation.layout.Spacer(Modifier.size(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

/** A label with an on/off switch. */
@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, hint: String? = null) {
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier = modifier.padding(top = 8.dp),
        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary
    )
}

@Composable
fun AppTopBar(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            navigationIconContentColor = MaterialTheme.colorScheme.primary,
            actionIconContentColor = MaterialTheme.colorScheme.primary
        )
    )
}

@Composable
fun CenteredProgress(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun EmptyState(title: String, message: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/* ------------------------------------------------------------------ cards and tags */

@Composable
fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    valueColor: Color? = null,
    caption: String? = null
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = modifier,
        shape = Radius.medium,
        colors = if (highlight) CardDefaults.cardColors(containerColor = scheme.primaryContainer.copy(alpha = 0.75f)) else glassCardColors(),
        border = if (highlight) BorderStroke(1.dp, scheme.primary.copy(alpha = 0.55f)) else glassBorder()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text(
                value,
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                color = valueColor ?: if (highlight) scheme.primary else scheme.onSurface,
                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis
            )
            if (caption != null) {
                Text(caption, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun Tag(text: String, color: Color, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(50), color = color.copy(alpha = 0.16f)) {
        Text(
            text, color = color, style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun statusColor(status: PaymentStatus): Color = when (status) {
    PaymentStatus.PAID -> Success
    PaymentStatus.PARTIAL -> Warning
    PaymentStatus.PENDING -> Danger
}

@Composable
fun StatusTag(status: PaymentStatus, modifier: Modifier = Modifier) =
    Tag(status.label, statusColor(status), modifier)

/** One sale or purchase line, used on the dashboard, in history lists and in reports. */
@Composable
fun TxnItem(row: TxnRow, modifier: Modifier = Modifier, footer: @Composable () -> Unit = {}) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = modifier.fillMaxWidth().alpha(if (row.voided) 0.55f else 1f),
        shape = Radius.medium,
        colors = glassCardColors(),
        border = glassBorder()
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (row.kind == TxnKind.SALE) Tag("Sale", scheme.primary) else Tag("Purchase", Info)
                        if (row.voided) Tag("Cancelled", Danger)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(row.title, style = MaterialTheme.typography.titleSmallBold(), color = scheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (row.subtitle.isNotBlank()) {
                        Text(row.subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (row.detail.isNotBlank()) {
                        Text(row.detail, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Text(Fmt.date(row.timestamp), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        Fmt.money(row.amount),
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = if (row.kind == TxnKind.SALE) scheme.primary else scheme.onSurface,
                        textDecoration = if (row.voided) TextDecoration.LineThrough else null
                    )
                    val st = row.status
                    if (st != null && !row.voided) {
                        Spacer(Modifier.height(6.dp))
                        StatusTag(st)
                    }
                }
            }
            footer()
        }
    }
}

private fun androidx.compose.material3.Typography.titleSmallBold() =
    titleSmall.copy(fontWeight = FontWeight.SemiBold)

/* ------------------------------------------------------------------ inputs */

/** Text-field colours on a glass fill, shared by every input in the app. */
@Composable
private fun glassFieldColors(): androidx.compose.material3.TextFieldColors {
    val fill = com.mobileshop.manager.ui.theme.LocalGlass.current.fill
    return androidx.compose.material3.OutlinedTextFieldDefaults.colors(
        focusedContainerColor = fill,
        unfocusedContainerColor = fill,
        errorContainerColor = fill,
        disabledContainerColor = fill,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline
    )
}

@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    hint: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    prefix: String? = null,
    singleLine: Boolean = true,
    secret: Boolean = false,
    trailing: (@Composable () -> Unit)? = null
) {
    val message = error ?: hint
    val supporting: (@Composable () -> Unit)? = if (message != null) ({ Text(message) }) else null
    val prefixSlot: (@Composable () -> Unit)? = if (prefix != null) ({ Text(prefix) }) else null
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        isError = error != null,
        supportingText = supporting,
        prefix = prefixSlot,
        trailingIcon = trailing,
        singleLine = singleLine,
        shape = Radius.small,
        colors = glassFieldColors(),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(capitalization = capitalization, keyboardType = keyboardType, imeAction = imeAction)
    )
}

/** Whole-rupee amount: only digits can be typed. */
@Composable
fun MoneyField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    hint: String? = null,
    imeAction: ImeAction = ImeAction.Next
) {
    AppTextField(
        value = value,
        onValueChange = { onValueChange(it.filter { c -> c in '0'..'9' }.take(12)) },
        label = label, modifier = modifier, error = error, hint = hint,
        keyboardType = KeyboardType.Number, imeAction = imeAction, prefix = "Rs "
    )
}

/** Digits-only field (IMEI, RAM, storage, quantity). */
@Composable
fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    hint: String? = null,
    maxLength: Int = 9,
    imeAction: ImeAction = ImeAction.Next,
    trailing: (@Composable () -> Unit)? = null
) {
    AppTextField(
        value = value,
        onValueChange = { onValueChange(it.filter { c -> c in '0'..'9' }.take(maxLength)) },
        label = label, modifier = modifier, error = error, hint = hint,
        keyboardType = KeyboardType.Number, imeAction = imeAction, trailing = trailing
    )
}

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onScan: (() -> Unit)? = null
) {
    val clear: (@Composable () -> Unit)? = if (value.isNotEmpty()) ({
        IconButton(onClick = { onValueChange("") }) { Icon(Icons.Filled.Close, contentDescription = "Clear search") }
    }) else if (onScan != null) ({ ScanButton(onScan) }) else null
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = clear,
        singleLine = true,
        shape = RoundedCornerShape(50),
        colors = glassFieldColors(),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
    )
}

/** A read-only field that opens a picker when tapped. */
@Composable
fun SelectorField(
    label: String,
    value: String?,
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth()) {
        OutlinedCard(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            shape = Radius.small,
            colors = CardDefaults.outlinedCardColors(containerColor = com.mobileshop.manager.ui.theme.LocalGlass.current.fill),
            border = BorderStroke(1.dp, if (error != null) scheme.error else scheme.outline)
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = if (error != null) scheme.error else scheme.onSurfaceVariant)
                Text(
                    value ?: placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (value == null) scheme.onSurfaceVariant else scheme.onSurface,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (error != null) {
            Text(error, style = MaterialTheme.typography.bodySmall, color = scheme.error, modifier = Modifier.padding(start = 16.dp, top = 4.dp))
        }
    }
}

@Composable
fun <T> ChipRow(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(label(option)) },
                shape = RoundedCornerShape(50),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = com.mobileshop.manager.ui.theme.LocalGlass.current.fill,
                    selectedContainerColor = scheme.primaryContainer,
                    selectedLabelColor = scheme.primary
                )
            )
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    enabled: Boolean = true,
    /** True for buttons that save or change records: they stay disabled in read-only mode. */
    writes: Boolean = false
) {
    Button(
        onClick = onClick,
        enabled = enabled && !busy && !(writes && LocalReadOnly.current),
        modifier = modifier.fillMaxWidth().height(52.dp),
        shape = Radius.medium
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
        } else {
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** True while the account does not allow changes (see [com.mobileshop.manager.data.WriteGate]). */
val LocalReadOnly = androidx.compose.runtime.compositionLocalOf { false }

/* ------------------------------------------------------------------ dialogs */

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Back") } }
    )
}

/** Searchable list in a dialog, for choosing an item from stock. */
@Composable
fun <T> PickerDialog(
    title: String,
    items: List<T>,
    primaryText: (T) -> String,
    secondaryText: (T) -> String,
    searchText: (T) -> String,
    onPick: (T) -> Unit,
    onDismiss: () -> Unit,
    emptyMessage: String = "Nothing to choose from"
) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(items, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) items else items.filter { searchText(it).lowercase().contains(q) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                SearchField(value = query, onValueChange = { query = it }, placeholder = "Search")
                Spacer(Modifier.height(8.dp))
                if (shown.isEmpty()) {
                    Text(emptyMessage, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 16.dp))
                } else {
                    LazyColumn(Modifier.heightIn(max = 340.dp)) {
                        items(shown) { item ->
                            Column(
                                Modifier.fillMaxWidth().clickable { onPick(item) }.padding(vertical = 10.dp)
                            ) {
                                Text(primaryText(item), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                Text(secondaryText(item), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun DateField(
    label: String,
    millis: Long,
    onChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null
) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    SelectorField(label = label, value = Fmt.date(millis), placeholder = "", onClick = { showPicker = true }, modifier = modifier, error = error)
    if (showPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = Dates.toPickerUtcMillis(millis))
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(Dates.fromPickerUtcMillis(it)) }
                    showPicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Cancel") } }
        ) {
            DatePicker(state = state)
        }
    }
}

/** Shows a message once (as a toast) and then tells the view model it was consumed. */
@Composable
fun MessageEffect(message: String?, onConsumed: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(message) {
        if (message != null) {
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            onConsumed()
        }
    }
}
