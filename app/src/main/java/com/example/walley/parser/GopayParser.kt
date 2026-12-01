package com.example.walley.parser

import com.example.walley.model.TransactionType
import java.util.regex.Pattern

class GopayParser : AppNotificationParser {

    private val fallback = IndonesianBankParser("GoPay")

    override fun parse(title: String, text: String): ParsedTransaction? {
        val fullText = stripBalanceAndTrailingInfo("$title $text".trim())
        val lower = fullText.lowercase()

        // Format khas GoPay lama: "GoPay Rp 15.000 terpakai untuk GoRide"
        val gopayUsedPattern = Pattern.compile(
            "(?:gopay|bayar)\\s+$AMOUNT_REGEX\\s+(?:terpakai untuk|untuk|ke)\\s+(.+)",
            Pattern.CASE_INSENSITIVE
        )
        val usedMatcher = gopayUsedPattern.matcher(fullText)
        if (usedMatcher.find() && !lower.contains("terima") && !lower.contains("masuk") && !lower.contains("bertambah")) {
            val amount = parseIndonesianAmount(usedMatcher.group(1))
            if (amount > 0.0) {
                val merchant = cleanPartyName(usedMatcher.group(2), "GoPay Merchant")
                return ParsedTransaction(
                    merchant = merchant,
                    amount = amount,
                    type = TransactionType.EXPENSE,
                    suggestedCategoryName = guessExpenseCategory(merchant, fullText)
                )
            }
        }

        return fallback.parse(title, text)
    }
}
