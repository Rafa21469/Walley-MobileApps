package com.example.walley.data.repository

import android.content.Context
import com.example.walley.data.local.AppPreferences
import com.example.walley.data.sync.CloudSyncRepository
import com.example.walley.model.BudgetHistoryRules
import com.example.walley.model.BudgetLimits
import com.example.walley.model.BudgetSyncAction
import com.example.walley.model.decideBudgetSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Sumber tunggal batas anggaran yang diatur pengguna. Singleton supaya semua layar
 * (Transaksi, Ringkasan, Anggaran) langsung melihat perubahan yang sama.
 *
 * Untuk akun Google, batas juga disimpan di cloud (users/{uid}/settings/budget) supaya
 * ikut pindah HP dan kembali saat akun yang sama masuk lagi. Mode lokal hanya di HP.
 */
class BudgetRepository private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = AppPreferences(appContext)

    // Lazy supaya tidak terjadi lingkaran inisialisasi dengan CloudSyncRepository.
    private val cloudSync by lazy { CloudSyncRepository.getInstance(appContext) }

    private val _budgetLimits = MutableStateFlow(prefs.getBudgetLimits())
    val budgetLimits: StateFlow<BudgetLimits> = _budgetLimits.asStateFlow()

    suspend fun saveBudgetLimits(monthlyLimit: Double?, categoryLimits: Map<String, Double>) =
        withContext(Dispatchers.IO) {
            val before = prefs.getBudgetLimits()
            prefs.saveBudgetLimits(monthlyLimit, categoryLimits)
            // Catat batas bulanan per bulan supaya Riwayat Anggaran memakai batas yang berlaku saat itu.
            if (monthlyLimit != null) {
                val now = System.currentTimeMillis()
                prefs.setBudgetMonthlyHistory(
                    BudgetHistoryRules.recordMonthly(
                        history = before.monthlyHistory,
                        currentKey = BudgetHistoryRules.monthKey(now),
                        previousKey = BudgetHistoryRules.previousMonthKey(now),
                        newMonthly = monthlyLimit,
                        previousMonthly = before.monthlyLimit
                    )
                )
            }
            val saved = prefs.getBudgetLimits()
            _budgetLimits.value = saved
            // Akun Google: kirim ke cloud di latar belakang (antrean offline Firestore bila tanpa internet).
            val owner = prefs.getBudgetOwner()
            if (owner != null && owner != AppPreferences.LOCAL_BUDGET_OWNER) {
                cloudSync.pushBudgetLimitsAsync(owner, saved)
            }
        }

    /**
     * Dipanggil saat pengguna masuk (Google atau mode lokal). Jika batas anggaran tersimpan milik
     * akun lain, batas dihapus supaya pengguna ini mulai dari keadaan kosong. Akun yang sama
     * tetap memakai batasnya. Batas lama tanpa pemilik (sebelum fitur ini) diambil alih akun ini.
     * Untuk akun Google, batasnya kemudian diisi lagi dari cloud lewat [applyCloudBudget].
     */
    fun onAccountSelected(owner: String) {
        val previousOwner = prefs.getBudgetOwner()
        if (previousOwner != null && previousOwner != owner) {
            prefs.clearBudgetData()
        }
        prefs.setBudgetOwner(owner)
        _budgetLimits.value = prefs.getBudgetLimits()
    }

    /**
     * Dipanggil saat keluar: batas milik mode lokal ikut dihapus bersama transaksinya, supaya
     * masuk lokal lagi mulai dari kosong. Batas milik akun Google dibiarkan (tersimpan di cloud,
     * dan dibersihkan otomatis jika pemilik berikutnya berbeda).
     */
    fun clearIfLocalOwner() {
        if (prefs.getBudgetOwner() != AppPreferences.LOCAL_BUDGET_OWNER) return
        prefs.clearBudgetData()
        _budgetLimits.value = prefs.getBudgetLimits()
    }

    /**
     * Menyelaraskan batas di HP dengan dokumen cloud milik [uid] (null = dokumen belum ada).
     * Mengembalikan tindakan yang diambil; [BudgetSyncAction.PushLocal] berarti pemanggil
     * perlu mengirim batas HP ke cloud.
     */
    fun applyCloudBudget(uid: String, cloud: BudgetLimits?): BudgetSyncAction {
        val action = decideBudgetSync(
            uid = uid,
            cloud = cloud,
            local = prefs.getBudgetLimits(),
            localOwner = prefs.getBudgetOwner()
        )
        if (action is BudgetSyncAction.UseCloud) {
            prefs.replaceBudgetLimits(action.limits)
            prefs.setBudgetOwner(uid)
            _budgetLimits.value = prefs.getBudgetLimits()
        }
        return action
    }

    /**
     * Menandai batas tanpa pemilik sebagai milik [owner] tanpa menghapus apa pun.
     * Dipakai saat aplikasi dibuka dalam mode lokal, supaya batas lama tidak diwarisi akun Google lain.
     */
    fun claimIfUnowned(owner: String) {
        if (prefs.getBudgetOwner() == null) prefs.setBudgetOwner(owner)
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
