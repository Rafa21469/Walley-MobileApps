package com.example.walley.data.local.entity


data class MerchantMappingEntity(
    val merchantNameNormalized: String,
    val categoryId: String,
    val categoryName: String,
    val lastUpdated: Long
)
