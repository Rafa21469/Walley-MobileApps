package com.example.walley.parser

import com.example.walley.model.TransactionType
import java.util.regex.Pattern

class GopayParser : AppNotificationParser {
    override fun parse(title: String, text: String): ParsedTransaction? {
        val fullText = "$title $text"

        if (fullText.contains("promo", ignoreCase = true) || fullText.contains("cashback", ignoreCase = true) && !fullText.contains("bayar")) {
            return null
        }

        // Regex GoPay: GoPay Rp 15.000 terpakai untuk GoRide / Pembayaran Rp 20.000 berhasil
        val gopayPattern = Pattern.compile("(?:gopay|bayar) (?:rp\\.?\\s*)?([0-9.,]+) (?:terpakai untuk|ke|berhasil) (.+)", Pattern.CASE_INSENSITIVE)
        val matcher = gopayPattern.matcher(fullText)
        if (matcher.find()) {
            val amountStr = matcher.group(1)?.replace(".", "")?.replace(",", ".") ?: "0"
            val merchant = matcher.group(2)?.trim() ?: "GoPay Merchant"
            return ParsedTransaction(
                merchant = merchant,
                amount = amountStr.toDoubleOrNull() ?: 0.0,
                type = TransactionType.EXPENSE,
                suggestedCategoryName = if (merchant.contains("goride", ignoreCase = true) || merchant.contains("gocar", ignoreCase = true)) "Transport" else "Makan & Minum"
            )
        }

        return null
    }
}
