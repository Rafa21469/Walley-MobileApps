package com.example.walley.util

import com.example.walley.data.local.entity.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationDedupTest {

    private val base = 1_766_000_000_000L

    private fun event(
        key: String = "0|id.dana|7|null|10001",
        pkg: String = "id.dana",
        whenTime: Long = base,
        postTime: Long = base,
        text: String = "DANA: Pembayaran Rp5.000 ke Warkop berhasil",
        signature: String? = "EXPENSE|5000",
        bankSource: Boolean = false
    ) = NotificationEvent(
        key = key, packageName = pkg, whenTime = whenTime, postTime = postTime,
        fingerprint = NotificationDedup.fingerprint(pkg, "DANA", text), signature = signature, bankSource = bankSource
    )

    @Test
    fun sameNotificationPostedAgain_isDuplicate_evenMinutesLater() {
        val first = event()
        val repost = event(postTime = base + 5 * 60_000)
        assertTrue(NotificationDedup.isDuplicate(repost, listOf(first)))
    }

    @Test
    fun updatedNotificationWithNewText_sameTransaction_isDuplicate() {
        val first = event(text = "Pembayaran Rp5.000 ke Warkop sedang diproses")
        val update = event(text = "Pembayaran Rp5.000 ke Warkop berhasil", postTime = base + 3_000)
        assertTrue(NotificationDedup.isDuplicate(update, listOf(first)))
    }

    @Test
    fun twoIdenticalPayments_withDifferentNotificationTime_areBothRecorded() {
        // Aplikasi memakai ulang id notifikasi, tetapi waktu notifikasinya berbeda: dua pembayaran nyata.
        val first = event()
        val second = event(whenTime = base + 8_000, postTime = base + 8_000)
        assertFalse(NotificationDedup.isDuplicate(second, listOf(first)))
    }

    @Test
    fun sameContentPostedTwiceAtOnce_byDifferentNotificationIds_isDuplicate() {
        val first = event(key = "0|id.dana|7|null|10001")
        val doublePost = event(key = "0|id.dana|8|null|10001", whenTime = base + 500, postTime = base + 500)
        assertTrue(NotificationDedup.isDuplicate(doublePost, listOf(first)))
    }

    @Test
    fun unknownNotificationTime_fallsBackToShortWindow() {
        val first = event(whenTime = 0)
        assertTrue(NotificationDedup.isDuplicate(event(whenTime = 0, postTime = base + 5_000), listOf(first)))
        assertFalse(NotificationDedup.isDuplicate(event(whenTime = 0, postTime = base + 60_000), listOf(first)))
    }

    @Test
    fun bankAppAndGmail_forSameTransfer_isDuplicateAcrossSources() {
        val bca = event(key = "bca", pkg = "com.bca", text = "Transfer Rp250.000", signature = "EXPENSE|250000", bankSource = true)
        val gmail = event(key = "gmail", pkg = "com.google.android.gm", whenTime = base + 40_000, postTime = base + 40_000,
            text = "BCA: Transfer Rp250.000", signature = "EXPENSE|250000", bankSource = true)
        assertTrue(NotificationDedup.isDuplicate(gmail, listOf(bca)))
    }

    @Test
    fun twoTransfersWithSameAmount_inSameBankApp_areBothRecorded() {
        val first = event(key = "bca|1", pkg = "com.bca", text = "Transfer Rp250.000 ke Andi", signature = "EXPENSE|250000", bankSource = true)
        val second = event(key = "bca|2", pkg = "com.bca", whenTime = base + 40_000, postTime = base + 40_000,
            text = "Transfer Rp250.000 ke Budi", signature = "EXPENSE|250000", bankSource = true)
        assertFalse(NotificationDedup.isDuplicate(second, listOf(first)))
    }

    @Test
    fun differentPayment_isNotDuplicate() {
        val first = event()
        val other = event(key = "x", whenTime = base + 1_000, postTime = base + 1_000,
            text = "Pembayaran Rp12.000 ke Kopi berhasil", signature = "EXPENSE|12000")
        assertFalse(NotificationDedup.isDuplicate(other, listOf(first)))
    }

    @Test
    fun bankAppAndGmail_forSameTransfer_isDuplicateWithinTwoMinutes_butNotAfter() {
        val livin = event(key = "livin", pkg = "id.bmri.livin", text = "Transfer Rp1.000 berhasil", signature = "EXPENSE|1000", bankSource = true)
        val gmailSameTx = event(key = "gmail-1", pkg = "com.google.android.gm", whenTime = base + 60_000, postTime = base + 60_000,
            text = "Bank Mandiri: Transfer Rp1.000", signature = "EXPENSE|1000", bankSource = true)
        val gmailNextTx = event(key = "gmail-2", pkg = "com.google.android.gm", whenTime = base + 3 * 60_000, postTime = base + 3 * 60_000,
            text = "Bank Mandiri: Transfer Rp1.000", signature = "EXPENSE|1000", bankSource = true)
        assertTrue(NotificationDedup.isDuplicate(gmailSameTx, listOf(livin)))
        assertFalse(NotificationDedup.isDuplicate(gmailNextTx, listOf(livin)))
    }

    @Test
    fun truncatedGmail_isSkippedWithinNinetySeconds_butRecordedForLaterTransfer() {
        val livinTx = TransactionEntity(
            id = "tx-livin",
            merchant = "Transaksi Livin' by Mandiri",
            amount = 1000.0,
            type = "EXPENSE",
            categoryId = "cat-other",
            categoryName = "Lainnya",
            timestamp = base,
            dayGroup = "Hari ini",
            isAutoParsed = true,
            needsReview = false,
            sourceAppName = "Livin' by Mandiri"
        )
        assertTrue(
            NotificationDedup.hasRecentMatchingBankTransaction(
                recentTransactions = listOf(livinTx),
                bankName = "Bank Mandiri",
                likelyType = "EXPENSE",
                nowMillis = base + 30_000
            )
        )
        // Transaksi baru 2 menit kemudian yang hanya masuk lewat Gmail tidak boleh diabaikan.
        assertFalse(
            NotificationDedup.hasRecentMatchingBankTransaction(
                recentTransactions = listOf(livinTx),
                bankName = "Bank Mandiri",
                likelyType = "EXPENSE",
                nowMillis = base + 2 * 60_000
            )
        )
        // Bank berbeda tidak boleh dianggap duplikat.
        assertFalse(
            NotificationDedup.hasRecentMatchingBankTransaction(
                recentTransactions = listOf(livinTx),
                bankName = "BCA",
                likelyType = "EXPENSE",
                nowMillis = base + 30_000
            )
        )
    }

    @Test
    fun bankAppNotification_findsAndReplacesEarlierTruncatedGmailPlaceholder() {
        val gmailPlaceholder = TransactionEntity(
            id = "tx-gmail-0",
            merchant = "Transaksi Bank Mandiri",
            amount = 0.0,
            type = "EXPENSE",
            categoryId = "cat-other",
            categoryName = "Lainnya",
            timestamp = base,
            dayGroup = "Hari ini",
            isAutoParsed = true,
            needsReview = true,
            sourceAppName = "Gmail • Bank Mandiri"
        )
        val matched = NotificationDedup.findMatchingUnparsedGmailPlaceholder(
            recentTransactions = listOf(gmailPlaceholder),
            bankSourceName = "Livin' by Mandiri",
            txType = "EXPENSE",
            nowMillis = base + 15_000
        )
        assertNotNull(matched)
        assertEquals("tx-gmail-0", matched?.id)

        // Jika arah transaksi berbeda, tidak dihapus.
        assertNull(
            NotificationDedup.findMatchingUnparsedGmailPlaceholder(
                recentTransactions = listOf(gmailPlaceholder),
                bankSourceName = "Livin' by Mandiri",
                txType = "INCOME",
                nowMillis = base + 15_000
            )
        )
    }

    @Test
    fun catchUpScan_skipsAlreadyRecordedTransactionInDatabase_byRawTextOrAmount() {
        val existing = TransactionEntity(
            id = "tx-gopay-1",
            merchant = "Kopi Kenangan",
            amount = 25000.0,
            type = "EXPENSE",
            categoryId = "cat-food",
            categoryName = "Makan & Minum",
            timestamp = base,
            dayGroup = "Hari ini",
            isAutoParsed = true,
            needsReview = false,
            sourceAppName = "GoPay",
            rawText = "GoPay: Pembayaran Rp25.000 ke Kopi Kenangan berhasil"
        )

        // Teks mentah identik dalam 10 menit -> dianggap sudah tercatat
        assertTrue(
            NotificationDedup.isAlreadyRecordedInDb(
                recentTransactions = listOf(existing),
                rawCombined = "GoPay: Pembayaran Rp25.000 ke Kopi Kenangan berhasil",
                parsedType = "EXPENSE",
                parsedAmount = 25000.0,
                sourceLabel = "GoPay",
                postedAtMillis = base + 30_000
            )
        )

        // Bank sama (Livin' vs Gmail Bank Mandiri) dengan nominal sama dalam 2 menit -> sudah tercatat
        val livinExisting = existing.copy(
            id = "tx-livin-1",
            sourceAppName = "Livin' by Mandiri",
            rawText = "Livin': Transfer Rp50.000 berhasil",
            amount = 50000.0
        )
        assertTrue(
            NotificationDedup.isAlreadyRecordedInDb(
                recentTransactions = listOf(livinExisting),
                rawCombined = "Bank Mandiri: Bukti transfer Rp50.000",
                parsedType = "EXPENSE",
                parsedAmount = 50000.0,
                sourceLabel = "Gmail • Bank Mandiri",
                postedAtMillis = base + 45_000
            )
        )

        // Transaksi baru berbeda nominal atau waktu jauh -> tetap harus dicatat saat catch-up
        assertFalse(
            NotificationDedup.isAlreadyRecordedInDb(
                recentTransactions = listOf(existing),
                rawCombined = "GoPay: Pembayaran Rp18.000 ke Indomaret berhasil",
                parsedType = "EXPENSE",
                parsedAmount = 18000.0,
                sourceLabel = "GoPay",
                postedAtMillis = base + 60_000
            )
        )
    }

    @Test
    fun storage_roundTripsAndDropsOldEvents() {
        val keep = event(key = "a\tb\nc", postTime = base)
        val old = event(key = "old", postTime = base - 2 * NotificationDedup.RETENTION_MS)
        val text = NotificationDedup.serialize(listOf(keep, old))
        val restored = NotificationDedup.prune(NotificationDedup.deserialize(text), now = base)
        assertEquals(1, restored.size)
        assertEquals("a b c", restored.single().key)
        assertEquals(keep.fingerprint, restored.single().fingerprint)
        assertEquals("EXPENSE|5000", restored.single().signature)
    }
}
