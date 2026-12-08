package com.example.walley.data.sync

import android.content.Context
import android.util.Log
import com.example.walley.data.local.AppPreferences
import com.example.walley.data.local.WalleySQLiteHelper
import com.example.walley.data.local.entity.CategoryBudgetEntity
import com.example.walley.data.local.entity.MerchantMappingEntity
import com.example.walley.data.local.entity.TransactionEntity
import com.example.walley.model.StorageMode
import com.example.walley.model.SyncState
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest

class CloudSyncRepository private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val sqliteHelper = WalleySQLiteHelper.getInstance(appContext)
    private val prefs = AppPreferences(appContext)
    private val syncScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _syncState = MutableStateFlow<SyncState>(initialSyncState())
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    @Volatile
    private var activeUid: String? = null

    @Volatile
    private var transactionsListener: ListenerRegistration? = null

    private fun initialSyncState(): SyncState {
        return when (prefs.getStorageMode()) {
            StorageMode.LOCAL -> SyncState.LocalOnly
            StorageMode.GOOGLE_CLOUD -> {
                val last = prefs.getLastSyncTimestamp()
                if (last > 0L) SyncState.Synced(last) else SyncState.Idle
            }
        }
    }

    private fun getFirestoreOrNull(): FirebaseFirestore? {
        if (FirebaseApp.getApps(appContext).isEmpty()) return null
        return runCatching { FirebaseFirestore.getInstance() }.getOrNull()
    }

    private fun currentAuthenticatedUid(): String? {
        if (prefs.getStorageMode() != StorageMode.GOOGLE_CLOUD) return null
        if (FirebaseApp.getApps(appContext).isEmpty()) return null
        return activeUid ?: runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
    }

    suspend fun clearLocalUserData() = withContext(Dispatchers.IO) {
        sqliteHelper.clearUserDataAndResetDefaults()
        prefs.setLastAccountUid(null)
        prefs.setLastSyncTimestamp(0L)
    }

    suspend fun startSyncForUser(uid: String) = withContext(Dispatchers.IO) {
        val firestore = getFirestoreOrNull() ?: run {
            _syncState.value = SyncState.Error("Firebase belum dikonfigurasi")
            return@withContext
        }

        // Jika berpindah ke akun Google yang berbeda dari pemilik data lokal sebelumnya,
        // bersihkan data lokal terlebih dahulu agar data akun lama tidak tercampur ke akun baru.
        val previousUid = prefs.getLastAccountUid()
        val isSwitchingAccount = previousUid != null && previousUid != uid
        if (isSwitchingAccount) {
            stopRealtimeSync(markLocalOnly = false)
            sqliteHelper.clearUserDataAndResetDefaults()
        }

        activeUid = uid
        prefs.setLastAccountUid(uid)
        _syncState.value = SyncState.Syncing

        try {
            val userDoc = firestore.collection(COLLECTION_USERS).document(uid)
            val txCollection = userDoc.collection(COLLECTION_TRANSACTIONS)
            val mappingCollection = userDoc.collection(COLLECTION_MERCHANT_MAPPINGS)
            val budgetCollection = userDoc.collection(COLLECTION_CATEGORY_BUDGETS)

            // 1. Pull remote transactions & merge into local SQLite
            val remoteTxSnapshot = txCollection.get().await()
            val remoteTxs = remoteTxSnapshot.documents.mapNotNull { it.toTransactionEntity() }
            val remoteTxIds = remoteTxs.map { it.id }.toSet()

            if (remoteTxs.isNotEmpty()) {
                sqliteHelper.upsertTransactionsBatch(remoteTxs)
            }

            // 2. Push any local-only transactions to Firestore so history from Local mode is preserved
            //    (skipped if we just switched accounts and cleared local data)
            val localTxs = sqliteHelper.getAllTransactionsSnapshot()
            val localOnlyTxs = if (isSwitchingAccount) emptyList() else localTxs.filter { it.id !in remoteTxIds }
            localOnlyTxs.chunked(FIRESTORE_BATCH_LIMIT).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { tx ->
                    batch.set(txCollection.document(tx.id), tx.toFirestoreMap(), SetOptions.merge())
                }
                batch.commit().await()
            }

            // 3. Pull & merge merchant category mappings
            val remoteMappingsSnapshot = mappingCollection.get().await()
            val remoteMappings = remoteMappingsSnapshot.documents.mapNotNull { it.toMerchantMappingEntity() }
            val remoteMappingKeys = remoteMappings.map { it.merchantNameNormalized }.toSet()

            if (remoteMappings.isNotEmpty()) {
                sqliteHelper.upsertMerchantMappingsBatch(remoteMappings)
            }

            val localMappings = sqliteHelper.getAllMerchantMappingsSnapshot()
            val localOnlyMappings = if (isSwitchingAccount) emptyList() else localMappings.filter { it.merchantNameNormalized !in remoteMappingKeys }
            localOnlyMappings.chunked(FIRESTORE_BATCH_LIMIT).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { mapping ->
                    val docId = hashKey(mapping.merchantNameNormalized)
                    batch.set(mappingCollection.document(docId), mapping.toFirestoreMap(), SetOptions.merge())
                }
                batch.commit().await()
            }

            // 4. Pull or initialize category budgets per user
            val remoteBudgetsSnapshot = budgetCollection.get().await()
            val remoteBudgets = remoteBudgetsSnapshot.documents.mapNotNull { it.toCategoryBudgetEntity() }
            if (remoteBudgets.isNotEmpty()) {
                sqliteHelper.replaceCategoryBudgets(remoteBudgets)
            } else {
                val localBudgets = sqliteHelper.getAllCategoryBudgetsSnapshot()
                localBudgets.chunked(FIRESTORE_BATCH_LIMIT).forEach { chunk ->
                    val batch = firestore.batch()
                    chunk.forEach { budget ->
                        val docId = hashKey(budget.categoryName.lowercase().trim())
                        batch.set(budgetCollection.document(docId), budget.toFirestoreMap(), SetOptions.merge())
                    }
                    batch.commit().await()
                }
            }

            // 5. Attach real-time listener for ongoing multi-device sync
            attachRealtimeListener(firestore, uid)

            val now = System.currentTimeMillis()
            prefs.setLastSyncTimestamp(now)
            _syncState.value = SyncState.Synced(now)
            Log.d(TAG, "Sinkronisasi selesai: ${remoteTxs.size} dari cloud, ${localOnlyTxs.size} diunggah")
        } catch (e: Throwable) {
            Log.e(TAG, "Gagal menyinkronkan ke Firestore: ${e.message}", e)
            _syncState.value = SyncState.Error("Gagal menyinkronkan data. Periksa koneksi internet.")
        }
    }

    private fun attachRealtimeListener(firestore: FirebaseFirestore, uid: String) {
        transactionsListener?.remove()
        transactionsListener = firestore
            .collection(COLLECTION_USERS)
            .document(uid)
            .collection(COLLECTION_TRANSACTIONS)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Listener Firestore error: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot == null || snapshot.metadata.hasPendingWrites()) return@addSnapshotListener

                val toUpsert = mutableListOf<TransactionEntity>()
                val toDelete = mutableListOf<String>()

                for (change in snapshot.documentChanges) {
                    when (change.type) {
                        DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                            change.document.toTransactionEntity()?.let { toUpsert.add(it) }
                        }
                        DocumentChange.Type.REMOVED -> {
                            toDelete.add(change.document.id)
                        }
                    }
                }

                if (toUpsert.isNotEmpty() || toDelete.isNotEmpty()) {
                    syncScope.launch {
                        if (toUpsert.isNotEmpty()) {
                            sqliteHelper.upsertTransactionsBatch(toUpsert)
                        }
                        if (toDelete.isNotEmpty()) {
                            sqliteHelper.deleteTransactionsBatch(toDelete)
                        }
                        val now = System.currentTimeMillis()
                        prefs.setLastSyncTimestamp(now)
                        _syncState.value = SyncState.Synced(now)
                    }
                }
            }
    }

    fun stopRealtimeSync(markLocalOnly: Boolean = true) {
        transactionsListener?.remove()
        transactionsListener = null
        activeUid = null
        if (markLocalOnly) {
            _syncState.value = SyncState.LocalOnly
        }
    }

    fun pushTransactionAsync(tx: TransactionEntity) {
        val uid = currentAuthenticatedUid() ?: return
        val firestore = getFirestoreOrNull() ?: return
        syncScope.launch {
            try {
                firestore.collection(COLLECTION_USERS)
                    .document(uid)
                    .collection(COLLECTION_TRANSACTIONS)
                    .document(tx.id)
                    .set(tx.toFirestoreMap(), SetOptions.merge())
                    .await()
                val now = System.currentTimeMillis()
                prefs.setLastSyncTimestamp(now)
                _syncState.value = SyncState.Synced(now)
            } catch (e: Throwable) {
                Log.w(TAG, "Gagal push transaksi ${tx.id}: ${e.message}")
            }
        }
    }

    fun deleteTransactionAsync(id: String) {
        val uid = currentAuthenticatedUid() ?: return
        val firestore = getFirestoreOrNull() ?: return
        syncScope.launch {
            try {
                firestore.collection(COLLECTION_USERS)
                    .document(uid)
                    .collection(COLLECTION_TRANSACTIONS)
                    .document(id)
                    .delete()
                    .await()
                val now = System.currentTimeMillis()
                prefs.setLastSyncTimestamp(now)
                _syncState.value = SyncState.Synced(now)
            } catch (e: Throwable) {
                Log.w(TAG, "Gagal hapus transaksi $id di cloud: ${e.message}")
            }
        }
    }

    fun pushMerchantMappingAsync(mapping: MerchantMappingEntity) {
        val uid = currentAuthenticatedUid() ?: return
        val firestore = getFirestoreOrNull() ?: return
        syncScope.launch {
            try {
                val docId = hashKey(mapping.merchantNameNormalized)
                firestore.collection(COLLECTION_USERS)
                    .document(uid)
                    .collection(COLLECTION_MERCHANT_MAPPINGS)
                    .document(docId)
                    .set(mapping.toFirestoreMap(), SetOptions.merge())
                    .await()
            } catch (e: Throwable) {
                Log.w(TAG, "Gagal push merchant mapping: ${e.message}")
            }
        }
    }

    fun pushCategoryBudgetAsync(categoryName: String, limitAmount: Double) {
        val uid = currentAuthenticatedUid() ?: return
        val firestore = getFirestoreOrNull() ?: return
        val budget = CategoryBudgetEntity(categoryName = categoryName, limitAmount = limitAmount)
        syncScope.launch {
            try {
                val docId = hashKey(categoryName.lowercase().trim())
                firestore.collection(COLLECTION_USERS)
                    .document(uid)
                    .collection(COLLECTION_CATEGORY_BUDGETS)
                    .document(docId)
                    .set(budget.toFirestoreMap(), SetOptions.merge())
                    .await()
            } catch (e: Throwable) {
                Log.w(TAG, "Gagal push anggaran kategori $categoryName: ${e.message}")
            }
        }
    }

    fun deleteCategoryBudgetAsync(categoryName: String) {
        val uid = currentAuthenticatedUid() ?: return
        val firestore = getFirestoreOrNull() ?: return
        syncScope.launch {
            try {
                val docId = hashKey(categoryName.lowercase().trim())
                firestore.collection(COLLECTION_USERS)
                    .document(uid)
                    .collection(COLLECTION_CATEGORY_BUDGETS)
                    .document(docId)
                    .delete()
                    .await()
            } catch (e: Throwable) {
                Log.w(TAG, "Gagal hapus anggaran kategori $categoryName di cloud: ${e.message}")
            }
        }
    }

    private fun TransactionEntity.toFirestoreMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "merchant" to merchant,
        "amount" to amount,
        "type" to type,
        "categoryId" to categoryId,
        "categoryName" to categoryName,
        "timestamp" to timestamp,
        "dayGroup" to dayGroup,
        "isAutoParsed" to isAutoParsed,
        "needsReview" to needsReview,
        "sourceAppName" to sourceAppName,
        "note" to note,
        "updatedAt" to System.currentTimeMillis()
    )

    private fun DocumentSnapshot.toTransactionEntity(): TransactionEntity? {
        val idVal = getString("id") ?: id
        val merchantVal = getString("merchant") ?: return null
        val amountVal = getDouble("amount") ?: 0.0
        val typeVal = getString("type") ?: "EXPENSE"
        val categoryIdVal = getString("categoryId") ?: "cat_6"
        val categoryNameVal = getString("categoryName") ?: "Lainnya"
        val timestampVal = getLong("timestamp") ?: System.currentTimeMillis()
        val dayGroupVal = getString("dayGroup") ?: "Hari ini"
        val isAutoParsedVal = getBoolean("isAutoParsed") ?: false
        val needsReviewVal = getBoolean("needsReview") ?: false
        val sourceAppNameVal = getString("sourceAppName")
        val noteVal = getString("note")

        return TransactionEntity(
            id = idVal,
            merchant = merchantVal,
            amount = amountVal,
            type = typeVal,
            categoryId = categoryIdVal,
            categoryName = categoryNameVal,
            timestamp = timestampVal,
            dayGroup = dayGroupVal,
            isAutoParsed = isAutoParsedVal,
            needsReview = needsReviewVal,
            sourceAppName = sourceAppNameVal,
            rawText = null,
            note = noteVal
        )
    }

    private fun MerchantMappingEntity.toFirestoreMap(): Map<String, Any?> = mapOf(
        "merchantNameNormalized" to merchantNameNormalized,
        "categoryId" to categoryId,
        "categoryName" to categoryName,
        "lastUpdated" to lastUpdated
    )

    private fun DocumentSnapshot.toMerchantMappingEntity(): MerchantMappingEntity? {
        val key = getString("merchantNameNormalized") ?: return null
        val categoryId = getString("categoryId") ?: return null
        val categoryName = getString("categoryName") ?: return null
        val lastUpdated = getLong("lastUpdated") ?: System.currentTimeMillis()
        return MerchantMappingEntity(
            merchantNameNormalized = key,
            categoryId = categoryId,
            categoryName = categoryName,
            lastUpdated = lastUpdated
        )
    }

    private fun CategoryBudgetEntity.toFirestoreMap(): Map<String, Any?> = mapOf(
        "categoryName" to categoryName,
        "limitAmount" to limitAmount,
        "updatedAt" to System.currentTimeMillis()
    )

    private fun DocumentSnapshot.toCategoryBudgetEntity(): CategoryBudgetEntity? {
        val name = getString("categoryName") ?: return null
        val limit = getDouble("limitAmount") ?: return null
        return CategoryBudgetEntity(
            categoryName = name,
            limitAmount = limit
        )
    }

    private fun hashKey(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    companion object {
        private const val TAG = "CloudSyncRepo"
        private const val COLLECTION_USERS = "users"
        private const val COLLECTION_TRANSACTIONS = "transactions"
        private const val COLLECTION_MERCHANT_MAPPINGS = "merchant_mappings"
        private const val COLLECTION_CATEGORY_BUDGETS = "category_budgets"
        private const val FIRESTORE_BATCH_LIMIT = 400

        @Volatile
        private var INSTANCE: CloudSyncRepository? = null

        fun getInstance(context: Context): CloudSyncRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: CloudSyncRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
