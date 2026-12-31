package com.example.walley.util

import com.example.walley.data.local.entity.TransactionEntity
import com.example.walley.parser.NotificationParserEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Satu transfer yang dikabarkan aplikasi bank lewat dua notifikasi dengan kalimat berbeda. */
class SameBankTwinTest {

    private val base = 1_798_616_640_000L
    private val generic = "Transfer Masuk Livin' by Mandiri"
    private val named = "Transfer dari BUDI SANTOSO"

    private fun tx(
        merchant: String,
        amount: Double = 7000.0,
        type: String = "INCOME",
        source: String = "Livin' by Mandiri",
        time: Long = base,
        auto: Boolean = true
    ) = TransactionEntity(
        id = "a", merchant = merchant, amount = amount, type = type, categoryId = "1", categoryName = "Pemasukan",
        timestamp = time, dayGroup = "Hari ini", isAutoParsed = auto, needsReview = false, sourceAppName = source
    )

    private fun twin(saved: TransactionEntity, new: TransactionEntity) =
        NotificationDedup.findSameBankTwin(listOf(saved), new)

    @Test
    fun genericAndNamedNotification_ofSameTransfer_areTwins_inAnyOrder() {
        assertEquals("a", twin(tx(generic), tx(named, time = base + 3_000))?.id)
        assertEquals("a", twin(tx(named), tx(generic, time = base + 3_000))?.id)
    }

    @Test
    fun bankAppAndGmailLabel_areTheSameBank() {
        assertEquals("a", twin(tx(generic), tx(named, source = "Gmail • Bank Mandiri", time = base + 20_000))?.id)
    }

    @Test
    fun differentTransactions_areNotTwins() {
        assertNull(twin(tx(named), tx("Transfer dari ANDI", time = base + 3_000)))
        assertNull(twin(tx(generic), tx(generic, time = base + 30_000)))
        assertNull(twin(tx(generic), tx(named, amount = 8000.0)))
        assertNull(twin(tx(generic), tx(named, type = "EXPENSE")))
        assertNull(twin(tx(generic), tx(named, time = base + 120_000)))
        assertNull(twin(tx(generic, auto = false), tx(named)))
    }

    @Test
    fun walletAndBank_areTwoRealTransfers() {
        assertNull(twin(tx(named, source = "ShopeePay"), tx(generic, time = base + 3_000)))
    }

    @Test
    fun genericNames_matchWhatTheParserProduces() {
        val parsed = NotificationParserEngine.parseNotification(
            "id.bmri.livin", "Dana Masuk",
            "Dana Rp 7.000,00 masuk ke rek. ****1234. Login ke Livin' by Mandiri untuk cek Mutasi Transaksi."
        )!!
        assertTrue(NotificationDedup.isGenericMerchant(parsed.merchant))
        assertFalse(NotificationDedup.isGenericMerchant(named))
        assertFalse(NotificationDedup.isGenericMerchant("Warung Transaksi Jaya"))
    }
}
