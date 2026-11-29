package com.example.walley.parser

import com.example.walley.model.TransactionType
import org.junit.Assert.*
import org.junit.Test

class NotificationParserTest {

    @Test
    fun testDanaExpenseParsing() {
        val parser = DanaParser()
        val result = parser.parse("DANA", "Pembayaran Rp 24.000 ke Kopi Janji Jiwa berhasil")
        
        assertNotNull(result)
        assertEquals(24000.0, result!!.amount, 0.01)
        assertEquals("Kopi Janji Jiwa", result.merchant)
        assertEquals(TransactionType.EXPENSE, result.type)
        assertEquals("Makan & Minum", result.suggestedCategoryName)
    }

    @Test
    fun testDanaIncomeParsing() {
        val parser = DanaParser()
        val result = parser.parse("DANA", "Transfer Rp 50.000 dari Budi")
        
        assertNotNull(result)
        assertEquals(50000.0, result!!.amount, 0.01)
        assertEquals("Transfer dari Budi", result.merchant)
        assertEquals(TransactionType.INCOME, result.type)
        assertEquals("Pemasukan", result.suggestedCategoryName)
    }

    @Test
    fun testGopayParsing() {
        val parser = GopayParser()
        val result = parser.parse("GoPay", "GoPay Rp 15.000 terpakai untuk GoRide")
        
        assertNotNull(result)
        assertEquals(15000.0, result!!.amount, 0.01)
        assertEquals("GoRide", result.merchant)
        assertEquals(TransactionType.EXPENSE, result.type)
        assertEquals("Transport", result.suggestedCategoryName)
    }

    @Test
    fun testBcaQrisParsing() {
        val parser = BcaParser()
        val result = parser.parse("BCA Mobile", "QRIS Rp 45.500 ke INDOMARET DEMANGAN")
        
        assertNotNull(result)
        assertEquals(45500.0, result!!.amount, 0.01)
        assertEquals("INDOMARET DEMANGAN", result.merchant)
        assertEquals(TransactionType.EXPENSE, result.type)
    }

    @Test
    fun testPromoNotificationIgnored() {
        val parser = DanaParser()
        val result = parser.parse("DANA", "Promo Diskon 50% untuk pembelian Pulsa!")
        assertNull(result)
    }
}
