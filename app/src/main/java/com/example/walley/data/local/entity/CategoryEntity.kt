package com.example.walley.data.local.entity


data class CategoryEntity(
    val id: String,
    val name: String,
    val iconName: String,
    val colorHex: String,
    val isIncome: Boolean = false
)
