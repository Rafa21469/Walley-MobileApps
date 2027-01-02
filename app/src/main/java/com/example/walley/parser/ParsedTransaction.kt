package com.example.walley.parser

import com.example.walley.model.TransactionType
import java.util.regex.Pattern

data class ParsedTransaction(
    val merchant: String,
    val amount: Double,
    val type: TransactionType,
    val suggestedCategoryName: String = "Lainnya",
    val success: Boolean = true,
    val sourceLabelOverride: String? = null
)

interface AppNotificationParser {
    fun parse(title: String, text: String): ParsedTransaction?
}

internal const val AMOUNT_REGEX = "(?:rp\\.?[\\s\\u00A0\\u202F]*|idr[\\s\\u00A0\\u202F]*)([0-9]+(?:[.,][0-9]+)*)"

internal fun parseIndonesianAmount(raw: String?): Double {
    val trimmed = raw?.trim()?.trimEnd('.', ',') ?: return 0.0
    if (trimmed.isEmpty()) return 0.0
    val normalized = when {
        trimmed.contains(",") && trimmed.contains(".") -> {
            if (trimmed.lastIndexOf('.') > trimmed.lastIndexOf(',')) {
                // Format Inggris/internasional: 1,500,000.00
                trimmed.replace(",", "")
            } else {
                // Format Indonesia: 1.500.000,00
                trimmed.replace(".", "").replace(",", ".")
            }
        }
        trimmed.contains(",") -> {
            val parts = trimmed.split(",")
            if (parts.size == 2 && parts[1].length <= 2) trimmed.replace(",", ".")
            else trimmed.replace(",", "")
        }
        trimmed.contains(".") -> {
            val parts = trimmed.split(".")
            if (parts.size == 2 && parts[1].length <= 2) trimmed
            else trimmed.replace(".", "")
        }
        else -> trimmed
    }
    return normalized.toDoubleOrNull() ?: 0.0
}

private val EXPLICIT_TRAILING_BALANCE_REGEX = Regex(
    "(?:sisa\\s+saldo[^0-9\\n]{0,25}|saldo\\s+(?:akhir|sekarang|tersisa|saat\\s+ini)[^0-9\\n]{0,15}|saldo\\s+(?:gopay|dana|ovo(?:\\s+cash)?|shopeepay|kamu|anda)\\s+(?:kamu\\s+|anda\\s+)?(?:sekarang|saat\\s+ini|tersisa)\\s*:?)\\s*(?:rp\\.?(?:[\\s\\u00A0\\u202F])*|idr(?:[\\s\\u00A0\\u202F])*)?[0-9.,]+.*$",
    RegexOption.IGNORE_CASE
)

private val GENERIC_TRAILING_BALANCE_REGEX = Regex(
    "\\bsaldo(?:\\s+(?:gopay|dana|ovo(?:\\s+cash)?|shopeepay|kamu|anda))?\\s*:?[\\s\\u00A0\\u202F]*(?:rp\\.?(?:[\\s\\u00A0\\u202F])*|idr(?:[\\s\\u00A0\\u202F])*)?[0-9.,]+.*$",
    RegexOption.IGNORE_CASE
)

private val HAS_AMOUNT_REGEX = Regex(AMOUNT_REGEX, RegexOption.IGNORE_CASE)

/**
 * Menghapus bagian informasi tambahan seperti sisa saldo, biaya admin, nomor referensi,
 * dan kalimat ajakan agar tidak salah terbaca sebagai nominal transaksi atau nama merchant.
 * Tetap aman jika judul notifikasi diawali kata "Saldo GoPay" / "Saldo DANA" sebelum nominal utama.
 */
internal fun stripBalanceAndTrailingInfo(text: String): String {
    var result = text.replace(EXPLICIT_TRAILING_BALANCE_REGEX, "")
    val genericMatch = GENERIC_TRAILING_BALANCE_REGEX.find(result)
    if (genericMatch != null) {
        val prefix = result.substring(0, genericMatch.range.first)
        if (HAS_AMOUNT_REGEX.containsMatchIn(prefix)) {
            result = prefix
        }
    }
    return result
        .replace(Regex("(?:dengan\\s+)?biaya\\s+(?:admin|transaksi|transfer)\\s*:?[\\s\\u00A0\\u202F]*(?:rp\\.?(?:[\\s\\u00A0\\u202F])*|idr(?:[\\s\\u00A0\\u202F])*)?[0-9.,]+.*$", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\b(?:ref|no\\.?\\s*ref|id\\s+transaksi)\\b(?:\\s*:\\s*|\\s+)[a-z0-9-]+.*$", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\b(?:login|masuk)\\s+ke\\s+[^\\n.]*(?:untuk\\s+cek|untuk\\s+melihat).*$", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\b(?:cek\\s+(?:riwayat|mutasi|dompet|detail|aplikasi)|lihat\\s+detail).*$", RegexOption.IGNORE_CASE), "")
        .trim()
}

internal fun cleanPartyName(raw: String?, fallback: String): String {
    val cleaned = raw
        ?.replace(Regex("\\s+(?:sebesar|senilai|rp\\.?\\s*[0-9]|idr\\s*[0-9]).*$", RegexOption.IGNORE_CASE), "")
        ?.replace(Regex("\\s+(?:ke\\s+saldo|ke\\s+gopay|ke\\s+dana|ke\\s+ovo|ke\\s+shopeepay|ke\\s+rekening|ke\\s+dompet|menggunakan|melalui|via|dengan|pada\\s+\\d|berhasil|sukses|telah|sudah|diterima|diproses|sisa\\s+saldo|saldo|di\\s+aplikasi).*$", RegexOption.IGNORE_CASE), "")
        ?.replace(Regex("^merchant\\s+", RegexOption.IGNORE_CASE), "")
        ?.replace(Regex("^driver\\s+", RegexOption.IGNORE_CASE), "Driver ")
        ?.trim()
        ?.trimStart(':', '-', '/', '.')
        ?.trimEnd('.', '!', ',', ';', ':', ')')
        ?.trim()
    return if (cleaned.isNullOrBlank()) fallback else cleaned
}

internal fun extractFirstAmount(text: String): Double {
    val matcher = Pattern.compile(AMOUNT_REGEX, Pattern.CASE_INSENSITIVE).matcher(text)
    if (matcher.find()) {
        return parseIndonesianAmount(matcher.group(1))
    }
    return 0.0
}

internal fun guessExpenseCategory(merchant: String, fullText: String = ""): String {
    val m = "$merchant $fullText".lowercase()
    return when {
        m.contains("goride") || m.contains("gocar") || m.contains("grabcar") || m.contains("grabbike") ||
            m.contains("maxim") || m.contains("bluebird") || m.contains("parkir") || m.contains("pertamina") ||
            m.contains("shell") || m.contains("spbu") || m.contains("bensin") || m.contains("tol") ||
            m.contains("kai") || m.contains("mrt") || m.contains("transjakarta") || m.contains("driver") -> "Transport"

        m.contains("gofood") || m.contains("grabfood") || m.contains("shopeefood") || m.contains("kopi") ||
            m.contains("starbucks") || m.contains("kenangan") || m.contains("janji jiwa") || m.contains("fore") ||
            m.contains("resto") || m.contains("makan") || m.contains("cafe") || m.contains("bakmi") ||
            m.contains("warung") || m.contains("warteg") || m.contains("kfc") || m.contains("mcd") ||
            m.contains("hokben") || m.contains("pizza") || m.contains("mixue") || m.contains("chatime") -> "Makan & Minum"

        m.contains("indomaret") || m.contains("alfamart") || m.contains("alfamidi") || m.contains("supermarket") ||
            m.contains("superindo") || m.contains("tokopedia") || m.contains("shopee") || m.contains("lazada") ||
            m.contains("blibli") || m.contains("belanja") || m.contains("uniqlo") || m.contains("apotek") ||
            m.contains("guardian") || m.contains("watsons") -> "Belanja"

        m.contains("netflix") || m.contains("spotify") || m.contains("youtube") || m.contains("steam") ||
            m.contains("xxi") || m.contains("xx1") || m.contains("cgv") || m.contains("cinepolis") ||
            m.contains("bioskop") || m.contains("playstation") || m.contains("google play") ||
            m.contains("roblox") || m.contains("game") -> "Hiburan"

        else -> "Lainnya"
    }
}
