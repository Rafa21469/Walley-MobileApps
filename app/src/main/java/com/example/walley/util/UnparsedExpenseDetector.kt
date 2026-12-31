package com.example.walley.util

/**
 * Menentukan apakah notifikasi yang gagal di-parse tetap terlihat seperti pengeluaran nyata,
 * sehingga layak disimpan sebagai "Perlu ditinjau".
 */
object UnparsedExpenseDetector {

    /** Nominal Rupiah: "Rp" atau "IDR" yang diikuti angka, bukan huruf "rp" di dalam kata seperti "terpilih". */
    private val AMOUNT = Regex("(?<![a-z])(?:rp|idr)[.\\s\\u00A0]*[0-9]")

    fun looksLikeExpense(fullText: String): Boolean {
        val lower = fullText.lowercase().replace("terima kasih", "")
        if (lower.contains("otp") ||
            lower.contains("kode verifikasi") ||
            lower.contains("promo") ||
            lower.contains("diskon") ||
            lower.contains("cashback") ||
            lower.contains("voucher")
        ) {
            return false
        }
        // Jangan tangkap indikasi pemasukan sebagai fallback random
        if (lower.contains("saldo masuk") ||
            lower.contains("dana masuk") ||
            lower.contains("uang masuk") ||
            lower.contains("transfer masuk") ||
            lower.contains("menerima") ||
            lower.contains("diterima") ||
            lower.contains("bertambah") ||
            lower.contains("mutasi cr") ||
            lower.contains("kredit")
        ) {
            return false
        }
        val hasAmount = AMOUNT.containsMatchIn(lower)
        val hasExpenseWord = lower.contains("pembayaran") ||
            lower.contains("membayar") ||
            lower.contains("qris") ||
            lower.contains("terdebit") ||
            lower.contains("mutasi db") ||
            lower.contains("tarik tunai") ||
            lower.contains("pembelian")
        return hasAmount && hasExpenseWord
    }
}
