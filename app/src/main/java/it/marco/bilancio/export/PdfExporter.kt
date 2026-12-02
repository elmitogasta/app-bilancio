package it.marco.bilancio.export

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import it.marco.bilancio.data.Budget
import it.marco.bilancio.data.Category
import it.marco.bilancio.data.Expense
import it.marco.bilancio.logic.Fmt
import java.io.OutputStream

object PdfExporter {
    private const val W = 595 // A4 in punti
    private const val H = 842
    private const val M = 40f

    fun write(out: OutputStream, budget: Budget, categories: List<Category>, expenses: List<Expense>) {
        val doc = PdfDocument()
        val titlePaint = Paint().apply { textSize = 18f; isFakeBoldText = true; isAntiAlias = true }
        val boldPaint = Paint().apply { textSize = 11f; isFakeBoldText = true; isAntiAlias = true }
        val textPaint = Paint().apply { textSize = 10f; isAntiAlias = true }
        val smallPaint = Paint().apply { textSize = 8f; isAntiAlias = true; color = Color.GRAY }
        val linePaint = Paint().apply { strokeWidth = 0.5f; color = Color.GRAY }

        var pageNo = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = 0f

        fun newPage() {
            page?.let { doc.finishPage(it) }
            pageNo++
            val p = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
            page = p
            canvas = p.canvas
            y = M
            p.canvas.drawText("Pagina $pageNo", W - M - 40f, H - 20f, smallPaint)
        }

        fun ensure(space: Float) {
            if (y + space > H - M) newPage()
        }

        fun right(text: String, x: Float, p: Paint) {
            canvas!!.drawText(text, x - p.measureText(text), y, p)
        }

        fun fit(text: String, maxW: Float, p: Paint): String {
            if (p.measureText(text) <= maxW) return text
            val n = p.breakText(text, true, maxW - p.measureText("…"), null)
            return text.take(n) + "…"
        }

        fun hLine() {
            canvas!!.drawLine(M, y, W - M, y, linePaint)
        }

        val spent = expenses.sumOf { it.amountCents }
        val names = categories.associate { it.id to it.name }

        newPage()
        y += 18f
        canvas!!.drawText("Bilancio famigliare", M, y, titlePaint)
        y += 20f
        canvas!!.drawText("Periodo: ${Fmt.date(budget.start)} – ${Fmt.date(budget.end)}", M, y, textPaint)

        y += 22f
        canvas!!.drawText("Budget", M, y, boldPaint); right(Fmt.money(budget.amountCents), M + 220f, textPaint)
        y += 15f
        canvas!!.drawText("Speso", M, y, boldPaint); right(Fmt.money(spent), M + 220f, textPaint)
        y += 15f
        canvas!!.drawText("Residuo", M, y, boldPaint); right(Fmt.money(budget.amountCents - spent), M + 220f, textPaint)

        // Totali per categoria
        y += 28f
        canvas!!.drawText("Totali per categoria", M, y, boldPaint)
        y += 6f
        hLine()
        val totals = expenses.groupBy { it.categoryId }.mapValues { e -> e.value.sumOf { it.amountCents } }
        for (cat in categories) {
            ensure(16f)
            y += 15f
            val t = totals[cat.id] ?: 0L
            canvas!!.drawText(cat.name + if (cat.fixed) " (spesa fissa)" else "", M, y, textPaint)
            right(Fmt.money(t), W - M, textPaint)
        }
        // Spese di categorie eliminate (caso raro)
        val orphan = totals.filterKeys { it !in names }.values.sum()
        if (orphan > 0L) {
            ensure(16f)
            y += 15f
            canvas!!.drawText("Senza categoria", M, y, textPaint)
            right(Fmt.money(orphan), W - M, textPaint)
        }

        // Dettaglio spese
        val colCat = M + 70f
        val colDesc = M + 205f
        val descWidth = (W - M - 75f) - colDesc
        ensure(60f)
        y += 30f
        canvas!!.drawText("Dettaglio spese (${expenses.size})", M, y, boldPaint)
        y += 16f
        canvas!!.drawText("Data", M, y, boldPaint)
        canvas!!.drawText("Categoria", colCat, y, boldPaint)
        canvas!!.drawText("Descrizione", colDesc, y, boldPaint)
        right("Importo", W - M, boldPaint)
        y += 5f
        hLine()
        val sorted = expenses.sortedWith(compareBy<Expense>({ it.date }, { it.id }))
        for (e in sorted) {
            ensure(16f)
            y += 14f
            canvas!!.drawText(Fmt.date(e.date), M, y, textPaint)
            canvas!!.drawText(fit(names[e.categoryId] ?: "—", colDesc - colCat - 8f, textPaint), colCat, y, textPaint)
            canvas!!.drawText(fit(e.description, descWidth, textPaint), colDesc, y, textPaint)
            right(Fmt.money(e.amountCents), W - M, textPaint)
        }
        if (sorted.isEmpty()) {
            y += 14f
            canvas!!.drawText("Nessuna spesa nel periodo.", M, y, textPaint)
        }

        page?.let { doc.finishPage(it) }
        doc.writeTo(out)
        doc.close()
    }
}
