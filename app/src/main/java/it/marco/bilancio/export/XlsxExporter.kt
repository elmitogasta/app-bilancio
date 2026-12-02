package it.marco.bilancio.export

import it.marco.bilancio.data.Budget
import it.marco.bilancio.data.Category
import it.marco.bilancio.data.Expense
import it.marco.bilancio.logic.Fmt
import java.io.OutputStream
import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Scrive un file Excel (.xlsx) minimale, senza librerie esterne. */
object XlsxExporter {

    private sealed class Cell {
        data class Text(val v: String, val bold: Boolean = false) : Cell()
        data class Money(val cents: Long) : Cell()
        data class Day(val d: LocalDate) : Cell()
    }

    private class Sheet(val widths: List<Int>) {
        private val sb = StringBuilder()
        private var row = 0

        fun row(vararg cells: Cell) {
            row++
            sb.append("<row r=\"").append(row).append("\">")
            cells.forEachIndexed { i, cell ->
                val ref = "${'A' + i}$row"
                when (cell) {
                    is Cell.Text -> {
                        val style = if (cell.bold) " s=\"1\"" else ""
                        sb.append("<c r=\"").append(ref).append("\" t=\"inlineStr\"").append(style)
                            .append("><is><t xml:space=\"preserve\">").append(XlsxExporter.esc(cell.v)).append("</t></is></c>")
                    }
                    is Cell.Money -> sb.append("<c r=\"").append(ref).append("\" s=\"2\"><v>")
                        .append(BigDecimal.valueOf(cell.cents, 2).toPlainString()).append("</v></c>")
                    is Cell.Day -> sb.append("<c r=\"").append(ref).append("\" s=\"3\"><v>")
                        .append(ChronoUnit.DAYS.between(XlsxExporter.EXCEL_EPOCH, cell.d)).append("</v></c>")
                }
            }
            sb.append("</row>")
        }

        fun xml(): String {
            val cols = StringBuilder("<cols>")
            widths.forEachIndexed { i, w ->
                cols.append("<col min=\"").append(i + 1).append("\" max=\"").append(i + 1)
                    .append("\" width=\"").append(w).append("\" customWidth=\"1\"/>")
            }
            cols.append("</cols>")
            return XlsxExporter.XML_HEAD +
                "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
                cols + "<sheetData>" + sb + "</sheetData></worksheet>"
        }
    }

    private val EXCEL_EPOCH: LocalDate = LocalDate.of(1899, 12, 30)
    private const val XML_HEAD = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"

    private fun esc(s: String): String = s
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    fun write(out: OutputStream, budget: Budget, categories: List<Category>, expenses: List<Expense>) {
        val names = categories.associate { it.id to it.name }
        val spent = expenses.sumOf { it.amountCents }
        val totals = expenses.groupBy { it.categoryId }.mapValues { e -> e.value.sumOf { it.amountCents } }

        val summary = Sheet(listOf(32, 16))
        summary.row(Cell.Text("Bilancio famigliare", true))
        summary.row(Cell.Text("Periodo"), Cell.Text("${Fmt.date(budget.start)} – ${Fmt.date(budget.end)}"))
        summary.row(Cell.Text("Budget"), Cell.Money(budget.amountCents))
        summary.row(Cell.Text("Speso"), Cell.Money(spent))
        summary.row(Cell.Text("Residuo"), Cell.Money(budget.amountCents - spent))
        summary.row()
        summary.row(Cell.Text("Categoria", true), Cell.Text("Totale", true))
        for (cat in categories) {
            summary.row(Cell.Text(cat.name + if (cat.fixed) " (spesa fissa)" else ""), Cell.Money(totals[cat.id] ?: 0L))
        }

        val detail = Sheet(listOf(12, 28, 44, 14))
        detail.row(Cell.Text("Data", true), Cell.Text("Categoria", true), Cell.Text("Descrizione", true), Cell.Text("Importo", true))
        for (e in expenses.sortedWith(compareBy<Expense>({ it.date }, { it.id }))) {
            detail.row(Cell.Day(e.date), Cell.Text(names[e.categoryId] ?: "—"), Cell.Text(e.description), Cell.Money(e.amountCents))
        }

        val zip = ZipOutputStream(out)
        fun put(name: String, content: String) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(content.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }

        put(
            "[Content_Types].xml", XML_HEAD +
                "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
                "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
                "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
                "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
                "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
                "<Override PartName=\"/xl/worksheets/sheet2.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
                "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
                "</Types>"
        )
        put(
            "_rels/.rels", XML_HEAD +
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
                "</Relationships>"
        )
        put(
            "xl/workbook.xml", XML_HEAD +
                "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" " +
                "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">" +
                "<sheets><sheet name=\"Riepilogo\" sheetId=\"1\" r:id=\"rId1\"/>" +
                "<sheet name=\"Spese\" sheetId=\"2\" r:id=\"rId2\"/></sheets></workbook>"
        )
        put(
            "xl/_rels/workbook.xml.rels", XML_HEAD +
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>" +
                "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet2.xml\"/>" +
                "<Relationship Id=\"rId3\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>" +
                "</Relationships>"
        )
        put(
            "xl/styles.xml", XML_HEAD +
                "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
                "<numFmts count=\"1\"><numFmt numFmtId=\"164\" formatCode=\"#,##0.00 &quot;€&quot;\"/></numFmts>" +
                "<fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font>" +
                "<font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts>" +
                "<fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill></fills>" +
                "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>" +
                "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
                "<cellXfs count=\"4\">" +
                "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
                "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>" +
                "<xf numFmtId=\"164\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>" +
                "<xf numFmtId=\"14\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>" +
                "</cellXfs>" +
                "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>" +
                "</styleSheet>"
        )
        put("xl/worksheets/sheet1.xml", summary.xml())
        put("xl/worksheets/sheet2.xml", detail.xml())
        zip.finish()
        zip.flush()
    }
}
