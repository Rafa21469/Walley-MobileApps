package com.example.walley.parser

import com.example.walley.model.TransactionType

data class ParsedTransaction(
    val merchant: String,
    val amount: Double,
    val type: TransactionType,
    val suggestedCategoryName: String = "Lainnya",
    val success: Boolean = true
)

interface AppNotificationParser {
    fun parse(title: String, text: String): ParsedTransaction?
}
