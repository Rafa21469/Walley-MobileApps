package com.example.walley.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
