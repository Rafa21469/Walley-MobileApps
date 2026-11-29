package com.example.walley.parser

import com.example.walley.model.TransactionType
import java.util.regex.Pattern

class DanaParser : AppNotificationParser {
    override fun parse(title: String, text: String): ParsedTransaction? {
        val fullText = "$title $text"
        
        // Skip promo / info / OTP
        if (fullText.contains("OTP", ignoreCase = true) || fullText.contains("Promo", ignoreCase = true)) {
            return null
        }

        // Regex untuk pengeluaran: Pembayaran Rp 24.000 ke Kopi Janji Jiwa
        val paymentPattern = Pattern.compile("pembayaran (?:rp\\.?\\s*)?([0-9.,]+) ke (.+)", Pattern.CASE_INSENSITIVE)
        val matcher = paymentPattern.matcher(fullText)
        if (matcher.find()) {
            val amountStr = matcher.group(1)?.replace(".", "")?.replace(",", ".") ?: "0"
            val merchant = matcher.group(2)?.trim() ?: "Merchant DANA"
            return ParsedTransaction(
                merchant = merchant,
                amount = amountStr.toDoubleOrNull() ?: 0.0,
                type = TransactionType.EXPENSE,
                suggestedCategoryName = guessCategory(merchant)
            )
        }

        // Regex untuk transfer masuk: Transfer Rp 50.000 dari Budi
        val transferInPattern = Pattern.compile("transfer (?:rp\\.?\\s*)?([0-9.,]+) dari (.+)", Pattern.CASE_INSENSITIVE)
        val matcherIn = transferInPattern.matcher(fullText)
        if (matcherIn.find()) {
            val amountStr = matcherIn.group(1)?.replace(".", "")?.replace(",", ".") ?: "0"
            val merchant = "Transfer dari ${matcherIn.group(2)?.trim()}"
            return ParsedTransaction(
                merchant = merchant,
                amount = amountStr.toDoubleOrNull() ?: 0.0,
                type = TransactionType.INCOME,
                suggestedCategoryName = "Pemasukan"
            )
        }

        return null
    }

    private fun guessCategory(merchant: String): String {
        val m = merchant.lowercase()
        return when {
            m.contains("kopi") || m.contains("resto") || m.contains("makan") || m.contains("cafe") || m.contains("bakmi") -> "Makan & Minum"
            m.contains("gojek") || m.contains("grab") || m.contains("trans") || m.contains("parkir") -> "Transport"
            m.contains("indomaret") || m.contains("alfamart") || m.contains("tokopedia") || m.contains("shopee") -> "Belanja"
            m.contains("xx1") || m.contains("steam") || m.contains("spotify") || m.contains("netflix") -> "Hiburan"
            else -> "Lainnya"
        }
    }
}
