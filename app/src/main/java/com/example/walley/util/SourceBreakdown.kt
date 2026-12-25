package com.example.walley.util

import com.example.walley.model.Transaction
import com.example.walley.model.TransactionType
import kotlin.math.floor

enum class SourceChannel(val label: String) {
    E_WALLET("E-wallet"),
    M_BANKING("Mobile banking"),
    EMAIL_BANK("Email bank"),
    MANUAL("Catat manual")
}

data class SourceShare(
    val sourceName: String,
    val channel: SourceChannel,
    val amount: Double,
    val transactionCount: Int,
    val percent: Int,
    val percentLabel: String,
    val fraction: Float
)

/**
 * Mengelompokkan aliran uang (pengeluaran atau pemasukan) berdasarkan sumber spesifiknya
 * seperti GoPay, DANA, Livin' by Mandiri, BCA, Gmail • Bank Mandiri, atau Manual.
 */
object SourceBreakdown {

    fun detectChannel(sourceName: String): SourceChannel {
        val lower = sourceName.trim().lowercase()
        return when {
            lower.isEmpty() || lower == "manual" || lower.contains("manual") -> SourceChannel.MANUAL
            lower.startsWith("gmail") || lower.contains("email") -> SourceChannel.EMAIL_BANK
            lower.contains("gopay") ||
                lower.contains("dana") ||
                lower.contains("ovo") ||
                lower.contains("shopeepay") ||
                lower.contains("shopee") ||
                lower.contains("linkaja") -> SourceChannel.E_WALLET
            else -> SourceChannel.M_BANKING
        }
    }

    fun normalizeSourceName(sourceAppName: String?): String {
        val trimmed = sourceAppName?.trim().orEmpty()
        return if (trimmed.isEmpty()) "Manual" else trimmed
    }

    fun build(transactions: List<Transaction>, type: TransactionType): List<SourceShare> {
        val filtered = transactions.filter { it.type == type && it.amount > 0.0 }
        if (filtered.isEmpty()) return emptyList()

        val grouped = filtered.groupBy { normalizeSourceName(it.sourceAppName).lowercase() }
        val rawEntries = grouped.values.map { list ->
            val displayName = normalizeSourceName(list.first().sourceAppName)
            val totalAmount = list.sumOf { it.amount }
            Triple(displayName, totalAmount, list.size)
        }.sortedWith(compareByDescending<Triple<String, Double, Int>> { it.second }.thenBy { it.first.lowercase() })

        val grandTotal = rawEntries.sumOf { it.second }
        if (grandTotal <= 0.0) return emptyList()

        // Largest Remainder Method agar total persentase tepat 100%
        val exactPcts = rawEntries.map { it.second / grandTotal * 100.0 }
        val floors = exactPcts.map { floor(it).toInt() }.toMutableList()
        var remainder = 100 - floors.sum()
        val orderByFrac = exactPcts.indices.sortedByDescending { idx -> exactPcts[idx] - floors[idx] }
        for (idx in orderByFrac) {
            if (remainder <= 0) break
            floors[idx] += 1
            remainder -= 1
        }

        return rawEntries.mapIndexed { index, (name, amount, count) ->
            val rawPct = exactPcts[index]
            val pct = floors[index]
            val label = if (rawPct > 0.0 && rawPct < 1.0) "<1%" else "$pct%"
            SourceShare(
                sourceName = name,
                channel = detectChannel(name),
                amount = amount,
                transactionCount = count,
                percent = pct,
                percentLabel = label,
                fraction = (amount / grandTotal).toFloat().coerceIn(0f, 1f)
            )
        }
    }
}
