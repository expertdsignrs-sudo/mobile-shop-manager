package com.mobileshop.manager.util

import com.mobileshop.manager.domain.ReportTable
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Writes tables as a real .xlsx file (a zip of small XML files), one sheet per table. No library needed. */
object XlsxWriter {
    private fun esc(s: String) = buildString {
        for (c in s) when {
            c == '&' -> append("&amp;"); c == '<' -> append("&lt;"); c == '>' -> append("&gt;"); c == '"' -> append("&quot;")
            c.code < 32 && c != '\n' && c != '\t' -> {}
            else -> append(c)
        }
    }

    private fun col(i: Int): String {
        var n = i
        val sb = StringBuilder()
        do { sb.insert(0, 'A' + n % 26); n = n / 26 - 1 } while (n >= 0)
        return sb.toString()
    }

    private fun sheetName(t: String, used: MutableSet<String>): String {
        var base = t.replace(Regex("[\\\\/?*\\[\\]:]"), " ").trim().take(28).ifEmpty { "Sheet" }
        var name = base
        var i = 2
        while (!used.add(name.lowercase())) name = base.take(25) + " " + i++
        return name
    }

    fun write(tables: List<ReportTable>, heading: String): ByteArray {
        val list = tables.ifEmpty { listOf(ReportTable("Report", listOf("Info"), listOf(listOf("No data")))) }
        val names = mutableSetOf<String>()
        val sheetNames = list.map { sheetName(it.title, names) }
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            fun put(path: String, body: String) { z.putNextEntry(ZipEntry(path)); z.write(body.toByteArray(Charsets.UTF_8)); z.closeEntry() }
            put("[Content_Types].xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/><Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
                list.indices.joinToString("") { "<Override PartName=\"/xl/worksheets/sheet${it + 1}.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" } + "</Types>")
            put("_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>")
            put("xl/workbook.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets>" +
                sheetNames.mapIndexed { i, n -> "<sheet name=\"${esc(n)}\" sheetId=\"${i + 1}\" r:id=\"rId${i + 1}\"/>" }.joinToString("") + "</sheets></workbook>")
            put("xl/_rels/workbook.xml.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                list.indices.joinToString("") { "<Relationship Id=\"rId${it + 1}\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet${it + 1}.xml\"/>" } +
                "<Relationship Id=\"rId${list.size + 1}\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/></Relationships>")
            // style 0 normal, 1 bold
            put("xl/styles.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font><font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts><fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill></fills><borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs><cellXfs count=\"2\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/><xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/></cellXfs></styleSheet>")
            list.forEachIndexed { i, t ->
                val sb = StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>")
                var r = 1
                fun textCell(c: Int, v: String, style: Int) = "<c r=\"${col(c)}$r\" t=\"inlineStr\" s=\"$style\"><is><t xml:space=\"preserve\">${esc(v)}</t></is></c>"
                sb.append("<row r=\"$r\">").append(textCell(0, heading, 1)).append("</row>"); r++
                sb.append("<row r=\"$r\">").append(textCell(0, t.title, 1)).append("</row>"); r++
                r++
                sb.append("<row r=\"$r\">"); t.headers.forEachIndexed { c, h -> sb.append(textCell(c, h, 1)) }; sb.append("</row>"); r++
                fun dataRow(cells: List<String>, style: Int) {
                    sb.append("<row r=\"$r\">")
                    cells.forEachIndexed { c, v ->
                        val n = if (c in t.numericColumns) v.toLongOrNull() else null
                        if (n != null) sb.append("<c r=\"${col(c)}$r\" s=\"$style\"><v>$n</v></c>") else sb.append(textCell(c, v, style))
                    }
                    sb.append("</row>"); r++
                }
                t.rows.forEach { dataRow(it, 0) }
                t.total?.let { dataRow(it, 1) }
                sb.append("</sheetData></worksheet>")
                put("xl/worksheets/sheet${i + 1}.xml", sb.toString())
            }
        }
        return out.toByteArray()
    }
}
