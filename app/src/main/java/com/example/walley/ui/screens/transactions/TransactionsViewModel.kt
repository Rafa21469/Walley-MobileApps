package com.example.walley.ui.screens.transactions

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.walley.data.local.WalleyDatabase
import com.example.walley.data.local.entity.TransactionEntity
import com.example.walley.data.repository.TransactionRepository
import com.example.walley.model.Transaction
import com.example.walley.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class TransactionsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: TransactionRepository? = try {
        val db = WalleyDatabase.getDatabase(application)
        TransactionRepository(db.transactionDao(), db.merchantMappingDao())
    } catch (e: Throwable) {
        Log.e("TransactionsVM", "Error initializing Room DB, falling back to in-memory state: ${e.message}")
        null
    }

    private val _localState = MutableStateFlow(Transaction.MOCK_TRANSACTIONS)

    val transactionsState: StateFlow<List<Transaction>> = if (repository != null) {
        repository.allTransactions
            .map { entities ->
                if (entities.isEmpty()) {
                    seedInitialData()
                    _localState.value
                } else {
                    entities.map { entity ->
                        val timeFormat = SimpleDateFormat("HH.mm", Locale("id", "ID"))
                        val timeStr = timeFormat.format(Date(entity.timestamp))

                        Transaction(
                            id = entity.id,
                            merchant = entity.merchant,
                            amount = entity.amount,
                            type = if (entity.type == "INCOME") TransactionType.INCOME else TransactionType.EXPENSE,
                            categoryId = entity.categoryId,
                            categoryName = entity.categoryName,
                            dateFormatted = timeStr,
                            dayGroup = entity.dayGroup,
                            isAutoParsed = entity.isAutoParsed,
                            needsReview = entity.needsReview,
                            sourceAppName = entity.sourceAppName,
                            rawText = entity.rawText,
                            note = entity.note
                        )
                    }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = Transaction.MOCK_TRANSACTIONS
            )
    } else {
        _localState
    }

    private fun seedInitialData() {
        repository?.let { repo ->
            viewModelScope.launch {
                try {
                    Transaction.MOCK_TRANSACTIONS.forEach { tx ->
                        val entity = TransactionEntity(
                            id = tx.id,
                            merchant = tx.merchant,
                            amount = tx.amount,
                            type = tx.type.name,
                            categoryId = tx.categoryId,
                            categoryName = tx.categoryName,
                            timestamp = System.currentTimeMillis(),
                            dayGroup = tx.dayGroup,
                            isAutoParsed = tx.isAutoParsed,
                            needsReview = tx.needsReview,
                            sourceAppName = tx.sourceAppName,
                            rawText = tx.rawText,
                            note = tx.note
                        )
                        repo.insertTransaction(entity)
                    }
                } catch (e: Throwable) {
                    Log.e("TransactionsVM", "Error seeding data: ${e.message}")
                }
            }
        }
    }

    fun addManualTransaction(merchant: String, amount: Double, type: TransactionType, categoryName: String, note: String) {
        val now = System.currentTimeMillis()
        val newTx = Transaction(
            id = UUID.randomUUID().toString(),
            merchant = merchant,
            amount = amount,
            type = type,
            categoryId = "cat_1",
            categoryName = categoryName,
            dateFormatted = SimpleDateFormat("HH.mm", Locale("id", "ID")).format(Date(now)),
            dayGroup = "Hari ini",
            isAutoParsed = false,
            needsReview = false,
            sourceAppName = null,
            note = note.ifBlank { null }
        )

        _localState.value = listOf(newTx) + _localState.value

        repository?.let { repo ->
            viewModelScope.launch {
                try {
                    val entity = TransactionEntity(
                        id = newTx.id,
                        merchant = newTx.merchant,
                        amount = newTx.amount,
                        type = newTx.type.name,
                        categoryId = newTx.categoryId,
                        categoryName = newTx.categoryName,
                        timestamp = now,
                        dayGroup = "Hari ini",
                        isAutoParsed = false,
                        needsReview = false,
                        sourceAppName = null,
                        note = newTx.note
                    )
                    repo.insertTransaction(entity)
                } catch (e: Throwable) {
                    Log.e("TransactionsVM", "Error inserting manual transaction: ${e.message}")
                }
            }
        }
    }

    fun deleteTransaction(id: String) {
        _localState.value = _localState.value.filterNot { it.id == id }
        repository?.let { repo ->
            viewModelScope.launch {
                try {
                    repo.deleteTransaction(id)
                } catch (e: Throwable) {
                    Log.e("TransactionsVM", "Error deleting transaction: ${e.message}")
                }
            }
        }
    }
}
