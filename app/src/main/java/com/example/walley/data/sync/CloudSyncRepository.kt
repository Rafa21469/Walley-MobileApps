package com.example.walley.data.sync

import android.content.Context
import android.util.Log
import com.example.walley.data.local.AppPreferences
import com.example.walley.data.local.WalleySQLiteHelper
import com.example.walley.data.local.entity.CategoryBudgetEntity
import com.example.walley.data.repository.BudgetRepository
import com.example.walley.data.repository.CategoryRepository
import com.example.walley.model.CategorySyncAction
import com.example.walley.model.CustomCategory
import com.example.walley.model.BudgetLimits
import com.example.walley.model.BudgetSyncAction
import com.example.walley.data.local.entity.MerchantMappingEntity
import com.example.walley.data.local.entity.TransactionEntity
import com.example.walley.model.StorageMode
import com.example.walley.model.SyncState
import com.example.walley.util.RemoteTransaction
import com.example.walley.util.SyncPlan
import com.example.walley.util.TransactionSyncMerge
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

    // Lazy supaya tidak terjadi lingkaran inisialisasi dengan BudgetRepository.
    private val budgetRepository by lazy { BudgetRepository.getInstance(appContext) }
    private val categoryRepository by lazy { CategoryRepository.getInstance(appContext) }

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

            // 0. Batas anggaran (users/{uid}/settings/budget). Dijalankan lebih dulu dan terpisah,
            //    supaya kegagalan sinkron transaksi tidak ikut menahan batas anggaran.
            syncBudgetLimits(firestore, uid)
            syncCustomCategories(firestore, uid)

            // 1-2. Gabungkan transaksi cloud dan HP: versi terbaru (updatedAt) yang menang, dan tanda hapus
            //      di kedua sisi dihormati supaya transaksi yang dihapus tidak muncul lagi. Transaksi yang
            //      hanya ada di HP (misalnya dari mode lokal) diunggah, kecuali baru saja ganti akun.
            val remoteTxs = txCollection.get().await().documents.mapNotNull { it.toRemoteTransaction() }
            val plan = TransactionSyncMerge.plan(
                local = sqliteHelper.getAllTransactionsSnapshot(),
                tombstones = sqliteHelper.getTransactionTombstones(),
                remote = remoteTxs,
                pushLocalOnly = !isSwitchingAccount
            )
            applyPlanLocally(plan)
            pushPlan(firestore, uid, plan)
            val localOnlyTxs = plan.pushRemote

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

                val changed = mutableListOf<RemoteTransaction>()
                // Dokumen yang benar-benar dihapus dari cloud (cara lama sebelum ada tanda hapus).
                val removed = mutableListOf<String>()

                for (change in snapshot.documentChanges) {
                    when (change.type) {
                        DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                            change.document.toRemoteTransaction()?.let { changed.add(it) }
                        }
                        DocumentChange.Type.REMOVED -> {
                            removed.add(change.document.id)
                        }
                    }
                }

                if (changed.isNotEmpty() || removed.isNotEmpty()) {
                    syncScope.launch {
                        runCatching {
                            val plan = TransactionSyncMerge.plan(
                                local = sqliteHelper.getAllTransactionsSnapshot(),
                                tombstones = sqliteHelper.getTransactionTombstones(),
                                remote = changed,
                                pushLocalOnly = false
                            )
                            applyPlanLocally(plan.copy(deleteLocal = plan.deleteLocal + removed))
                            pushPlan(firestore, uid, plan)
                            val now = System.currentTimeMillis()
                            prefs.setLastSyncTimestamp(now)
                            _syncState.value = SyncState.Synced(now)
                        }.onFailure { Log.w(TAG, "Gagal menerapkan perubahan realtime: ${it.message}") }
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

    /** Memberi tanda hapus di cloud (dokumen tidak dibuang) supaya HP lain ikut menghapus dan tidak mengunggahnya lagi. */
    fun deleteTransactionAsync(id: String, deletedAt: Long) {
        val uid = currentAuthenticatedUid() ?: return
        val firestore = getFirestoreOrNull() ?: return
        syncScope.launch {
            try {
                firestore.collection(COLLECTION_USERS)
                    .document(uid)
                    .collection(COLLECTION_TRANSACTIONS)
                    .document(id)
                    .set(deletedMarker(id, deletedAt), SetOptions.merge())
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

    private fun budgetDocument(firestore: FirebaseFirestore, uid: String) =
        firestore.collection(COLLECTION_USERS)
            .document(uid)
            .collection(COLLECTION_SETTINGS)
            .document(DOC_BUDGET)

    /**
     * Menyelaraskan batas anggaran akun [uid] dengan cloud: cloud dipakai bila ada, batas HP milik
     * akun yang sama dikirim bila cloud belum punya, selain itu tetap kosong. Kegagalan hanya dicatat.
     */
    private suspend fun syncBudgetLimits(firestore: FirebaseFirestore, uid: String) {
        try {
            val snapshot = budgetDocument(firestore, uid).get().await()
            // Saat offline, "dokumen tidak ada" dari cache belum tentu benar: jangan menimpa cloud.
            if (!snapshot.exists() && snapshot.metadata.isFromCache) {
                Log.d(TAG, "Batas anggaran: cloud belum terjangkau, dilewati")
                return
            }
            val cloud = if (snapshot.exists()) snapshot.toBudgetLimits() else null
            when (val action = budgetRepository.applyCloudBudget(uid, cloud)) {
                is BudgetSyncAction.PushLocal -> {
                    budgetDocument(firestore, uid).set(action.limits.toFirestoreMap()).await()
                    Log.d(TAG, "Batas anggaran lokal dikirim ke cloud")
                }
                is BudgetSyncAction.UseCloud -> Log.d(TAG, "Batas anggaran diambil dari cloud")
                BudgetSyncAction.KeepEmpty -> Log.d(TAG, "Batas anggaran: belum ada di cloud maupun HP")
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Gagal sinkron batas anggaran: ${e.message}")
        }
    }

    /**
     * Mengirim batas anggaran [limits] milik [ownerUid] ke cloud di latar belakang.
     * Tidak melakukan apa pun bila akun yang sedang login bukan [ownerUid] (misalnya mode lokal).
     * Tanpa internet, Firestore menyimpan tulisan ini di antrean offline dan mengirimnya nanti.
     */
    fun pushBudgetLimitsAsync(ownerUid: String, limits: BudgetLimits) {
        val uid = currentAuthenticatedUid() ?: return
        if (uid != ownerUid) return
        val firestore = getFirestoreOrNull() ?: return
        syncScope.launch {
            try {
                budgetDocument(firestore, uid).set(limits.toFirestoreMap()).await()
            } catch (e: Throwable) {
                Log.w(TAG, "Gagal push batas anggaran: ${e.message}")
            }
        }
    }

    private fun categoriesDocument(firestore: FirebaseFirestore, uid: String) =
        firestore.collection(COLLECTION_USERS)
            .document(uid)
            .collection(COLLECTION_SETTINGS)
            .document(DOC_CATEGORIES)

    /** Sama seperti [syncBudgetLimits], untuk kategori kustom. Kegagalan hanya dicatat. */
    private suspend fun syncCustomCategories(firestore: FirebaseFirestore, uid: String) {
        try {
            val snapshot = categoriesDocument(firestore, uid).get().await()
            if (!snapshot.exists() && snapshot.metadata.isFromCache) {
                Log.d(TAG, "Kategori kustom: cloud belum terjangkau, dilewati")
                return
            }
            val cloud = if (snapshot.exists()) snapshot.toCustomCategories() else null
            when (val action = categoryRepository.applyCloudCategories(uid, cloud)) {
                is CategorySyncAction.PushLocal -> {
                    categoriesDocument(firestore, uid).set(customCategoriesMap(action.categories)).await()
                    Log.d(TAG, "Kategori kustom lokal dikirim ke cloud")
                }
                is CategorySyncAction.UseCloud -> Log.d(TAG, "Kategori kustom diambil dari cloud")
                CategorySyncAction.KeepEmpty -> Log.d(TAG, "Kategori kustom: belum ada")
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Gagal sinkron kategori kustom: ${e.message}")
        }
    }

    /** Mengirim daftar kategori kustom milik [ownerUid] ke cloud di latar belakang. */
    fun pushCustomCategoriesAsync(ownerUid: String, categories: List<CustomCategory>) {
        val uid = currentAuthenticatedUid() ?: return
        if (uid != ownerUid) return
        val firestore = getFirestoreOrNull() ?: return
        syncScope.launch {
            try {
                categoriesDocument(firestore, uid).set(customCategoriesMap(categories)).await()
            } catch (e: Throwable) {
                Log.w(TAG, "Gagal push kategori kustom: ${e.message}")
            }
        }
    }

    private fun customCategoriesMap(categories: List<CustomCategory>): Map<String, Any?> = mapOf(
        "items" to categories.map { mapOf("id" to it.id, "name" to it.name, "icon" to it.iconKey) },
        "updatedAt" to System.currentTimeMillis()
    )

    private fun DocumentSnapshot.toCustomCategories(): List<CustomCategory> =
        (get("items") as? List<*>)
            ?.mapNotNull { item ->
                val m = item as? Map<*, *> ?: return@mapNotNull null
                val id = (m["id"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val name = (m["name"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                CustomCategory(id = id, name = name, iconKey = (m["icon"] as? String) ?: "grid")
            }
            ?: emptyList()

    private fun BudgetLimits.toFirestoreMap(): Map<String, Any?> = mapOf(
        "monthlyLimit" to monthlyLimit,
        "categoryLimits" to categoryLimits,
        "monthlyHistory" to monthlyHistory,
        "updatedAt" to System.currentTimeMillis()
    )

    private fun DocumentSnapshot.toBudgetLimits(): BudgetLimits {
        val monthly = (get("monthlyLimit") as? Number)?.toDouble()
        val categories = (get("categoryLimits") as? Map<*, *>)
            ?.mapNotNull { (key, value) ->
                val name = key as? String ?: return@mapNotNull null
                val amount = (value as? Number)?.toDouble() ?: return@mapNotNull null
                name to amount
            }
            ?.toMap()
            ?: emptyMap()
        // Dokumen lama belum punya riwayat: dianggap kosong (riwayat memakai batas sekarang).
        val history = (get("monthlyHistory") as? Map<*, *>)
            ?.mapNotNull { (key, value) ->
                val month = key as? String ?: return@mapNotNull null
                val amount = (value as? Number)?.toDouble() ?: return@mapNotNull null
                month to amount
            }
            ?.toMap()
            ?: emptyMap()
        return BudgetLimits(monthlyLimit = monthly, categoryLimits = categories, monthlyHistory = history)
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
        // Pakai waktu ubah transaksi itu sendiri supaya perbandingan versi di HP dan cloud konsisten.
        "updatedAt" to (if (updatedAt > 0L) updatedAt else System.currentTimeMillis()),
        "deleted" to false
    )

    private fun deletedMarker(id: String, deletedAt: Long): Map<String, Any?> = mapOf(
        "id" to id,
        "deleted" to true,
        "updatedAt" to deletedAt
    )

    private fun DocumentSnapshot.toRemoteTransaction(): RemoteTransaction? {
        val tx = toTransactionEntity() ?: return null
        return RemoteTransaction(tx, deleted = getBoolean("deleted") ?: false)
    }

    /** Menerapkan hasil gabung ke SQLite HP. */
    private fun applyPlanLocally(plan: SyncPlan) {
        sqliteHelper.upsertTransactionsBatch(plan.upsertLocal)
        sqliteHelper.deleteTransactionsBatch(plan.deleteLocal)
        sqliteHelper.removeTransactionTombstones(plan.dropTombstones)
    }

    /** Mengirim transaksi yang lebih baru di HP dan tanda hapus yang belum sampai ke cloud. */
    private suspend fun pushPlan(firestore: FirebaseFirestore, uid: String, plan: SyncPlan) {
        val txCollection = firestore.collection(COLLECTION_USERS).document(uid).collection(COLLECTION_TRANSACTIONS)
        val writes = plan.pushRemote.map { it.id to it.toFirestoreMap() } +
            plan.markDeletedRemote.map { (id, at) -> id to deletedMarker(id, at) }
        writes.chunked(FIRESTORE_BATCH_LIMIT).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { (id, data) -> batch.set(txCollection.document(id), data, SetOptions.merge()) }
            batch.commit().await()
        }
    }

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
            note = noteVal,
            updatedAt = getLong("updatedAt") ?: 0L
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
        private const val COLLECTION_SETTINGS = "settings"
        private const val DOC_BUDGET = "budget"
        private const val DOC_CATEGORIES = "categories"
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
