package com.example.walley.model

data class CategoryBudget(
    val categoryName: String,
    val spent: Double,
    val limit: Double
) {
    val percentage: Float get() = if (limit > 0) (spent / limit).toFloat() else 0f
    val isWarning: Boolean get() = percentage >= 0.8f
}
