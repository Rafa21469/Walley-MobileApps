package com.example.walley.util

import com.example.walley.data.local.entity.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TopUpTransferDetectorTest {

    private fun entity(
        id: String,
        merchant: String,
        amount: Double,
        type: String,
        source: String,
        timestamp: Long,
        rawText: String? = null
    ) = TransactionEntity(
        id = id,
        merchant = merchant,
        amount = amount,
        type = type,
        categoryId = "cat_1",
        categoryName = if (type == "INCOME") "Pemasukan" else "Lainnya",
        timestamp = timestamp,
        dayGroup = "Hari ini",
        isAutoParsed = true,
        needsReview = false,
        sourceAppName = source,
        rawText = rawText
    )

    @Test
    fun findMatchingBankDebit_matchesExactAndWithAdminFeeWithinWindow() {
        val now = 1_700_000_100_000L
        val bankDebitWithFee = entity(
            id = "tx_bank_1",
            merchant = "Transaksi Livin' by Mandiri",
            amount = 101_000.0,
            type = "EXPENSE",
            source = "Livin' by Mandiri",
            timestamp = now - 15_000L
        )

        val matched = TopUpTransferDetector.findMatchingBankDebit(
            recentTransactions = listOf(bankDebitWithFee),
            topUpAmount = 100_000.0,
            nowMillis = now
        )
        assertNotNull(matched)
        assertEquals("tx_bank_1", matched!!.id)
    }

    @Test
    fun findMatchingBankDebit_ignoresDifferentAmountOrExpiredWindow() {
        val now = 1_700_000_300_000L
        val tooOld = entity(
            id = "tx_old",
            merchant = "Transaksi Livin' by Mandiri",
            amount = 100_000.0,
            type = "EXPENSE",
            source = "Livin' by Mandiri",
            timestamp = now - 180_000L
        )
        val tooDifferent = entity(
            id = "tx_diff",
            merchant = "Transaksi BCA",
            amount = 110_000.0,
            type = "EXPENSE",
            source = "BCA",
            timestamp = now - 10_000L
        )

        assertNull(TopUpTransferDetector.findMatchingBankDebit(listOf(tooOld, tooDifferent), 100_000.0, now))
    }

    @Test
    fun findMatchingEWalletTopUp_matchesReverseArrivalOrder() {
        val now = 1_700_000_100_000L
        val gopayTopUp = entity(
            id = "tx_gopay_1",
            merchant = "Top Up GoPay",
            amount = 50_000.0,
            type = "INCOME",
            source = "GoPay",
            timestamp = now - 8_000L,
            rawText = "GoPay: Isi saldo Rp 50.000 berhasil"
        )
        val regularTransfer = entity(
            id = "tx_gopay_2",
            merchant = "Transfer dari Budi",
            amount = 50_000.0,
            type = "INCOME",
            source = "GoPay",
            timestamp = now - 5_000L,
            rawText = "GoPay: Kamu menerima Rp 50.000 dari Budi"
        )

        val matched = TopUpTransferDetector.findMatchingEWalletTopUp(
            recentTransactions = listOf(gopayTopUp, regularTransfer),
            debitAmount = 51_000.0,
            nowMillis = now
        )
        assertNotNull(matched)
        assertEquals("tx_gopay_1", matched!!.id)
        assertTrue(TopUpTransferDetector.buildReviewNote("GoPay").contains("GoPay"))
    }
}
