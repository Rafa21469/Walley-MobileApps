package com.example.walley.ui.screens.transactions

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.walley.data.local.entity.CategoryBudgetEntity
import com.example.walley.data.local.entity.TransactionEntity
import com.example.walley.data.repository.TransactionRepository
import com.example.walley.model.Category
import com.example.walley.model.Transaction
import com.example.walley.model.TransactionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

class TransactionsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TransactionRepository(application)

    init {
        // Muat data dari disk di background (Dispatchers.IO), bukan di main thread.
        viewModelScope.launch { repository.ensureLoaded() }
    }

    val transactionsState: StateFlow<List<Transaction>> = repository.allTransactions
        .map { entities -> entities.toUiModels() }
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

    private fun formatDayGroup(timestamp: Long, fallbackFormat: SimpleDateFormat): String {
        if (timestamp <= 0L) return "Hari ini"
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = timestamp }
        return when {
            now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR) -> "Hari ini"
            now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR) == 1 -> "Kemarin"
            else -> fallbackFormat.format(Date(timestamp))
        }
    }

    private fun resolveCategoryId(categoryName: String): String {
        return Category.DEFAULT_CATEGORIES
            .firstOrNull { it.name.equals(categoryName, ignoreCase = true) }
            ?.id ?: "cat_6"
    }

    fun getTransactionById(id: String): Transaction? {
        return transactionsState.value.firstOrNull { it.id == id }
    }

    fun addManualTransaction(merchant: String, amount: Double, type: TransactionType, categoryName: String, note: String) {
        val now = System.currentTimeMillis()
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
        note: String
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
                    timestamp = existing.timestamp.takeIf { it > 0L } ?: System.currentTimeMillis(),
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
