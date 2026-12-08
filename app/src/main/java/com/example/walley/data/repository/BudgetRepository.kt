package com.example.walley.data.repository

import android.content.Context
import com.example.walley.data.local.AppPreferences
import com.example.walley.model.BudgetLimits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Sumber tunggal batas anggaran yang diatur pengguna. Singleton supaya semua layar
 * (Transaksi, Ringkasan, Anggaran) langsung melihat perubahan yang sama.
 */
class BudgetRepository private constructor(context: Context) {

    private val prefs = AppPreferences(context.applicationContext)

    private val _budgetLimits = MutableStateFlow(prefs.getBudgetLimits())
    val budgetLimits: StateFlow<BudgetLimits> = _budgetLimits.asStateFlow()

    suspend fun saveBudgetLimits(monthlyLimit: Double?, categoryLimits: Map<String, Double>) =
        withContext(Dispatchers.IO) {
            prefs.saveBudgetLimits(monthlyLimit, categoryLimits)
            _budgetLimits.value = prefs.getBudgetLimits()
        }

    companion object {
        @Volatile
        private var INSTANCE: BudgetRepository? = null

        fun getInstance(context: Context): BudgetRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: BudgetRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
