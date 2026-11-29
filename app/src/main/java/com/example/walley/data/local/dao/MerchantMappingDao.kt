package com.example.walley.data.local.dao

import androidx.room.*
import com.example.walley.data.local.entity.MerchantMappingEntity

@Dao
interface MerchantMappingDao {
    @Query("SELECT * FROM merchant_mappings WHERE merchantNameNormalized = :merchantName LIMIT 1")
    suspend fun getMappingForMerchant(merchantName: String): MerchantMappingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateMapping(mapping: MerchantMappingEntity)
}
