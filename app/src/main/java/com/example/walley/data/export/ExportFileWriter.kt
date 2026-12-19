package com.example.walley.data.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.walley.util.ExportPeriod
import com.example.walley.util.ExportRow
import com.example.walley.util.ExportSummary
import com.example.walley.util.TransactionExport
import java.io.OutputStream
import java.text.NumberFormat
import java.util.Locale

/**
 * Menulis hasil ekspor ke file yang dipilih pengguna lewat jendela "Simpan ke..." Android
 * (Storage Access Framework), jadi Walley tidak butuh izin penyimpanan.
 */
object ExportFileWriter {

    /** Menulis CSV berawalan BOM UTF-8 supaya Excel membaca huruf dan simbol dengan benar. */
    fun writeCsv(context: Context, uri: Uri, csv: String) {
        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
            out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
            out.write(csv.toByteArray(Charsets.UTF_8))
        } ?: error("File tujuan tidak bisa dibuka")
    }

    fun writePdf(
        context: Context,
        uri: Uri,
        period: ExportPeriod,
        rows: List<ExportRow>,
        summary: ExportSummary,
        monthlyLimit: Double?,
        generatedAt: Long
    ) {
        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
            PdfReport(period, rows, summary, monthlyLimit, generatedAt).writeTo(out)
        } ?: error("File tujuan tidak bisa dibuka")
    }
}

/** Laporan PDF A4 (595 x 842 point) yang digambar dengan [PdfDocument] bawaan Android. */
private class PdfReport(
    private val period: ExportPeriod,
    private val rows: List<ExportRow>,
    private val summary: ExportSummary,
    private val monthlyLimit: Double?,
    private val generatedAt: Long
) {
    private val pageWidth = 595
    private val pageHeight = 842
    private val margin = 40f
    private val contentRight = pageWidth - margin
    private val bottomLimit = pageHeight - 56f

    private val navy = Color.rgb(9, 23, 49)
    private val cyan = Color.rgb(0, 150, 170)
    private val ink = Color.rgb(15, 23, 42)
    private val muted = Color.rgb(100, 116, 139)
    private val line = Color.rgb(226, 232, 240)
    private val stripe = Color.rgb(248, 250, 252)
    private val red = Color.rgb(220, 38, 38)

    private val rupiahFormat = NumberFormat.getCurrencyInstance(Locale("id", "ID"))

    private val doc = PdfDocument()
    private var page: PdfDocument.Page? = null
    private var pageNumber = 0
    private var y = 0f

    private fun paint(size: Float, color: Int = ink, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
            textAlign = align
        }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }

    private fun rupiah(value: Double): String =
        rupiahFormat.format(value).replace(",00", "").replace("Rp", "Rp ").replace("Rp  ", "Rp ")

    private val canvas get() = page!!.canvas

    fun writeTo(out: OutputStream) {
        startPage(first = true)
        drawSummary()
        drawCategories()
        drawTransactions()
        finishPage()
        doc.writeTo(out)
        doc.close()
    }

    private fun startPage(first: Boolean) {
        pageNumber++
        page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        if (first) {
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 104f, fill(navy))
            canvas.drawText("Laporan Keuangan Walley", margin, 46f, paint(20f, Color.WHITE, bold = true))
            canvas.drawText(TransactionExport.periodLabel(period), margin, 70f, paint(12f, Color.rgb(203, 213, 225)))
            canvas.drawText(
                "Dibuat ${TransactionExport.longDateTime(generatedAt)}",
                contentRight, 70f, paint(9f, Color.rgb(148, 163, 184), align = Paint.Align.RIGHT)
            )
            canvas.drawRect(margin, 86f, margin + 48f, 89f, fill(cyan))
            y = 136f
        } else {
            canvas.drawText("Laporan Keuangan Walley", margin, 36f, paint(10f, muted, bold = true))
            canvas.drawText(TransactionExport.periodLabel(period), contentRight, 36f, paint(10f, muted, align = Paint.Align.RIGHT))
            canvas.drawLine(margin, 44f, contentRight, 44f, fill(line))
            y = 68f
        }
    }

    private fun finishPage() {
        val p = page ?: return
        p.canvas.drawText("Walley", margin, pageHeight - 28f, paint(8f, muted, bold = true))
        p.canvas.drawText("Halaman $pageNumber", contentRight, pageHeight - 28f, paint(8f, muted, align = Paint.Align.RIGHT))
        doc.finishPage(p)
        page = null
    }

    /** Pindah ke halaman baru bila sisa ruang kurang dari [needed]. */
    private fun ensureSpace(needed: Float): Boolean {
        if (y + needed <= bottomLimit) return false
        finishPage()
        startPage(first = false)
        return true
    }

    private fun sectionTitle(text: String) {
        ensureSpace(40f)
        canvas.drawText(text, margin, y, paint(13f, ink, bold = true))
        y += 14f
    }

    private fun drawSummary() {
        sectionTitle("Ringkasan")
        val gap = 10f
        val boxWidth = (contentRight - margin - gap * 2) / 3
        val items = listOf(
            Triple("Total pengeluaran", rupiah(summary.totalExpense), ink),
            Triple("Total pemasukan", rupiah(summary.totalIncome), cyan),
            Triple("Selisih", (if (summary.net < 0) "-" else "+") + rupiah(kotlin.math.abs(summary.net)), if (summary.net < 0) red else ink)
        )
        items.forEachIndexed { i, (label, value, color) ->
            val left = margin + i * (boxWidth + gap)
            val rect = RectF(left, y, left + boxWidth, y + 58f)
            canvas.drawRoundRect(rect, 8f, 8f, fill(stripe))
            canvas.drawRoundRect(rect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = line; style = Paint.Style.STROKE; strokeWidth = 1f })
            canvas.drawText(label, left + 12f, y + 22f, paint(9f, muted))
            canvas.drawText(value, left + 12f, y + 43f, paint(13f, color, bold = true))
        }
        y += 74f
        canvas.drawText("${summary.transactionCount} transaksi tercatat", margin, y, paint(9f, muted))
        y += 16f

        if (period is ExportPeriod.Month && monthlyLimit != null && monthlyLimit > 0.0) {
            val used = summary.totalExpense / monthlyLimit
            val remaining = monthlyLimit - summary.totalExpense
            val status = if (remaining >= 0) "sisa ${rupiah(remaining)}" else "lewat ${rupiah(-remaining)}"
            canvas.drawText(
                "Anggaran bulanan ${rupiah(monthlyLimit)}: terpakai ${(used * 100).toInt()}%, $status",
                margin, y, paint(10f, ink)
            )
            y += 10f
            val barRight = contentRight
            canvas.drawRoundRect(RectF(margin, y, barRight, y + 6f), 3f, 3f, fill(line))
            val fillRight = margin + (barRight - margin) * used.coerceIn(0.0, 1.0).toFloat()
            canvas.drawRoundRect(RectF(margin, y, fillRight, y + 6f), 3f, 3f, fill(if (remaining >= 0) cyan else red))
            y += 22f
        }
        y += 12f
    }

    private fun drawCategories() {
        sectionTitle("Pengeluaran per kategori")
        if (summary.categories.isEmpty()) {
            canvas.drawText("Belum ada pengeluaran pada periode ini.", margin, y + 10f, paint(10f, muted))
            y += 34f
            return
        }
        y += 4f
        val barLeft = margin + 150f
        val barRight = contentRight - 130f
        summary.categories.forEach { cat ->
            ensureSpace(24f)
            canvas.drawText(ellipsize(cat.name, paint(10f), 140f), margin, y + 10f, paint(10f, ink))
            canvas.drawRoundRect(RectF(barLeft, y + 4f, barRight, y + 10f), 3f, 3f, fill(line))
            canvas.drawRoundRect(
                RectF(barLeft, y + 4f, barLeft + (barRight - barLeft) * cat.share.toFloat(), y + 10f),
                3f, 3f, fill(cyan)
            )
            canvas.drawText(rupiah(cat.amount), contentRight - 40f, y + 10f, paint(10f, ink, bold = true, align = Paint.Align.RIGHT))
            canvas.drawText("${(cat.share * 100).toInt()}%", contentRight, y + 10f, paint(9f, muted, align = Paint.Align.RIGHT))
            y += 22f
        }
        y += 16f
    }

    private val colDate = margin + 8f
    private val colMerchant = margin + 58f
    private val colCategory = margin + 268f
    private val colType = margin + 378f

    private fun tableHeader() {
        canvas.drawRect(margin, y, contentRight, y + 22f, fill(navy))
        val p = paint(9f, Color.WHITE, bold = true)
        canvas.drawText("Tanggal", colDate, y + 15f, p)
        canvas.drawText("Merchant / Deskripsi", colMerchant, y + 15f, p)
        canvas.drawText("Kategori", colCategory, y + 15f, p)
        canvas.drawText("Jenis", colType, y + 15f, p)
        canvas.drawText("Nominal", contentRight - 8f, y + 15f, paint(9f, Color.WHITE, bold = true, align = Paint.Align.RIGHT))
        y += 22f
    }

    private fun drawTransactions() {
        sectionTitle("Daftar transaksi")
        if (rows.isEmpty()) {
            canvas.drawText("Tidak ada transaksi pada periode ini.", margin, y + 10f, paint(10f, muted))
            y += 30f
            return
        }
        y += 4f
        ensureSpace(44f)
        tableHeader()
        val rowHeight = 20f
        val body = paint(9f, ink)
        rows.forEachIndexed { index, row ->
            if (ensureSpace(rowHeight)) tableHeader()
            if (index % 2 == 1) canvas.drawRect(margin, y, contentRight, y + rowHeight, fill(stripe))
            val baseline = y + 13.5f
            canvas.drawText(TransactionExport.shortDate(row.timestamp), colDate, baseline, body)
            canvas.drawText(ellipsize(row.merchant, body, colCategory - colMerchant - 8f), colMerchant, baseline, body)
            canvas.drawText(ellipsize(row.categoryName, body, colType - colCategory - 8f), colCategory, baseline, body)
            canvas.drawText(if (row.isIncome) "Masuk" else "Keluar", colType, baseline, paint(9f, if (row.isIncome) cyan else muted))
            val amount = (if (row.isIncome) "+" else "-") + rupiah(row.amount)
            canvas.drawText(amount, contentRight - 8f, baseline, paint(9f, if (row.isIncome) cyan else ink, bold = true, align = Paint.Align.RIGHT))
            canvas.drawLine(margin, y + rowHeight, contentRight, y + rowHeight, fill(line))
            y += rowHeight
        }
    }

    /** Memotong teks yang terlalu panjang dan menambahkan "..." agar tidak menimpa kolom lain. */
    private fun ellipsize(text: String, p: Paint, maxWidth: Float): String {
        if (p.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 0 && p.measureText(text, 0, end) + p.measureText("...") > maxWidth) end--
        return text.substring(0, end).trimEnd() + "..."
    }
}
