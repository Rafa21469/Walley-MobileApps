package com.example.walley.model

data class Transaction(
    val id: String,
    val merchant: String,
    val amount: Double,
    val type: TransactionType,
    val categoryId: String,
    val categoryName: String,
    val dateFormatted: String, // e.g. "14.30"
    val dayGroup: String, // e.g. "Hari ini", "Kemarin", "Sen, 13 Nov 2026"
    val isAutoParsed: Boolean,
    val needsReview: Boolean,
    val sourceAppName: String? = null,
    val rawText: String? = null,
    val note: String? = null,
    val timestamp: Long = 0L
)
