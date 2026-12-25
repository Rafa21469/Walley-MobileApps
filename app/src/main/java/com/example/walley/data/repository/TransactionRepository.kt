package com.example.walley.data.repository

import android.content.Context
import com.example.walley.data.local.WalleySQLiteHelper
import com.example.walley.data.local.entity.CategoryBudgetEntity
import com.example.walley.data.local.entity.MerchantMappingEntity
import com.example.walley.data.local.entity.TransactionEntity
import com.example.walley.data.sync.CloudSyncRepository
import com.example.walley.notification.BudgetAlertManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/**
 * Semua akses database dijalankan di Dispatchers.IO supaya main thread
 * (yang menggambar animasi/UI) tidak pernah tertahan oleh disk I/O.
 * Jika pengguna login dengan Google, perubahan juga disinkronkan ke Cloud Firestore.
 */
class TransactionRepository(context: Context) {
    private val helper = WalleySQLiteHelper.getInstance(context)
    private val cloudSync = CloudSyncRepository.getInstance(context)
    private val budgetAlerts = BudgetAlertManager.getInstance(context)

    val allTransactions: StateFlow<List<TransactionEntity>> = helper.transactionsFlow
    val categoryBudgets: StateFlow<List<CategoryBudgetEntity>> = helper.categoryBudgetsFlow

    suspend fun ensureLoaded() = withContext(Dispatchers.IO) {
        helper.ensureLoaded()
    }

    suspend fun getAllTransactionsSnapshot(): List<TransactionEntity> = withContext(Dispatchers.IO) {
        helper.getAllTransactionsSnapshot()
    }

    /** Menyimpan transaksi baru atau hasil edit; waktu ubahnya dicatat untuk sinkron. */
    suspend fun insertTransaction(transaction: TransactionEntity) = withContext(Dispatchers.IO) {
        val stamped = transaction.copy(updatedAt = System.currentTimeMillis())
        helper.insertTransaction(stamped)
        cloudSync.pushTransactionAsync(stamped)
        // Periksa batas anggaran setelah pengeluaran yang sudah dikonfirmasi tersimpan.
        if (stamped.type == "EXPENSE" && !stamped.needsReview) {
            budgetAlerts.checkAndNotify()
        }
    }

    /** Menghapus transaksi; di cloud diberi tanda hapus supaya tidak muncul lagi di HP mana pun. */
    suspend fun deleteTransaction(id: String) = withContext(Dispatchers.IO) {
        val deletedAt = System.currentTimeMillis()
        helper.deleteTransaction(id, deletedAt)
        cloudSync.deleteTransactionAsync(id, deletedAt)
    }

    suspend fun saveCategoryBudget(categoryName: String, limitAmount: Double) = withContext(Dispatchers.IO) {
        helper.insertOrUpdateCategoryBudget(categoryName, limitAmount)
        cloudSync.pushCategoryBudgetAsync(categoryName, limitAmount)
    }

    suspend fun deleteCategoryBudget(categoryName: String) = withContext(Dispatchers.IO) {
        helper.deleteCategoryBudget(categoryName)
        cloudSync.deleteCategoryBudgetAsync(categoryName)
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
            cloudSync.pushMerchantMappingAsync(mapping)
        }

    /**
     * Memindahkan semua transaksi dan pemetaan merchant berkategori [fromName] ke kategori [toName]
     * (dipakai saat kategori kustom dihapus). Perubahan juga dikirim ke cloud untuk akun Google.
     * Mengembalikan jumlah transaksi yang dipindah.
     */
    suspend fun reassignCategory(fromName: String, toId: String, toName: String): Int = withContext(Dispatchers.IO) {
        val moved = helper.getAllTransactionsSnapshot()
            .filter { it.categoryName.equals(fromName, ignoreCase = true) }
            .map { it.copy(categoryId = toId, categoryName = toName, updatedAt = System.currentTimeMillis()) }
        if (moved.isNotEmpty()) {
            helper.upsertTransactionsBatch(moved)
            moved.forEach { cloudSync.pushTransactionAsync(it) }
        }
        helper.getAllMerchantMappingsSnapshot()
            .filter { it.categoryName.equals(fromName, ignoreCase = true) }
            .forEach { mapping ->
                val updated = mapping.copy(categoryId = toId, categoryName = toName, lastUpdated = System.currentTimeMillis())
                helper.insertOrUpdateMapping(updated)
                cloudSync.pushMerchantMappingAsync(updated)
            }
        moved.size
    }

    suspend fun getCategoryForMerchant(merchantName: String): MerchantMappingEntity? =
        withContext(Dispatchers.IO) {
            helper.getMappingForMerchant(merchantName.lowercase().trim())
        }
}
