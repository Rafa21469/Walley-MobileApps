package com.example.walley.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnparsedExpenseDetectorTest {

    private fun looks(text: String) = UnparsedExpenseDetector.looksLikeExpense(text)

    /** Iklan ShopeePay asli (30 Desember 2026): "Terpilih" mengandung huruf "rp" tetapi tidak ada nominal. */
    @Test
    fun adWithoutAmount_isIgnored() {
        assertFalse(
            looks(
                "Budi Terpilih Bisa Daftar QRIS GRATIS QRIS ShopeePay bisa terima pembayaran dari semua " +
                    "e-wallet & bank. Yuk daftar jadi ShopeePay Merchant sekarang"
            )
        )
        assertFalse(looks("Pembayaran QRIS makin mudah, cukup bayar pakai Rp di ponselmu"))
    }

    @Test
    fun expenseWithAmount_isStillReviewed() {
        listOf("Rp15.500", "Rp 15.500", "Rp. 15.500", "IDR 15,500.00", "rp15500", "Rp\u00A015.500", "-Rp15.500").forEach {
            assertTrue(it, looks("Pembayaran QRIS $it"))
        }
        assertTrue(looks("Rekening terdebit Rp20.000"))
        assertTrue(looks("Tarik tunai Rp100.000"))
        assertTrue(looks("Transfer Rp\u00A035.000 telah terkirim"))
        assertTrue(looks("Saldo berkurang Rp\u202F15.000"))
    }

    @Test
    fun otpPromoAndIncome_areStillIgnored() {
        assertFalse(looks("Kode OTP pembayaran Rp15.500"))
        assertFalse(looks("Promo pembayaran QRIS Rp10.000"))
        assertFalse(looks("Dana masuk Rp15.500 dari pembayaran"))
        assertFalse(looks("Transfer dari Budi Rp50.000"))
    }
}
