package com.example.walley.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "merchant_mappings")
data class MerchantMappingEntity(
    @PrimaryKey
    val merchantNameNormalized: String,
    val categoryId: String,
    val categoryName: String,
    val lastUpdated: Long
)
