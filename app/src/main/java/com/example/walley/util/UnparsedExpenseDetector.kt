package com.example.walley.util

/**
 * Menentukan apakah notifikasi yang gagal di-parse tetap terlihat seperti pengeluaran nyata,
 * sehingga layak disimpan sebagai "Perlu ditinjau".
 */
object UnparsedExpenseDetector {

    /** Nominal Rupiah: "Rp" atau "IDR" yang diikuti angka, bukan huruf "rp" di dalam kata seperti "terpilih". */
    private val AMOUNT = Regex("(?<![a-z])(?:rp|idr)[.\\s\\u00A0\\u202F]*[0-9]")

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
            lower.contains("transfer dari ") ||
            lower.contains("kiriman ") ||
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
            lower.contains("bayar") ||
            lower.contains("qris") ||
            lower.contains("terdebit") ||
            lower.contains("didebit") ||
            lower.contains("mutasi db") ||
            lower.contains("tarik tunai") ||
            lower.contains("pembelian") ||
            lower.contains("transfer") ||
            lower.contains("mengirim") ||
            lower.contains("terkirim") ||
            lower.contains("berkurang") ||
            lower.contains("terpotong")
        return hasAmount && hasExpenseWord
    }
}
