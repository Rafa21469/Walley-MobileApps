package com.example.walley.util

import com.example.walley.data.local.entity.TransactionEntity
import kotlin.math.abs

/**
 * Mendeteksi pasangan notifikasi top up e-wallet dari rekening bank sendiri (pindah kantong)
 * dalam rentang waktu singkat dengan toleransi biaya admin kecil.
 *
 * Pendekatan aman:
 * - Tidak pernah menghapus paksa transaksi debit bank (hanya menandai Perlu ditinjau + catatan).
 * - Mencegah pemasukan semu dari notifikasi "Top Up / Isi Saldo" e-wallet saat berpasangan
 *   dengan debit m-banking/email bank yang baru saja terjadi.
 */
object TopUpTransferDetector {

    const val MATCH_WINDOW_MS = 120_000L // 2 menit
    const val MAX_ADMIN_FEE_DIFF = 2_500.0 // Toleransi biaya admin top up (Rp0 - Rp2.500)

    fun isEWalletTopUpText(merchant: String, rawText: String?): Boolean {
        val combined = "$merchant ${rawText.orEmpty()}".lowercase()
        return combined.contains("top up") ||
            combined.contains("top-up") ||
            combined.contains("topup") ||
            combined.contains("isi saldo")
    }

    fun isAmountWithinAdminFee(bankDebitAmount: Double, eWalletTopUpAmount: Double): Boolean {
        if (bankDebitAmount <= 0.0 || eWalletTopUpAmount <= 0.0) return false
        return abs(bankDebitAmount - eWalletTopUpAmount) <= MAX_ADMIN_FEE_DIFF
    }

    fun isBankSourceName(sourceAppName: String?): Boolean {
        val channel = SourceBreakdown.detectChannel(SourceBreakdown.normalizeSourceName(sourceAppName))
        return channel == SourceChannel.M_BANKING || channel == SourceChannel.EMAIL_BANK
    }

    fun isEWalletSourceName(sourceAppName: String?): Boolean {
        val channel = SourceBreakdown.detectChannel(SourceBreakdown.normalizeSourceName(sourceAppName))
        return channel == SourceChannel.E_WALLET
    }

    /**
     * Dipanggil saat notifikasi Top Up e-wallet masuk: mencari transaksi debit bank terbaru
     * yang cocok dalam 2 menit terakhir.
     */
    fun findMatchingBankDebit(
        recentTransactions: List<TransactionEntity>,
        topUpAmount: Double,
        nowMillis: Long
    ): TransactionEntity? {
        return recentTransactions
            .filter { tx ->
                tx.isAutoParsed &&
                    tx.type == "EXPENSE" &&
                    isBankSourceName(tx.sourceAppName) &&
                    abs(nowMillis - tx.timestamp) <= MATCH_WINDOW_MS &&
                    isAmountWithinAdminFee(tx.amount, topUpAmount)
            }
            .minByOrNull { tx -> abs(nowMillis - tx.timestamp) }
    }

    /**
     * Dipanggil saat notifikasi debit m-banking/email bank masuk: mencari transaksi Top Up e-wallet
     * yang baru saja tercatat dalam 2 menit terakhir.
     */
    fun findMatchingEWalletTopUp(
        recentTransactions: List<TransactionEntity>,
        debitAmount: Double,
        nowMillis: Long
    ): TransactionEntity? {
        return recentTransactions
            .filter { tx ->
                tx.isAutoParsed &&
                    tx.type == "INCOME" &&
                    isEWalletSourceName(tx.sourceAppName) &&
                    isEWalletTopUpText(tx.merchant, tx.rawText) &&
                    abs(nowMillis - tx.timestamp) <= MATCH_WINDOW_MS &&
                    isAmountWithinAdminFee(debitAmount, tx.amount)
            }
            .minByOrNull { tx -> abs(nowMillis - tx.timestamp) }
    }

    fun buildReviewNote(eWalletName: String): String {
        return "Terdeteksi seperti top up ke $eWalletName — hapus jika ini pindah saldo sendiri."
    }
}
