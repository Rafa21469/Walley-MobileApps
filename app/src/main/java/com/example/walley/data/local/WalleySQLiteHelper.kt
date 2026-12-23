package com.example.walley.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.walley.data.local.entity.AppSourceEntity
import com.example.walley.data.local.entity.CategoryBudgetEntity
import com.example.walley.data.local.entity.MerchantMappingEntity
import com.example.walley.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class WalleySQLiteHelper private constructor(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    private val _transactionsFlow = MutableStateFlow<List<TransactionEntity>>(emptyList())
    val transactionsFlow: StateFlow<List<TransactionEntity>> = _transactionsFlow.asStateFlow()

    private val _appSourcesFlow = MutableStateFlow<List<AppSourceEntity>>(emptyList())
    val appSourcesFlow: StateFlow<List<AppSourceEntity>> = _appSourcesFlow.asStateFlow()

    private val _categoryBudgetsFlow = MutableStateFlow<List<CategoryBudgetEntity>>(emptyList())
    val categoryBudgetsFlow: StateFlow<List<CategoryBudgetEntity>> = _categoryBudgetsFlow.asStateFlow()

    @Volatile
    private var isLoaded = false

    /**
     * Memuat data awal dari disk. JANGAN panggil dari main thread —
     * repository memanggil ini di Dispatchers.IO.
     */
    fun ensureLoaded() {
        if (isLoaded) return
        synchronized(this) {
            if (isLoaded) return
            refreshTransactions()
            refreshAppSources()
            refreshCategoryBudgets()
            isLoaded = true
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE transactions (
                id TEXT PRIMARY KEY,
                merchant TEXT NOT NULL,
                amount REAL NOT NULL,
                type TEXT NOT NULL,
                categoryId TEXT NOT NULL,
                categoryName TEXT NOT NULL,
                timestamp INTEGER NOT NULL,
                dayGroup TEXT NOT NULL,
                isAutoParsed INTEGER NOT NULL,
                needsReview INTEGER NOT NULL,
                sourceAppName TEXT,
                rawText TEXT,
                note TEXT,
                updatedAt INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        createDeletedTransactionsTable(db)

        db.execSQL(
            """
            CREATE TABLE merchant_mappings (
                merchantNameNormalized TEXT PRIMARY KEY,
                categoryId TEXT NOT NULL,
                categoryName TEXT NOT NULL,
                lastUpdated INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE app_sources (
                packageName TEXT PRIMARY KEY,
                appName TEXT NOT NULL,
                category TEXT NOT NULL,
                isEnabled INTEGER NOT NULL,
                lastReadNotificationTime INTEGER
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE category_budgets (
                categoryName TEXT PRIMARY KEY,
                limitAmount REAL NOT NULL
            )
            """.trimIndent()
        )

        // Seed default app sources (all supported Indonesian e-wallets & banks)
        seedDefaultAppSources(db)
        // Seed default category budgets
        seedDefaultCategoryBudgets(db)
    }

    private fun seedDefaultAppSources(db: SQLiteDatabase) {
        val defaultSources = listOf(
            // Email (Pemasukan Transfer Bank via Gmail)
            Triple("gmail", "Gmail (Transfer Bank)", "EMAIL"),
            // E-Wallets
            Triple("gopay", "GoPay", "E_WALLET"),
            Triple("dana", "DANA", "E_WALLET"),
            Triple("shopeepay", "ShopeePay", "E_WALLET"),
            Triple("ovo", "OVO", "E_WALLET"),
            Triple("linkaja", "LinkAja", "E_WALLET"),
            // Mobile Banking & Digital Banks
            Triple("bca", "BCA / myBCA", "M_BANKING"),
            Triple("mandiri", "Livin' by Mandiri", "M_BANKING"),
            Triple("bni", "BNI / wondr", "M_BANKING"),
            Triple("seabank", "SeaBank", "M_BANKING"),
            Triple("bri", "BRImo", "M_BANKING"),
            Triple("jago", "Bank Jago", "M_BANKING"),
            Triple("bsi", "BSI / BYOND", "M_BANKING"),
            Triple("cimb", "OCTO Mobile", "M_BANKING"),
            Triple("permata", "PermataME", "M_BANKING"),
            Triple("jenius", "Jenius", "M_BANKING"),
            Triple("neobank", "neobank", "M_BANKING"),
            Triple("allo", "Allo Bank", "M_BANKING"),
            Triple("superbank", "Superbank", "M_BANKING"),
            Triple("krom", "Krom Bank", "M_BANKING")
        )
        defaultSources.forEach { (id, appName, category) ->
            val cv = ContentValues().apply {
                put("packageName", id)
                put("appName", appName)
                put("category", category)
                put("isEnabled", 1)
            }
            db.insertWithOnConflict("app_sources", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
        }
    }

    private fun seedDefaultCategoryBudgets(db: SQLiteDatabase) {
        val defaultBudgets = listOf(
            "Belanja" to 800000.0,
            "Transport" to 500000.0,
            "Hiburan" to 300000.0
        )
        defaultBudgets.forEach { (catName, limit) ->
            val cv = ContentValues().apply {
                put("categoryName", catName)
                put("limitAmount", limit)
            }
            db.insertWithOnConflict("category_budgets", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            // Pertahankan tabel transactions & merchant_mappings, perbarui daftar app_sources
            db.execSQL("DELETE FROM app_sources")
            seedDefaultAppSources(db)
        }
        if (oldVersion < 3) {
            // Tambahkan sumber Gmail tanpa mereset pengaturan sumber lain milik pengguna
            val cv = ContentValues().apply {
                put("packageName", "gmail")
                put("appName", "Gmail (Transfer Bank)")
                put("category", "EMAIL")
                put("isEnabled", 1)
            }
            db.insertWithOnConflict("app_sources", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
        }
        if (oldVersion < 4) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS category_budgets (
                    categoryName TEXT PRIMARY KEY,
                    limitAmount REAL NOT NULL
                )
                """.trimIndent()
            )
            seedDefaultCategoryBudgets(db)
        }
        if (oldVersion < 5) {
            db.execSQL("DELETE FROM category_budgets WHERE LOWER(TRIM(categoryName)) = 'makan & minum'")
        }
        if (oldVersion < 6) {
            // Sinkron: waktu ubah per transaksi dan tanda hapus, supaya transaksi yang dihapus tidak muncul lagi.
            db.execSQL("ALTER TABLE transactions ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
            createDeletedTransactionsTable(db)
        }
    }

    private fun createDeletedTransactionsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS deleted_transactions (
                id TEXT PRIMARY KEY,
                deletedAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    // Transactions Operations
    fun refreshTransactions() {
        val list = mutableListOf<TransactionEntity>()
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT * FROM transactions ORDER BY timestamp DESC", null)
        cursor.use { c ->
            while (c.moveToNext()) {
                list.add(
                    TransactionEntity(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        merchant = c.getString(c.getColumnIndexOrThrow("merchant")),
                        amount = c.getDouble(c.getColumnIndexOrThrow("amount")),
                        type = c.getString(c.getColumnIndexOrThrow("type")),
                        categoryId = c.getString(c.getColumnIndexOrThrow("categoryId")),
                        categoryName = c.getString(c.getColumnIndexOrThrow("categoryName")),
                        timestamp = c.getLong(c.getColumnIndexOrThrow("timestamp")),
                        dayGroup = c.getString(c.getColumnIndexOrThrow("dayGroup")),
                        isAutoParsed = c.getInt(c.getColumnIndexOrThrow("isAutoParsed")) == 1,
                        needsReview = c.getInt(c.getColumnIndexOrThrow("needsReview")) == 1,
                        sourceAppName = c.getString(c.getColumnIndexOrThrow("sourceAppName")),
                        rawText = c.getString(c.getColumnIndexOrThrow("rawText")),
                        note = c.getString(c.getColumnIndexOrThrow("note")),
                        updatedAt = c.getLong(c.getColumnIndexOrThrow("updatedAt"))
                    )
                )
            }
        }
        _transactionsFlow.value = list
    }

    fun insertTransaction(tx: TransactionEntity) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("id", tx.id)
            put("merchant", tx.merchant)
            put("amount", tx.amount)
            put("type", tx.type)
            put("categoryId", tx.categoryId)
            put("categoryName", tx.categoryName)
            put("timestamp", tx.timestamp)
            put("dayGroup", tx.dayGroup)
            put("isAutoParsed", if (tx.isAutoParsed) 1 else 0)
            put("needsReview", if (tx.needsReview) 1 else 0)
            put("sourceAppName", tx.sourceAppName)
            put("rawText", tx.rawText)
            put("note", tx.note)
            put("updatedAt", tx.updatedAt)
        }
        db.insertWithOnConflict("transactions", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        // Transaksi yang dibuat ulang dengan id yang sama tidak lagi dianggap terhapus.
        db.delete("deleted_transactions", "id = ?", arrayOf(tx.id))
        refreshTransactions()
    }

    /** Menghapus transaksi dan menyimpan tanda hapusnya supaya sinkron tidak memunculkannya lagi. */
    fun deleteTransaction(id: String, deletedAt: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("transactions", "id = ?", arrayOf(id))
            val cv = ContentValues().apply {
                put("id", id)
                put("deletedAt", deletedAt)
            }
            db.insertWithOnConflict("deleted_transactions", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        refreshTransactions()
    }

    /** Tanda hapus lokal: id transaksi -> waktu hapus. */
    fun getTransactionTombstones(): Map<String, Long> {
        val result = mutableMapOf<String, Long>()
        readableDatabase.rawQuery("SELECT id, deletedAt FROM deleted_transactions", null).use { c ->
            while (c.moveToNext()) {
                result[c.getString(0)] = c.getLong(1)
            }
        }
        return result
    }

    fun removeTransactionTombstones(ids: List<String>) {
        if (ids.isEmpty()) return
        val db = writableDatabase
        ids.forEach { db.delete("deleted_transactions", "id = ?", arrayOf(it)) }
    }

    fun getAllTransactionsSnapshot(): List<TransactionEntity> {
        val list = mutableListOf<TransactionEntity>()
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT * FROM transactions ORDER BY timestamp DESC", null)
        cursor.use { c ->
            while (c.moveToNext()) {
                list.add(
                    TransactionEntity(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        merchant = c.getString(c.getColumnIndexOrThrow("merchant")),
                        amount = c.getDouble(c.getColumnIndexOrThrow("amount")),
                        type = c.getString(c.getColumnIndexOrThrow("type")),
                        categoryId = c.getString(c.getColumnIndexOrThrow("categoryId")),
                        categoryName = c.getString(c.getColumnIndexOrThrow("categoryName")),
                        timestamp = c.getLong(c.getColumnIndexOrThrow("timestamp")),
                        dayGroup = c.getString(c.getColumnIndexOrThrow("dayGroup")),
                        isAutoParsed = c.getInt(c.getColumnIndexOrThrow("isAutoParsed")) == 1,
                        needsReview = c.getInt(c.getColumnIndexOrThrow("needsReview")) == 1,
                        sourceAppName = c.getString(c.getColumnIndexOrThrow("sourceAppName")),
                        rawText = c.getString(c.getColumnIndexOrThrow("rawText")),
                        note = c.getString(c.getColumnIndexOrThrow("note")),
                        updatedAt = c.getLong(c.getColumnIndexOrThrow("updatedAt"))
                    )
                )
            }
        }
        return list
    }

    fun upsertTransactionsBatch(transactions: List<TransactionEntity>) {
        if (transactions.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            transactions.forEach { tx ->
                val cv = ContentValues().apply {
                    put("id", tx.id)
                    put("merchant", tx.merchant)
                    put("amount", tx.amount)
                    put("type", tx.type)
                    put("categoryId", tx.categoryId)
                    put("categoryName", tx.categoryName)
                    put("timestamp", tx.timestamp)
                    put("dayGroup", tx.dayGroup)
                    put("isAutoParsed", if (tx.isAutoParsed) 1 else 0)
                    put("needsReview", if (tx.needsReview) 1 else 0)
                    put("sourceAppName", tx.sourceAppName)
                    put("rawText", tx.rawText)
                    put("note", tx.note)
                    put("updatedAt", tx.updatedAt)
                }
                db.insertWithOnConflict("transactions", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        refreshTransactions()
    }

    fun deleteTransactionsBatch(ids: List<String>) {
        if (ids.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            ids.forEach { id ->
                db.delete("transactions", "id = ?", arrayOf(id))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        refreshTransactions()
    }

    // App Sources Operations
    fun refreshAppSources() {
        val list = mutableListOf<AppSourceEntity>()
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT * FROM app_sources", null)
        cursor.use { c ->
            while (c.moveToNext()) {
                list.add(
                    AppSourceEntity(
                        packageName = c.getString(c.getColumnIndexOrThrow("packageName")),
                        appName = c.getString(c.getColumnIndexOrThrow("appName")),
                        category = c.getString(c.getColumnIndexOrThrow("category")),
                        isEnabled = c.getInt(c.getColumnIndexOrThrow("isEnabled")) == 1,
                        lastReadNotificationTime = if (c.isNull(c.getColumnIndexOrThrow("lastReadNotificationTime"))) null else c.getLong(c.getColumnIndexOrThrow("lastReadNotificationTime"))
                    )
                )
            }
        }
        _appSourcesFlow.value = list
    }

    fun updateSourceStatus(packageName: String, isEnabled: Boolean) {
        val db = writableDatabase
        val cv = ContentValues().apply { put("isEnabled", if (isEnabled) 1 else 0) }
        db.update("app_sources", cv, "packageName = ?", arrayOf(packageName))
        refreshAppSources()
    }

    fun isSourceEnabled(ruleId: String): Boolean {
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT isEnabled FROM app_sources WHERE packageName = ? LIMIT 1",
            arrayOf(ruleId)
        )
        cursor.use { c ->
            if (c.moveToNext()) {
                return c.getInt(0) == 1
            }
        }
        return true
    }

    fun updateLastReadTime(ruleId: String, timestamp: Long) {
        val db = writableDatabase
        val cv = ContentValues().apply { put("lastReadNotificationTime", timestamp) }
        db.update("app_sources", cv, "packageName = ?", arrayOf(ruleId))
        refreshAppSources()
    }

    // Merchant Mappings Operations
    fun getMappingForMerchant(merchantNameNormalized: String): MerchantMappingEntity? {
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT * FROM merchant_mappings WHERE merchantNameNormalized = ? LIMIT 1", arrayOf(merchantNameNormalized))
        cursor.use { c ->
            if (c.moveToNext()) {
                return MerchantMappingEntity(
                    merchantNameNormalized = c.getString(c.getColumnIndexOrThrow("merchantNameNormalized")),
                    categoryId = c.getString(c.getColumnIndexOrThrow("categoryId")),
                    categoryName = c.getString(c.getColumnIndexOrThrow("categoryName")),
                    lastUpdated = c.getLong(c.getColumnIndexOrThrow("lastUpdated"))
                )
            }
        }
        return null
    }

    fun insertOrUpdateMapping(mapping: MerchantMappingEntity) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("merchantNameNormalized", mapping.merchantNameNormalized)
            put("categoryId", mapping.categoryId)
            put("categoryName", mapping.categoryName)
            put("lastUpdated", mapping.lastUpdated)
        }
        db.insertWithOnConflict("merchant_mappings", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getAllMerchantMappingsSnapshot(): List<MerchantMappingEntity> {
        val list = mutableListOf<MerchantMappingEntity>()
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT * FROM merchant_mappings", null)
        cursor.use { c ->
            while (c.moveToNext()) {
                list.add(
                    MerchantMappingEntity(
                        merchantNameNormalized = c.getString(c.getColumnIndexOrThrow("merchantNameNormalized")),
                        categoryId = c.getString(c.getColumnIndexOrThrow("categoryId")),
                        categoryName = c.getString(c.getColumnIndexOrThrow("categoryName")),
                        lastUpdated = c.getLong(c.getColumnIndexOrThrow("lastUpdated"))
                    )
                )
            }
        }
        return list
    }

    fun upsertMerchantMappingsBatch(mappings: List<MerchantMappingEntity>) {
        if (mappings.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            mappings.forEach { mapping ->
                val cv = ContentValues().apply {
                    put("merchantNameNormalized", mapping.merchantNameNormalized)
                    put("categoryId", mapping.categoryId)
                    put("categoryName", mapping.categoryName)
                    put("lastUpdated", mapping.lastUpdated)
                }
                db.insertWithOnConflict("merchant_mappings", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // Category Budgets Operations
    fun refreshCategoryBudgets() {
        val list = mutableListOf<CategoryBudgetEntity>()
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT * FROM category_budgets ORDER BY categoryName ASC", null)
        cursor.use { c ->
            while (c.moveToNext()) {
                list.add(
                    CategoryBudgetEntity(
                        categoryName = c.getString(c.getColumnIndexOrThrow("categoryName")),
                        limitAmount = c.getDouble(c.getColumnIndexOrThrow("limitAmount"))
                    )
                )
            }
        }
        _categoryBudgetsFlow.value = list
    }

    fun insertOrUpdateCategoryBudget(categoryName: String, limitAmount: Double) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("categoryName", categoryName)
            put("limitAmount", limitAmount)
        }
        db.insertWithOnConflict("category_budgets", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        refreshCategoryBudgets()
    }

    fun deleteCategoryBudget(categoryName: String) {
        val db = writableDatabase
        db.delete("category_budgets", "categoryName = ?", arrayOf(categoryName))
        refreshCategoryBudgets()
    }

    fun getAllCategoryBudgetsSnapshot(): List<CategoryBudgetEntity> {
        val list = mutableListOf<CategoryBudgetEntity>()
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT * FROM category_budgets ORDER BY categoryName ASC", null)
        cursor.use { c ->
            while (c.moveToNext()) {
                list.add(
                    CategoryBudgetEntity(
                        categoryName = c.getString(c.getColumnIndexOrThrow("categoryName")),
                        limitAmount = c.getDouble(c.getColumnIndexOrThrow("limitAmount"))
                    )
                )
            }
        }
        return list
    }

    fun replaceCategoryBudgets(budgets: List<CategoryBudgetEntity>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("category_budgets", null, null)
            budgets.forEach { budget ->
                val cv = ContentValues().apply {
                    put("categoryName", budget.categoryName)
                    put("limitAmount", budget.limitAmount)
                }
                db.insertWithOnConflict("category_budgets", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        refreshCategoryBudgets()
    }

    /**
     * Menghapus seluruh data transaksi, mapping merchant, dan mereset anggaran ke default.
     * Dipakai saat logout atau berpindah akun Google agar data antar akun tidak tercampur.
     */
    fun clearUserDataAndResetDefaults() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("transactions", null, null)
            db.delete("deleted_transactions", null, null)
            db.delete("merchant_mappings", null, null)
            db.delete("category_budgets", null, null)
            seedDefaultCategoryBudgets(db)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        refreshTransactions()
        refreshCategoryBudgets()
    }

    companion object {
        private const val DATABASE_NAME = "walley_native.db"
        private const val DATABASE_VERSION = 6

        @Volatile
        private var INSTANCE: WalleySQLiteHelper? = null

        fun getInstance(context: Context): WalleySQLiteHelper {
            return INSTANCE ?: synchronized(this) {
                val instance = WalleySQLiteHelper(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }
}
