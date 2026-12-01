package com.example.walley.data.local.entity


data class TransactionEntity(
    val id: String,
    val merchant: String,
    val amount: Double,
    val type: String, // "EXPENSE" or "INCOME"
    val categoryId: String,
    val categoryName: String,
    val timestamp: Long,
    val dayGroup: String,
    val isAutoParsed: Boolean,
    val needsReview: Boolean,
    val sourceAppName: String? = null,
    val rawText: String? = null,
    val note: String? = null
)
