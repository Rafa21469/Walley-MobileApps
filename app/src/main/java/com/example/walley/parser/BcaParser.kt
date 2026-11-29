package com.example.walley.parser

import com.example.walley.model.TransactionType
import java.util.regex.Pattern

class BcaParser : AppNotificationParser {
    override fun parse(title: String, text: String): ParsedTransaction? {
        val fullText = "$title $text"

        // QRIS Rp 45.500 ke INDOMARET DEMANGAN
        val qrisPattern = Pattern.compile("qris (?:rp\\.?\\s*)?([0-9.,]+) ke (.+)", Pattern.CASE_INSENSITIVE)
        val qrisMatcher = qrisPattern.matcher(fullText)
        if (qrisMatcher.find()) {
            val amountStr = qrisMatcher.group(1)?.replace(".", "")?.replace(",", ".") ?: "0"
            val merchant = qrisMatcher.group(2)?.trim() ?: "QRIS BCA"
            return ParsedTransaction(
                merchant = merchant,
                amount = amountStr.toDoubleOrNull() ?: 0.0,
                type = TransactionType.EXPENSE,
                suggestedCategoryName = "Belanja"
            )
        }

        // m-Transfer Rp 500.000 ke Budi
        val transferPattern = Pattern.compile("transfer (?:rp\\.?\\s*)?([0-9.,]+) ke (.+)", Pattern.CASE_INSENSITIVE)
        val transferMatcher = transferPattern.matcher(fullText)
        if (transferMatcher.find()) {
            val amountStr = transferMatcher.group(1)?.replace(".", "")?.replace(",", ".") ?: "0"
            val merchant = "Transfer ke ${transferMatcher.group(2)?.trim()}"
            return ParsedTransaction(
                merchant = merchant,
                amount = amountStr.toDoubleOrNull() ?: 0.0,
                type = TransactionType.EXPENSE,
                suggestedCategoryName = "Lainnya"
            )
        }

        return null
    }
}
