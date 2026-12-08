package com.mobileshop.manager.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.mobileshop.manager.data.ShopProfile
import com.mobileshop.manager.domain.Invoice
import com.mobileshop.manager.domain.ReportTable
import com.mobileshop.manager.util.Fmt
import java.io.ByteArrayOutputStream

/** Draws reports and invoices straight onto PDF pages (A4). Text that is too long for its cell is cut with "...". */
object PdfWriter {
    private const val MARGIN = 36f
    private val NAVY = Color.rgb(11, 18, 38)
    private val GOLD = Color.rgb(176, 138, 30)
    private val GREY = Color.rgb(110, 110, 110)

    private fun paint(size: Float, bold: Boolean = false, color: Int = Color.BLACK) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private fun fit(text: String, p: Paint, width: Float): String {
        if (p.measureText(text) <= width) return text
        var s = text
        while (s.isNotEmpty() && p.measureText("$s...") > width) s = s.dropLast(1)
        return "$s..."
    }

    private fun drawRight(c: Canvas, text: String, right: Float, y: Float, p: Paint, width: Float) {
        val t = fit(text, p, width)
        c.drawText(t, right - p.measureText(t), y, p)
    }

    private fun shopLines(shop: ShopProfile?): List<String> = listOfNotNull(
        shop?.owner?.takeIf { it.isNotBlank() },
        shop?.address?.takeIf { it.isNotBlank() },
        listOfNotNull(shop?.phone?.takeIf { it.isNotBlank() }?.let { "Tel $it" }, shop?.whatsapp?.takeIf { it.isNotBlank() }?.let { "WhatsApp $it" })
            .joinToString("   ").takeIf { it.isNotBlank() },
        shop?.ntn?.takeIf { it.isNotBlank() }?.let { "NTN $it" }
    )

    private fun finish(doc: PdfDocument): ByteArray {
        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }

    fun reportPdf(shop: ShopProfile?, heading: String, period: String, tables: List<ReportTable>): ByteArray {
        val doc = PdfDocument()
        var pageNo = 0
        val wide = tables.any { it.headers.size > 6 }
        val pw = if (wide) 842 else 595
        val ph = if (wide) 595 else 842
        var page: PdfDocument.Page? = null
        var c: Canvas? = null
        var y = 0f
        val title = paint(16f, true, NAVY)
        val body = paint(9f)
        val bold = paint(9f, true)
        val small = paint(8f, false, GREY)

        fun newPage() {
            page?.let { doc.finishPage(it) }
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pw, ph, pageNo).create())
            c = page!!.canvas
            y = MARGIN + 14f
            c!!.drawText(shop?.name?.ifBlank { null } ?: "Mobile Shop", MARGIN, y, title)
            y += 14f
            for (l in shopLines(shop)) { c!!.drawText(l, MARGIN, y, small); y += 10f }
            c!!.drawText("$heading  |  $period", MARGIN, y + 4f, paint(10f, true))
            y += 10f
            c!!.drawLine(MARGIN, y + 4f, pw - MARGIN, y + 4f, Paint().apply { color = GOLD; strokeWidth = 1.5f })
            y += 18f
        }

        fun footer() {
            c?.drawText("Page $pageNo  |  generated ${Fmt.dateTime(System.currentTimeMillis())}", MARGIN, ph - 18f, small)
        }

        newPage()
        for (t in tables) {
            if (y > ph - 90f) { footer(); newPage() }
            c!!.drawText(t.title, MARGIN, y, paint(11f, true, NAVY))
            y += 14f
            val cols = t.headers.size
            val width = pw - 2 * MARGIN
            // text columns get more room than number columns
            val weights = List(cols) { if (it in t.numericColumns) 1f else 1.8f }
            val sum = weights.sum()
            val widths = weights.map { it / sum * width }
            val xs = widths.runningFold(MARGIN) { a, w -> a + w }

            fun row(cells: List<String>, p: Paint, shade: Boolean) {
                if (y > ph - 40f) { footer(); newPage(); }
                if (shade) c!!.drawRect(MARGIN, y - 9f, pw - MARGIN, y + 3f, Paint().apply { color = Color.rgb(240, 240, 240) })
                cells.forEachIndexed { i, v ->
                    if (i in t.numericColumns) drawRight(c!!, v.toLongOrNull()?.let { n -> String.format(java.util.Locale.US, "%,d", n) } ?: v, xs[i + 1] - 3f, y, p, widths[i] - 6f)
                    else c!!.drawText(fit(v, p, widths[i] - 6f), xs[i] + 3f, y, p)
                }
                y += 13f
            }
            row(t.headers, bold, true)
            t.rows.forEachIndexed { i, r -> row(r, body, false) }
            t.total?.let { c!!.drawLine(MARGIN, y - 10f, pw - MARGIN, y - 10f, Paint().apply { color = Color.GRAY; strokeWidth = 0.7f }); row(it, bold, false) }
            y += 14f
        }
        footer()
        page?.let { doc.finishPage(it) }
        return finish(doc)
    }

    fun invoicePdf(shop: ShopProfile?, inv: Invoice, logo: Bitmap?): ByteArray {
        val doc = PdfDocument()
        val pw = 595
        val ph = 842
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pw, ph, 1).create())
        val c = page.canvas
        var y = MARGIN + 6f
        var textX = MARGIN
        if (logo != null) {
            val size = 56f
            val scale = size / maxOf(logo.width, logo.height)
            val w = logo.width * scale
            val h = logo.height * scale
            c.drawBitmap(Bitmap.createScaledBitmap(logo, w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1), true), MARGIN, y, null)
            textX = MARGIN + size + 12f
        }
        c.drawText(shop?.name?.ifBlank { null } ?: "Mobile Shop", textX, y + 16f, paint(20f, true, NAVY))
        var ly = y + 30f
        for (l in shopLines(shop)) { c.drawText(l, textX, ly, paint(9f, false, GREY)); ly += 11f }
        y = maxOf(ly, y + 66f)
        c.drawLine(MARGIN, y, pw - MARGIN, y, Paint().apply { color = GOLD; strokeWidth = 2f })
        y += 22f
        c.drawText(if (inv.cancelled) "INVOICE (CANCELLED)" else "INVOICE", MARGIN, y, paint(14f, true))
        drawRight(c, inv.number, pw - MARGIN, y, paint(11f, true), 200f)
        y += 16f
        c.drawText("Date: " + Fmt.date(inv.date), MARGIN, y, paint(10f))
        y += 14f
        c.drawText("Customer: " + inv.customerName + if (inv.customerPhone.isNotBlank()) "   (${inv.customerPhone})" else "", MARGIN, y, paint(10f))
        y += 20f

        val right = pw - MARGIN
        val xItem = MARGIN
        val xQty = 330f
        val xPrice = 430f
        val head = paint(9f, true, Color.WHITE)
        c.drawRect(MARGIN, y - 11f, right, y + 5f, Paint().apply { color = NAVY })
        c.drawText("Item", xItem + 4f, y, head)
        drawRight(c, "Qty", xQty + 30f, y, head, 40f)
        drawRight(c, "Price", xPrice + 40f, y, head, 70f)
        drawRight(c, "Amount", right - 4f, y, head, 80f)
        y += 17f
        val body = paint(10f)
        val tiny = paint(8f, false, GREY)
        for (l in inv.lines) {
            c.drawText(fit(l.item, body, xQty - xItem - 12f), xItem + 4f, y, body)
            drawRight(c, l.quantity.toString(), xQty + 30f, y, body, 40f)
            drawRight(c, Fmt.money(l.unitPrice), xPrice + 40f, y, body, 70f)
            drawRight(c, Fmt.money(l.total), right - 4f, y, body, 80f)
            y += 12f
            if (l.imei.isNotBlank()) { c.drawText("IMEI " + l.imei, xItem + 4f, y, tiny); y += 11f }
            y += 4f
            if (y > ph - 200f) break
        }
        c.drawLine(MARGIN, y, right, y, Paint().apply { color = Color.GRAY; strokeWidth = 0.7f })
        y += 18f
        val b = paint(11f, true)
        fun sum(label: String, value: String, p: Paint = paint(11f)) {
            c.drawText(label, 330f, y, p)
            drawRight(c, value, right - 4f, y, p, 120f)
            y += 16f
        }
        sum("Total", Fmt.money(inv.total), b)
        sum("Paid", Fmt.money(inv.paid))
        sum("Balance due on this invoice", Fmt.money(inv.due), b)
        inv.ledgerBalance?.let { sum("Total account balance", Fmt.money(it)) }
        y += 14f
        shop?.footer?.takeIf { it.isNotBlank() }?.let { f ->
            c.drawLine(MARGIN, y, right, y, Paint().apply { color = GOLD; strokeWidth = 1f })
            y += 14f
            // wrap the footer / terms at the page width
            val p = paint(9f, false, GREY)
            var line = ""
            for (w in f.replace("\n", " ").split(" ")) {
                val t = if (line.isEmpty()) w else "$line $w"
                if (p.measureText(t) > right - MARGIN) { c.drawText(line, MARGIN, y, p); y += 11f; line = w } else line = t
            }
            if (line.isNotEmpty()) c.drawText(line, MARGIN, y, p)
        }
        doc.finishPage(page)
        return finish(doc)
    }
}
