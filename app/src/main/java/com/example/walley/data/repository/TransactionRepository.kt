package com.example.walley.data.repository

import android.content.Context
import com.example.walley.data.local.WalleySQLiteHelper
import com.example.walley.data.local.entity.MerchantMappingEntity
import com.example.walley.data.local.entity.TransactionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/**
 * Semua akses database dijalankan di Dispatchers.IO supaya main thread
 * (yang menggambar animasi/UI) tidak pernah tertahan oleh disk I/O.
 */
class TransactionRepository(context: Context) {
    private val helper = WalleySQLiteHelper.getInstance(context)

    val allTransactions: StateFlow<List<TransactionEntity>> = helper.transactionsFlow

    suspend fun ensureLoaded() = withContext(Dispatchers.IO) {
        helper.ensureLoaded()
    }

    suspend fun insertTransaction(transaction: TransactionEntity) = withContext(Dispatchers.IO) {
        helper.insertTransaction(transaction)
    }

    suspend fun deleteTransaction(id: String) = withContext(Dispatchers.IO) {
        helper.deleteTransaction(id)
    }

    suspend fun saveMerchantCategoryMapping(merchantName: String, categoryId: String, categoryName: String) =
        withContext(Dispatchers.IO) {
            val mapping = MerchantMappingEntity(
                merchantNameNormalized = merchantName.lowercase().trim(),
                categoryId = categoryId,
                categoryName = categoryName,
                lastUpdated = System.currentTimeMillis()
            )
            helper.insertOrUpdateMapping(mapping)
        }

    suspend fun getCategoryForMerchant(merchantName: String): MerchantMappingEntity? =
        withContext(Dispatchers.IO) {
            helper.getMappingForMerchant(merchantName.lowercase().trim())
        }
}
