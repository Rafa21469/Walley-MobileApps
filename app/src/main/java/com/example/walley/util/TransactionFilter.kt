package com.example.walley.util

import com.example.walley.model.SourceCategory
import com.example.walley.model.Transaction
import com.example.walley.model.TransactionType
import com.example.walley.parser.NotificationParserEngine

/** Kelompok sumber transaksi yang bisa dipilih di filter. */
enum class TransactionSourceKind(val label: String) {
    MANUAL("Manual"),
    BANK("Bank"),
    E_WALLET("E-wallet")
}

/**
 * Status pencarian & filter halaman Transaksi. Semua syarat digabung dengan "dan";
 * pilihan di dalam satu kelompok (kategori/sumber) digabung dengan "atau".
 * Hanya membaca data, tidak pernah mengubah transaksi.
 */
data class TransactionFilter(
    val query: String = "",
    val type: TransactionType? = null,
    val categories: Set<String> = emptySet(),
    val sources: Set<TransactionSourceKind> = emptySet()
) {
    /** Jumlah filter (selain teks pencarian) yang sedang aktif, untuk badge tombol filter. */
    val activeFilterCount: Int
        get() = (if (type != null) 1 else 0) + categories.size + sources.size

    val isActive: Boolean
        get() = query.isNotBlank() || activeFilterCount > 0

    fun matches(tx: Transaction): Boolean {
        val q = query.trim()
        if (q.isNotEmpty()) {
            val inMerchant = tx.merchant.contains(q, ignoreCase = true)
            val inNote = tx.note?.contains(q, ignoreCase = true) == true
            if (!inMerchant && !inNote) return false
        }
        if (type != null && tx.type != type) return false
        if (categories.isNotEmpty() && categories.none { it.equals(tx.categoryName, ignoreCase = true) }) {
            return false
        }
        if (sources.isNotEmpty()) {
            val kind = resolveSource(tx.isAutoParsed, tx.sourceAppName) ?: return false
            if (kind !in sources) return false
        }
        return true
    }

    fun apply(transactions: List<Transaction>): List<Transaction> =
        if (!isActive) transactions else transactions.filter(::matches)

    companion object {
        /**
         * Menentukan kelompok sumber dari data yang tersimpan:
         * - bukan hasil notifikasi -> Manual;
         * - nama sumber dari aplikasi m-banking atau email transfer bank (Gmail) -> Bank;
         * - nama sumber dari aplikasi e-wallet -> E-wallet;
         * - sumber otomatis yang tidak dikenali -> null (hanya tampil bila filter sumber kosong).
         */
        fun resolveSource(isAutoParsed: Boolean, sourceAppName: String?): TransactionSourceKind? {
            if (!isAutoParsed) return TransactionSourceKind.MANUAL
            val name = sourceAppName?.trim().orEmpty()
            if (name.isEmpty()) return null
            if (name.startsWith("Gmail", ignoreCase = true)) return TransactionSourceKind.BANK
            val rule = NotificationParserEngine.supportedApps
                .firstOrNull { it.displayName.equals(name, ignoreCase = true) }
                ?: return null
            return when (rule.category) {
                SourceCategory.M_BANKING, SourceCategory.EMAIL -> TransactionSourceKind.BANK
                SourceCategory.E_WALLET -> TransactionSourceKind.E_WALLET
            }
        }
    }
}
