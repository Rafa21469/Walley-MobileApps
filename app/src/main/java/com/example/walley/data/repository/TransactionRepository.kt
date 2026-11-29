package com.example.walley.data.repository

import com.example.walley.data.local.dao.MerchantMappingDao
import com.example.walley.data.local.dao.TransactionDao
import com.example.walley.data.local.entity.MerchantMappingEntity
import com.example.walley.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

class TransactionRepository(
    private val transactionDao: TransactionDao,
    private val merchantMappingDao: MerchantMappingDao
) {
    val allTransactions: Flow<List<TransactionEntity>> = transactionDao.getAllTransactions()
    val transactionsNeedingReview: Flow<List<TransactionEntity>> = transactionDao.getTransactionsNeedingReview()

    suspend fun insertTransaction(transaction: TransactionEntity) {
        transactionDao.insertTransaction(transaction)
    }

    suspend fun updateTransaction(transaction: TransactionEntity) {
        transactionDao.updateTransaction(transaction)
    }

    suspend fun deleteTransaction(id: String) {
        transactionDao.deleteTransactionById(id)
    }

    suspend fun saveMerchantCategoryMapping(merchantName: String, categoryId: String, categoryName: String) {
        val mapping = MerchantMappingEntity(
            merchantNameNormalized = merchantName.lowercase().trim(),
            categoryId = categoryId,
            categoryName = categoryName,
            lastUpdated = System.currentTimeMillis()
        )
        merchantMappingDao.insertOrUpdateMapping(mapping)
    }

    suspend fun getCategoryForMerchant(merchantName: String): MerchantMappingEntity? {
        return merchantMappingDao.getMappingForMerchant(merchantName.lowercase().trim())
    }
}
