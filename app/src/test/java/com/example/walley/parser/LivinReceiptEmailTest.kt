package com.example.walley.parser

import com.example.walley.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Susunan teks diambil dari notifikasi Gmail Livin' asli di HP (nomor referensi disamarkan). */
class LivinReceiptEmailTest {

    private val gmail = "com.google.android.gm"

    private fun receipt(subject: String) = """
        $subject
        Tanggal
        23 Des 2026
        Jam
        20:13:29 WIB
        Jumlah Transfer
        Rp 1.000,00
        No. Referensi
        1234567890123456789
        Keterangan
        -
        PT Bank Mandiri (Persero) Tbk. berizin dan diawasi oleh Otoritas Jasa Keuangan (OJK) dan Bank Indonesia (BI), serta merupakan peserta penjaminan Lembaga Penjamin Simpanan (LPS)
    """.trimIndent()

    @Test
    fun transferReceipt_isRecordedAsExpenseWithAmount() {
        val result = NotificationParserEngine.parseNotification(gmail, "Livin'", receipt("Transfer Berhasil"))

        assertNotNull(result)
        assertEquals(TransactionType.EXPENSE, result!!.type)
        assertEquals(1000.0, result.amount, 0.0)
        assertEquals("Transfer Keluar Bank Mandiri", result.merchant)
        assertEquals("Lainnya", result.suggestedCategoryName)
        assertEquals("Gmail • Bank Mandiri", result.sourceLabelOverride)
    }

    @Test
    fun incomingTransfer_isStillIncome() {
        val result = NotificationParserEngine.parseNotification(gmail, "Livin'", receipt("Transfer Masuk Berhasil"))
        assertEquals(TransactionType.INCOME, result!!.type)
    }

    @Test
    fun ambiguousReceivedWording_isLeftForReview() {
        assertNull(
            NotificationParserEngine.parseNotification(gmail, "Livin'", receipt("Transfer Berhasil Diterima"))
        )
    }

    @Test
    fun receiptWithoutAmount_isLeftForReview() {
        val text = "Transfer Berhasil\nHalo NASABAH"
        assertNull(NotificationParserEngine.parseNotification(gmail, "Livin'", text))
        assertNotNull(GmailBankTransferParser().detectUnparsedBankTransaction("Livin'", text))
    }
}
