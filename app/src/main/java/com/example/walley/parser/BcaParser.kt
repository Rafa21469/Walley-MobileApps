package com.example.walley.parser

import com.example.walley.model.TransactionType
import java.util.regex.Pattern

class BcaParser : AppNotificationParser {

    private val fallback = IndonesianBankParser("BCA")

    override fun parse(title: String, text: String): ParsedTransaction? {
        val fullText = stripBalanceAndTrailingInfo("$title $text".trim())

        // Format khas QRIS BCA: "QRIS Rp 45.500 ke INDOMARET DEMANGAN"
        val qrisPattern = Pattern.compile("qris\\s+$AMOUNT_REGEX\\s+ke\\s+(.+)", Pattern.CASE_INSENSITIVE)
        val qrisMatcher = qrisPattern.matcher(fullText)
        if (qrisMatcher.find()) {
            val amount = parseIndonesianAmount(qrisMatcher.group(1))
            if (amount > 0.0) {
                val merchant = cleanPartyName(qrisMatcher.group(2), "QRIS BCA")
                return ParsedTransaction(
                    merchant = merchant,
                    amount = amount,
                    type = TransactionType.EXPENSE,
                    suggestedCategoryName = guessExpenseCategory(merchant, fullText).let {
                        if (it == "Lainnya") "Belanja" else it
                    }
                )
            }
        }

        // Format khas m-Transfer BCA keluar: "m-Transfer Rp 500.000 ke Budi"
        val transferPattern = Pattern.compile("transfer\\s+$AMOUNT_REGEX\\s+ke\\s+(.+)", Pattern.CASE_INSENSITIVE)
        val transferMatcher = transferPattern.matcher(fullText)
        if (transferMatcher.find()) {
            val amount = parseIndonesianAmount(transferMatcher.group(1))
            if (amount > 0.0) {
                val merchant = "Transfer ke ${cleanPartyName(transferMatcher.group(2), "BCA")}"
                return ParsedTransaction(
                    merchant = merchant,
                    amount = amount,
                    type = TransactionType.EXPENSE,
                    suggestedCategoryName = "Lainnya"
                )
            }
        }

        // Mutasi CR/DB BCA mobile, myBCA, blu by BCA ditangani otomatis oleh fallback
        return fallback.parse(title, text)
    }
}
