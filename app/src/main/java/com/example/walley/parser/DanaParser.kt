package com.example.walley.parser

import com.example.walley.model.TransactionType
import java.util.regex.Pattern

class DanaParser : AppNotificationParser {

    private val fallback = IndonesianBankParser("DANA")

    override fun parse(title: String, text: String): ParsedTransaction? {
        val fullText = stripBalanceAndTrailingInfo("$title $text".trim())
        val lower = fullText.lowercase()

        if (lower.contains("otp") || (lower.contains("promo") && !lower.contains("berhasil"))) {
            return null
        }

        // Format khas DANA: "Pembayaran Rp 24.000 ke Kopi Janji Jiwa berhasil"
        val paymentPattern = Pattern.compile("pembayaran\\s+$AMOUNT_REGEX\\s+ke\\s+(.+)", Pattern.CASE_INSENSITIVE)
        val matcher = paymentPattern.matcher(fullText)
        if (matcher.find()) {
            val amount = parseIndonesianAmount(matcher.group(1))
            if (amount > 0.0) {
                val merchant = cleanPartyName(matcher.group(2), "Merchant DANA")
                return ParsedTransaction(
                    merchant = merchant,
                    amount = amount,
                    type = TransactionType.EXPENSE,
                    suggestedCategoryName = guessExpenseCategory(merchant, fullText)
                )
            }
        }

        // Format khas DANA transfer masuk: "Transfer Rp 50.000 dari Budi"
        val transferInPattern = Pattern.compile("transfer\\s+$AMOUNT_REGEX\\s+dari\\s+(.+)", Pattern.CASE_INSENSITIVE)
        val matcherIn = transferInPattern.matcher(fullText)
        if (matcherIn.find()) {
            val amount = parseIndonesianAmount(matcherIn.group(1))
            if (amount > 0.0) {
                val merchant = "Transfer dari ${cleanPartyName(matcherIn.group(2), "DANA")}"
                return ParsedTransaction(
                    merchant = merchant,
                    amount = amount,
                    type = TransactionType.INCOME,
                    suggestedCategoryName = "Pemasukan"
                )
            }
        }

        return fallback.parse(title, text)
    }
}
