package com.example.walley.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToLong

/** Satu transaksi dalam bentuk netral untuk diekspor (tidak bergantung pada Android). */
data class ExportRow(
    val timestamp: Long,
    val isIncome: Boolean,
    val categoryName: String,
    val merchant: String,
    val amount: Double,
    val isAutoParsed: Boolean,
    val sourceAppName: String?,
    val note: String?
)

/** Periode yang diekspor: satu bulan tertentu atau semua data. */
sealed class ExportPeriod {
    /** [month0] dimulai dari 0 (Januari = 0), sama seperti [Calendar.MONTH]. */
    data class Month(val year: Int, val month0: Int) : ExportPeriod()
    object All : ExportPeriod()
}

/**
 * Total satu kategori pengeluaran beserta porsinya dari total pengeluaran (0..1).
 * [percentLabel] dihitung dengan cara yang sama seperti Ringkasan di aplikasi supaya angkanya cocok.
 */
data class ExportCategoryTotal(val name: String, val amount: Double, val share: Double, val percentLabel: String = "")

/** Ringkasan angka untuk laporan PDF. */
data class ExportSummary(
    val totalExpense: Double,
    val totalIncome: Double,
    val transactionCount: Int,
    val categories: List<ExportCategoryTotal>
) {
    val net: Double get() = totalIncome - totalExpense
}

/**
 * Logika ekspor transaksi ke CSV dan bahan laporan PDF. Sengaja murni Kotlin supaya bisa dites
 * tanpa emulator; penulisan file dan gambar PDF ada di lapisan Android.
 */
object TransactionExport {

    private val IdLocale = Locale("id", "ID")

    val CSV_HEADER = listOf("Tanggal", "Jam", "Jenis", "Kategori", "Merchant/Deskripsi", "Nominal", "Sumber", "Catatan")

    private val MonthNames = listOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )

    /** Transaksi yang termasuk periode, urut dari yang paling lama. */
    fun filter(rows: List<ExportRow>, period: ExportPeriod, timeZone: TimeZone = TimeZone.getDefault()): List<ExportRow> {
        val inPeriod = when (period) {
            ExportPeriod.All -> rows
            is ExportPeriod.Month -> {
                val cal = Calendar.getInstance(timeZone)
                rows.filter { row ->
                    cal.timeInMillis = row.timestamp
                    cal.get(Calendar.YEAR) == period.year && cal.get(Calendar.MONTH) == period.month0
                }
            }
        }
        return inPeriod.sortedBy { it.timestamp }
    }

    /**
     * Isi file CSV (pemisah koma, baris baru CRLF). Nominal ditulis angka bulat tanpa titik ribuan
     * supaya bisa langsung dijumlah di Excel/Google Sheets. Baris harus sudah difilter dan diurutkan.
     */
    fun toCsv(rows: List<ExportRow>, timeZone: TimeZone = TimeZone.getDefault()): String {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { this.timeZone = timeZone }
        val time = SimpleDateFormat("HH:mm", Locale.US).apply { this.timeZone = timeZone }
        val sb = StringBuilder()
        sb.append(CSV_HEADER.joinToString(",") { escapeCsv(it) }).append("\r\n")
        rows.forEach { row ->
            val fields = listOf(
                date.format(row.timestamp),
                time.format(row.timestamp),
                if (row.isIncome) "Pemasukan" else "Pengeluaran",
                row.categoryName,
                row.merchant,
                row.amount.roundToLong().toString(),
                sourceLabel(row),
                row.note.orEmpty()
            )
            sb.append(fields.joinToString(",") { escapeCsv(it) }).append("\r\n")
        }
        return sb.toString()
    }

    /** Membungkus kolom dengan tanda kutip bila berisi koma, kutip, atau baris baru (RFC 4180). */
    fun escapeCsv(value: String): String {
        val needsQuote = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuote) "\"" + value.replace("\"", "\"\"") + "\"" else value
    }

    fun sourceLabel(row: ExportRow): String = when {
        !row.isAutoParsed -> "Manual"
        row.sourceAppName.isNullOrBlank() -> "Otomatis"
        else -> "Otomatis (${row.sourceAppName})"
    }

    /** Total pengeluaran, pemasukan, dan pengeluaran per kategori (terbesar dulu). */
    fun summarize(rows: List<ExportRow>): ExportSummary {
        val expenses = rows.filter { !it.isIncome }
        val totalExpense = expenses.sumOf { it.amount }
        val totalIncome = rows.filter { it.isIncome }.sumOf { it.amount }
        val sorted = expenses
            .groupBy { it.categoryName.ifBlank { "Lainnya" } }
            .map { (name, list) -> name to list.sumOf { it.amount } }
            .sortedByDescending { it.second }
        val labels = CategoryBreakdown.fromSorted(sorted).associate { it.name to it.percentLabel }
        val categories = sorted.map { (name, amount) ->
            ExportCategoryTotal(name, amount, if (totalExpense > 0.0) amount / totalExpense else 0.0, labels[name] ?: "0%")
        }
        return ExportSummary(totalExpense, totalIncome, rows.size, categories)
    }

    /** Label periode untuk judul laporan, misalnya "Desember 2026" atau "Semua data". */
    fun periodLabel(period: ExportPeriod): String = when (period) {
        ExportPeriod.All -> "Semua data"
        is ExportPeriod.Month -> "${MonthNames[period.month0]} ${period.year}"
    }

    /** Nama file yang disarankan, misalnya "walley-transaksi-2026-12.csv". */
    fun fileName(period: ExportPeriod, extension: String): String {
        val suffix = when (period) {
            ExportPeriod.All -> "semua"
            is ExportPeriod.Month -> "%04d-%02d".format(Locale.US, period.year, period.month0 + 1)
        }
        return "walley-transaksi-$suffix.$extension"
    }

    /** Kunci bulan "yyyy-MM" untuk mencari batas anggaran yang berlaku di bulan itu. */
    fun monthKey(period: ExportPeriod.Month): String =
        "%04d-%02d".format(Locale.US, period.year, period.month0 + 1)

    /** Tanggal lengkap berbahasa Indonesia untuk laporan, misalnya "19 Desember 2026, 17.05". */
    fun longDateTime(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String =
        SimpleDateFormat("d MMMM yyyy, HH.mm", IdLocale).apply { this.timeZone = timeZone }.format(millis)

    /** Tanggal pendek untuk tabel laporan, misalnya "19 Des". */
    fun shortDate(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String =
        SimpleDateFormat("d MMM", IdLocale).apply { this.timeZone = timeZone }.format(millis)
}
