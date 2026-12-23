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
    val note: String? = null,
    /** Waktu terakhir transaksi dibuat atau diubah (millis), dipakai untuk memilih versi terbaru saat sinkron. 0 = data lama. */
    val updatedAt: Long = 0L
)
