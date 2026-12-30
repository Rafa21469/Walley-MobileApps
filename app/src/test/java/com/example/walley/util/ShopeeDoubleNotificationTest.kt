package com.example.walley.util

import com.example.walley.model.TransactionType
import com.example.walley.parser.NotificationParserEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Teks dan jeda waktu dari notifikasi asli (POCO F4, 23 Desember 2026); nama pengirim diganti. */
class ShopeeDoubleNotificationTest {

    private val base = 1_798_034_132_121L
    private val title = "Saldo ShopeePay Diterima"
    private val text = "Rp50.000 telah diterima dari BUDI SANTOSO. Klik untuk cek rinciannya."

    private fun event(pkg: String, whenTime: Long, body: String = text): NotificationEvent {
        val rule = NotificationParserEngine.findAppRule(pkg)!!
        return NotificationEvent(
            key = "0|$pkg|$whenTime", packageName = pkg, whenTime = whenTime, postTime = whenTime,
            fingerprint = NotificationDedup.fingerprint(rule.id, title, body),
            signature = "INCOME|50000", bankSource = false
        )
    }

    @Test
    fun receivedBalance_isParsedAsIncome() {
        for (pkg in listOf("com.shopeepay.id", "com.shopee.id")) {
            val parsed = NotificationParserEngine.parseNotification(pkg, title, text)!!
            assertEquals(TransactionType.INCOME, parsed.type)
            assertEquals(50000.0, parsed.amount, 0.01)
            assertEquals("Transfer dari BUDI SANTOSO", parsed.merchant)
        }
    }

    @Test
    fun shopeeAndShopeePay_forSameTransfer_isDuplicate() {
        val first = event("com.shopeepay.id", base)
        assertTrue(NotificationDedup.isDuplicate(event("com.shopee.id", base + 939), listOf(first)))
        assertTrue(NotificationDedup.isDuplicate(event("com.shopee.id", base + 10_000), listOf(first)))
    }

    @Test
    fun anotherTransferLater_orFromSomeoneElse_isRecorded() {
        val first = event("com.shopeepay.id", base)
        assertFalse(NotificationDedup.isDuplicate(event("com.shopee.id", base + 60_000), listOf(first)))
        assertFalse(NotificationDedup.isDuplicate(event("com.shopeepay.id", base + 8_000), listOf(first)))
        val fromOther = event("com.shopee.id", base + 939, "Rp50.000 telah diterima dari ANDI. Klik untuk cek rinciannya.")
        assertFalse(NotificationDedup.isDuplicate(fromOther, listOf(first)))
    }
}
