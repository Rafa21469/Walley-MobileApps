package com.example.walley.ui.screens.transactions

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.walley.data.local.entity.CategoryBudgetEntity
import com.example.walley.data.local.entity.TransactionEntity
import com.example.walley.data.repository.BudgetRepository
import com.example.walley.data.repository.CategoryRepository
import com.example.walley.model.CustomCategory
import com.example.walley.data.repository.TransactionRepository
import com.example.walley.model.BudgetLimits
import com.example.walley.model.Category
import com.example.walley.model.Transaction
import com.example.walley.model.TransactionType
import com.example.walley.util.DayGroupLabel
import com.example.walley.util.TransactionFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class TransactionsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TransactionRepository(application)
    private val budgetRepository = BudgetRepository.getInstance(application)
    private val categoryRepository = CategoryRepository.getInstance(application)

    /** Kategori buatan pengguna (tanpa batas anggaran). */
    val customCategories: StateFlow<List<CustomCategory>> = categoryRepository.customCategories

    /** Menambah kategori kustom; hasil gagal berisi pesan untuk ditampilkan di dialog. */
    fun addCustomCategory(name: String, iconKey: String): Result<CustomCategory> =
        categoryRepository.addCategory(name, iconKey)

    /** Menghapus kategori kustom; transaksinya dipindah ke "Lainnya". */
    fun deleteCustomCategory(category: CustomCategory) {
        viewModelScope.launch {
            runCatching { categoryRepository.deleteCategory(category, repository) }
        }
    }

    /** Batas anggaran yang diatur pengguna; dipakai bersama oleh semua layar. */
    val budgetLimits: StateFlow<BudgetLimits> = budgetRepository.budgetLimits

    fun saveBudgetLimits(monthlyLimit: Double?, categoryLimits: Map<String, Double>) {
        if (monthlyLimit == null && categoryLimits.isEmpty()) return
        viewModelScope.launch {
            try {
                budgetRepository.saveBudgetLimits(monthlyLimit, categoryLimits)
            } catch (e: Throwable) {
                Log.e("TransactionsVM", "Error saving budget limits: ${e.message}")
            }
        }
    }

    /**
     * Pencarian & filter halaman Transaksi. Disimpan di ViewModel (scope Activity) agar tetap
     * ada saat membuka Tinjau/Tambah atau pindah tab; hanya memengaruhi tampilan, bukan data.
     */
    private val _transactionFilter = MutableStateFlow(TransactionFilter())
    val transactionFilter: StateFlow<TransactionFilter> = _transactionFilter

    fun updateTransactionFilter(filter: TransactionFilter) {
        _transactionFilter.value = filter
    }

    fun resetTransactionFilter() {
        _transactionFilter.value = TransactionFilter()
    }

    init {
        // Muat data dari disk di background (Dispatchers.IO), bukan di main thread.
        viewModelScope.launch { repository.ensureLoaded() }
    }

    /**
     * Hari kalender saat label terakhir dihitung. Diperbarui lewat [refreshDayLabels] saat
     * aplikasi kembali aktif; StateFlow mengabaikan nilai yang sama, jadi label hanya
     * dihitung ulang bila tanggal benar-benar berganti (tanpa timer/polling).
     */
    private val currentDayKey = MutableStateFlow(DayGroupLabel.dayKey(System.currentTimeMillis()))

    /** Dipanggil saat aplikasi kembali aktif (onResume) agar "Hari ini"/"Kemarin" tidak basi. */
    fun refreshDayLabels() {
        currentDayKey.value = DayGroupLabel.dayKey(System.currentTimeMillis())
    }

    val transactionsState: StateFlow<List<Transaction>> = repository.allTransactions
        .combine(currentDayKey) { entities, _ -> entities.toUiModels() }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            // Eagerly: data tetap "hangat" selama app hidup, jadi pindah tab tidak memicu reload.
            started = SharingStarted.Eagerly,
            initialValue = repository.allTransactions.value.toUiModels()
        )

    val categoryBudgetsState: StateFlow<List<CategoryBudgetEntity>> = repository.categoryBudgets
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = repository.categoryBudgets.value
        )

    private fun List<TransactionEntity>.toUiModels(): List<Transaction> {
        if (isEmpty()) return emptyList()
        val localeId = Locale("id", "ID")
        val timeFormat = SimpleDateFormat("HH.mm", localeId)
        val dayFormat = SimpleDateFormat("EEE, dd MMM yyyy", localeId)
        return map { entity ->
            Transaction(
                id = entity.id,
                merchant = entity.merchant,
                amount = entity.amount,
                type = if (entity.type == "INCOME") TransactionType.INCOME else TransactionType.EXPENSE,
                categoryId = entity.categoryId,
                categoryName = entity.categoryName,
                dateFormatted = timeFormat.format(Date(entity.timestamp)),
                dayGroup = formatDayGroup(entity.timestamp, dayFormat),
                isAutoParsed = entity.isAutoParsed,
                needsReview = entity.needsReview,
                sourceAppName = entity.sourceAppName,
                rawText = entity.rawText,
                note = entity.note,
                timestamp = entity.timestamp
            )
        }
    }

    private fun formatDayGroup(timestamp: Long, fallbackFormat: SimpleDateFormat): String =
        DayGroupLabel.format(timestamp, System.currentTimeMillis(), fallbackFormat)

    private fun resolveCategoryId(categoryName: String): String {
        return categoryRepository.resolveId(categoryName)
    }

    fun getTransactionById(id: String): Transaction? {
        return transactionsState.value.firstOrNull { it.id == id }
    }

    fun addManualTransaction(
        merchant: String,
        amount: Double,
        type: TransactionType,
        categoryName: String,
        note: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        val now = timestamp
        val catId = resolveCategoryId(categoryName)

        viewModelScope.launch {
            try {
                val entity = TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    merchant = merchant.trim(),
                    amount = amount,
                    type = type.name,
                    categoryId = catId,
                    categoryName = categoryName,
                    timestamp = now,
                    dayGroup = "Hari ini",
                    isAutoParsed = false,
                    needsReview = false,
                    sourceAppName = null,
                    note = note.trim().ifBlank { null }
                )
                repository.insertTransaction(entity)
            } catch (e: Throwable) {
                Log.e("TransactionsVM", "Error inserting manual transaction: ${e.message}")
            }
        }
    }

    fun updateTransaction(
        id: String,
        merchant: String,
        amount: Double,
        type: TransactionType,
        categoryName: String,
        note: String,
        timestamp: Long? = null
    ) {
        val existing = getTransactionById(id) ?: return
        val catId = resolveCategoryId(categoryName)
        val cleanMerchant = merchant.trim().ifBlank { existing.merchant }

        viewModelScope.launch {
            try {
                val entity = TransactionEntity(
                    id = existing.id,
                    merchant = cleanMerchant,
                    amount = amount,
                    type = type.name,
                    categoryId = catId,
                    categoryName = categoryName,
                    // Waktu pilihan pengguna; tanpa nilai baru, perilaku lama dipertahankan.
                    timestamp = timestamp?.takeIf { it > 0L }
                        ?: existing.timestamp.takeIf { it > 0L }
                        ?: System.currentTimeMillis(),
                    dayGroup = existing.dayGroup,
                    isAutoParsed = existing.isAutoParsed,
                    needsReview = false,
                    sourceAppName = existing.sourceAppName,
                    rawText = existing.rawText,
                    note = note.trim().ifBlank { null }
                )
                repository.insertTransaction(entity)
                repository.saveMerchantCategoryMapping(cleanMerchant, catId, categoryName)
            } catch (e: Throwable) {
                Log.e("TransactionsVM", "Error updating transaction: ${e.message}")
            }
        }
    }

    fun deleteTransaction(id: String) {
        viewModelScope.launch {
            try {
                repository.deleteTransaction(id)
            } catch (e: Throwable) {
                Log.e("TransactionsVM", "Error deleting transaction: ${e.message}")
            }
        }
    }

    fun saveCategoryBudget(categoryName: String, limitAmount: Double) {
        viewModelScope.launch {
            try {
                repository.saveCategoryBudget(categoryName.trim(), limitAmount)
            } catch (e: Throwable) {
                Log.e("TransactionsVM", "Error saving category budget: ${e.message}")
            }
        }
    }

    fun deleteCategoryBudget(categoryName: String) {
        viewModelScope.launch {
            try {
                repository.deleteCategoryBudget(categoryName)
            } catch (e: Throwable) {
                Log.e("TransactionsVM", "Error deleting category budget: ${e.message}")
            }
        }
    }
}
