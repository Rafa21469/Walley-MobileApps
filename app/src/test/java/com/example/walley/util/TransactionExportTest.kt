package com.example.walley.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class TransactionExportTest {

    private val tz = TimeZone.getTimeZone("Asia/Jakarta")

    private fun millis(year: Int, month0: Int, day: Int, hour: Int = 12, minute: Int = 0): Long =
        Calendar.getInstance(tz).apply {
            clear()
            set(year, month0, day, hour, minute)
        }.timeInMillis

    private fun row(
        ts: Long,
        amount: Double,
        merchant: String = "Warkop",
        category: String = "Makan & Minum",
        income: Boolean = false,
        auto: Boolean = false,
        source: String? = null,
        note: String? = null
    ) = ExportRow(ts, income, category, merchant, amount, auto, source, note)

    @Test
    fun filterMonth_keepsOnlyThatMonth_sortedOldestFirst() {
        val rows = listOf(
            row(millis(2026, 11, 19), 35000.0, "C"),
            row(millis(2026, 10, 30), 10000.0, "November"),
            row(millis(2026, 11, 2), 18000.0, "A"),
            row(millis(2027, 0, 1), 5000.0, "Januari")
        )
        val result = TransactionExport.filter(rows, ExportPeriod.Month(2026, 11), tz)
        assertEquals(listOf("A", "C"), result.map { it.merchant })
    }

    @Test
    fun filterAll_keepsEverything() {
        val rows = listOf(row(millis(2026, 11, 2), 1.0), row(millis(2025, 0, 2), 2.0))
        assertEquals(2, TransactionExport.filter(rows, ExportPeriod.All, tz).size)
    }

    @Test
    fun csv_hasHeaderAndPlainNumbers() {
        val csv = TransactionExport.toCsv(listOf(row(millis(2026, 11, 2, 7, 5), 18000.0)), tz)
        val lines = csv.split("\r\n")
        assertEquals("Tanggal,Jam,Jenis,Kategori,Merchant/Deskripsi,Nominal,Sumber,Catatan", lines[0])
        assertEquals("2026-12-02,07:05,Pengeluaran,Makan & Minum,Warkop,18000,Manual,", lines[1])
    }

    @Test
    fun csv_quotesCommasQuotesAndNewlines() {
        val csv = TransactionExport.toCsv(
            listOf(row(millis(2026, 11, 2), 50000.0, merchant = "Toko \"Maju\", Jaya", note = "baris1\nbaris2")),
            tz
        )
        assertTrue(csv.contains("\"Toko \"\"Maju\"\", Jaya\""))
        assertTrue(csv.contains("\"baris1\nbaris2\""))
    }

    @Test
    fun csv_incomeAndAutoSourceLabels() {
        val csv = TransactionExport.toCsv(
            listOf(row(millis(2026, 11, 1), 2000000.0, "Gaji", "Pemasukan", income = true, auto = true, source = "BCA")),
            tz
        )
        assertTrue(csv.contains(",Pemasukan,Pemasukan,Gaji,2000000,Otomatis (BCA),"))
    }

    @Test
    fun csv_roundsDecimalAmounts() {
        val csv = TransactionExport.toCsv(listOf(row(millis(2026, 11, 2), 18500.6)), tz)
        assertTrue(csv.contains(",18501,"))
    }

    @Test
    fun summarize_totalsAndCategoryShares() {
        val rows = listOf(
            row(millis(2026, 11, 1), 2000000.0, category = "Pemasukan", income = true),
            row(millis(2026, 11, 2), 300000.0, category = "Belanja"),
            row(millis(2026, 11, 3), 100000.0, category = "Transport"),
            row(millis(2026, 11, 4), 100000.0, category = "Belanja")
        )
        val s = TransactionExport.summarize(rows)
        assertEquals(500000.0, s.totalExpense, 0.0)
        assertEquals(2000000.0, s.totalIncome, 0.0)
        assertEquals(1500000.0, s.net, 0.0)
        assertEquals(4, s.transactionCount)
        assertEquals("Belanja", s.categories[0].name)
        assertEquals(0.8, s.categories[0].share, 1e-9)
        assertEquals(0.2, s.categories[1].share, 1e-9)
    }

    @Test
    fun summarize_noExpenses_zeroShares() {
        val s = TransactionExport.summarize(listOf(row(millis(2026, 11, 1), 1000.0, income = true)))
        assertEquals(0.0, s.totalExpense, 0.0)
        assertTrue(s.categories.isEmpty())
    }

    @Test
    fun fileNameAndLabel() {
        assertEquals("walley-transaksi-2026-12.csv", TransactionExport.fileName(ExportPeriod.Month(2026, 11), "csv"))
        assertEquals("walley-transaksi-semua.pdf", TransactionExport.fileName(ExportPeriod.All, "pdf"))
        assertEquals("Desember 2026", TransactionExport.periodLabel(ExportPeriod.Month(2026, 11)))
        assertEquals("2026-12", TransactionExport.monthKey(ExportPeriod.Month(2026, 11)))
    }

    @Test
    fun summarize_percentLabels_matchAppRounding() {
        // Data Desember di emulator: aplikasi menampilkan Hiburan 43% dan Transport 8%.
        val d = millis(2026, 11, 5)
        val rows = listOf(
            row(d, 350000.0, category = "Hiburan"),
            row(d, 205000.0, category = "Belanja"),
            row(d, 100000.0, category = "Makan & Minum"),
            row(d, 100000.0, category = "Lainnya"),
            row(d, 60000.0, category = "Transport")
        )
        val s = TransactionExport.summarize(rows)
        val labels = s.categories.associate { it.name to it.percentLabel }
        val app = CategoryBreakdown.fromSorted(s.categories.map { it.name to it.amount }).associate { it.name to it.percentLabel }
        assertEquals(app, labels)
        assertEquals("43%", labels["Hiburan"])
        assertEquals("8%", labels["Transport"])
    }
}
