package com.mobileshop.manager.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.mobileshop.manager.data.ShopRepository
import com.mobileshop.manager.domain.DateRange
import com.mobileshop.manager.domain.PeriodMath
import com.mobileshop.manager.domain.ReportBuilder
import com.mobileshop.manager.domain.ReportKind
import com.mobileshop.manager.domain.ReportPeriod
import com.mobileshop.manager.pdf.PdfWriter
import com.mobileshop.manager.ui.components.AppTextField
import com.mobileshop.manager.ui.components.AppTopBar
import com.mobileshop.manager.ui.components.ChipRow
import com.mobileshop.manager.ui.components.MessageEffect
import com.mobileshop.manager.ui.components.SectionTitle
import com.mobileshop.manager.util.XlsxWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class Preset(val label: String) { TODAY("Today"), WEEK("This week"), MONTH("This month"), LAST_MONTH("Last month"), YEAR("This year"), ALL("All dates"), CUSTOM("Custom") }

private val dayFmt get() = SimpleDateFormat("dd-MM-yyyy", Locale.ENGLISH).apply { isLenient = false }

private fun rangeOf(p: Preset, from: String, to: String): DateRange? {
    val now = System.currentTimeMillis()
    return when (p) {
        Preset.TODAY -> PeriodMath.rangeFor(ReportPeriod.DAY, now)
        Preset.WEEK -> PeriodMath.rangeFor(ReportPeriod.WEEK, now)
        Preset.MONTH -> PeriodMath.rangeFor(ReportPeriod.MONTH, now)
        Preset.LAST_MONTH -> PeriodMath.rangeFor(ReportPeriod.MONTH, PeriodMath.shift(ReportPeriod.MONTH, now, -1))
        Preset.YEAR -> {
            val cal = java.util.Calendar.getInstance()
            cal.set(cal.get(java.util.Calendar.YEAR), 0, 1, 0, 0, 0); cal.set(java.util.Calendar.MILLISECOND, 0)
            val start = cal.timeInMillis
            cal.add(java.util.Calendar.YEAR, 1)
            DateRange(start, cal.timeInMillis)
        }
        Preset.ALL -> DateRange(Long.MIN_VALUE, Long.MAX_VALUE)
        Preset.CUSTOM -> try {
            val a = dayFmt.parse(from.trim())
            val b = dayFmt.parse(to.trim())
            if (a == null || b == null || b.before(a)) null
            else DateRange(a.time, b.time + 24L * 3600_000L) // end day included
        } catch (e: Exception) {
            null
        }
    }
}

@Composable
fun ExportScreen(repo: ShopRepository, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var kind by rememberSaveable { mutableStateOf(ReportKind.MONTHLY_SALES) }
    var preset by rememberSaveable { mutableStateOf(Preset.MONTH) }
    var from by rememberSaveable { mutableStateOf("") }
    var to by rememberSaveable { mutableStateOf("") }
    var busy by rememberSaveable { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    MessageEffect(message) { message = null }

    fun export(pdf: Boolean) {
        val range = if (kind.usesRange || kind == ReportKind.BUSINESS) rangeOf(preset, from, to) else DateRange(Long.MIN_VALUE, Long.MAX_VALUE)
        if (range == null) { message = "Enter the dates as dd-mm-yyyy, with the start before the end"; return }
        busy = true
        scope.launch {
            val uri = try {
                withContext(Dispatchers.IO) {
                    val data = repo.reportData()
                    val shop = repo.shopProfileNow()
                    val tables = ReportBuilder.build(kind, range, data)
                    val period = if (kind.usesRange) ReportBuilder.periodLabel(range) else "As on " + com.mobileshop.manager.util.Fmt.date(System.currentTimeMillis())
                    val heading = kind.label
                    val dir = File(context.cacheDir, "exports").also { it.mkdirs() }
                    dir.listFiles()?.forEach { it.delete() }
                    val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                    val file = File(dir, "${kind.name.lowercase()}-$stamp." + if (pdf) "pdf" else "xlsx")
                    val bytes = if (pdf) PdfWriter.reportPdf(shop, heading, period, tables) else XlsxWriter.write(tables, (shop?.name?.ifBlank { null } ?: "Mobile Shop") + " - " + heading + " - " + period)
                    file.writeBytes(bytes)
                    FileProvider.getUriForFile(context, context.packageName + ".files", file)
                }
            } catch (e: Exception) {
                null
            }
            busy = false
            if (uri == null) message = "Could not create the file" else shareExport(context, uri, pdf)
        }
    }

    Column(Modifier.fillMaxSize()) {
        AppTopBar("Export reports", onBack = onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Report")
            ReportKind.values().toList().chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    pair.forEach { k ->
                        OutlinedButton(
                            onClick = { kind = k }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(if (kind == k) 2.dp else 1.dp, if (kind == k) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                        ) { Text(k.label, style = MaterialTheme.typography.labelMedium) }
                    }
                    if (pair.size == 1) androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                }
            }
            if (kind.usesRange) {
                SectionTitle("Dates")
                ChipRow(Preset.values().toList(), preset, { it.label }, { preset = it })
                if (preset == Preset.CUSTOM) {
                    AppTextField(from, { from = it }, "From (dd-mm-yyyy)")
                    AppTextField(to, { to = it }, "To (dd-mm-yyyy)")
                }
            } else {
                Text("This report shows the position as of today, so no dates are needed.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            com.mobileshop.manager.ui.components.PrimaryButton("Create PDF and share", busy = busy, onClick = { export(true) })
            OutlinedButton(
                onClick = { export(false) }, enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)
            ) { Text("Create Excel file and share") }
            Text(
                "Shop name and contact details from Settings are printed at the top of every report.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun shareExport(context: Context, uri: Uri, pdf: Boolean) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = if (pdf) "application/pdf" else "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Send report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
