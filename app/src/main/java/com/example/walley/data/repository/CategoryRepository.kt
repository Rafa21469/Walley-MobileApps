package com.example.walley.data.repository

import android.content.Context
import com.example.walley.data.local.AppPreferences
import com.example.walley.data.sync.CloudSyncRepository
import com.example.walley.model.Category
import com.example.walley.model.CategorySyncAction
import com.example.walley.model.CustomCategory
import com.example.walley.model.CustomCategoryRules
import com.example.walley.model.decideCategorySync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Sumber tunggal kategori kustom (buatan pengguna). Singleton supaya semua layar melihat daftar yang sama.
 * Kepemilikan mengikuti aturan batas anggaran: akun lain mulai kosong, akun Google ikut tersimpan di cloud
 * (users/{uid}/settings/categories), mode lokal hanya di HP.
 */
class CategoryRepository private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = AppPreferences(appContext)

    // Lazy supaya tidak terjadi lingkaran inisialisasi dengan CloudSyncRepository.
    private val cloudSync by lazy { CloudSyncRepository.getInstance(appContext) }

    private val _customCategories = MutableStateFlow(prefs.getCustomCategories())
    val customCategories: StateFlow<List<CustomCategory>> = _customCategories.asStateFlow()

    /** Kategori bawaan + kustom, untuk pilihan di layar. */
    fun allCategories(): List<Category> = CustomCategoryRules.allCategories(_customCategories.value)

    fun resolveId(name: String): String = CustomCategoryRules.resolveId(name, _customCategories.value)

    /** Menambah kategori; mengembalikan pesan kesalahan bila nama tidak valid. */
    fun addCategory(rawName: String, iconKey: String): Result<CustomCategory> {
        val current = _customCategories.value
        CustomCategoryRules.validateName(rawName, current)?.let {
            return Result.failure(IllegalArgumentException(it))
        }
        val category = CustomCategory(
            id = CustomCategoryRules.ID_PREFIX + UUID.randomUUID().toString().take(8),
            name = CustomCategoryRules.normalizeName(rawName),
            iconKey = iconKey.takeIf { it in CustomCategoryRules.ICON_KEYS } ?: CustomCategoryRules.DEFAULT_ICON
        )
        save(current + category)
        return Result.success(category)
    }

    /** Menghapus kategori; transaksi dan pemetaan merchant yang memakainya dipindah ke "Lainnya". */
    suspend fun deleteCategory(category: CustomCategory, transactions: TransactionRepository): Int =
        withContext(Dispatchers.IO) {
            save(_customCategories.value.filterNot { it.id == category.id })
            transactions.reassignCategory(category.name, CustomCategoryRules.OTHER_ID, CustomCategoryRules.OTHER)
        }

    private fun save(list: List<CustomCategory>) {
        prefs.setCustomCategories(list)
        _customCategories.value = list
        val owner = prefs.getCustomCategoriesOwner()
        if (owner != null && owner != AppPreferences.LOCAL_BUDGET_OWNER) {
            cloudSync.pushCustomCategoriesAsync(owner, list)
        }
    }

    /** Dipanggil saat pengguna masuk: kategori milik akun lain dihapus dari HP. */
    fun onAccountSelected(owner: String) {
        val previous = prefs.getCustomCategoriesOwner()
        if (previous != null && previous != owner) {
            prefs.setCustomCategories(emptyList())
        }
        prefs.setCustomCategoriesOwner(owner)
        _customCategories.value = prefs.getCustomCategories()
    }

    fun claimIfUnowned(owner: String) {
        if (prefs.getCustomCategoriesOwner() == null) prefs.setCustomCategoriesOwner(owner)
    }

    /** Saat keluar: kategori kustom milik mode lokal ikut dihapus (aturan sama dengan batas anggaran). */
    fun clearIfLocalOwner() {
        if (prefs.getCustomCategoriesOwner() != AppPreferences.LOCAL_BUDGET_OWNER) return
        prefs.setCustomCategories(emptyList())
        _customCategories.value = emptyList()
    }

    /** Menyelaraskan dengan dokumen cloud akun [uid] (null = belum ada). */
    fun applyCloudCategories(uid: String, cloud: List<CustomCategory>?): CategorySyncAction {
        val action = decideCategorySync(uid, cloud, prefs.getCustomCategories(), prefs.getCustomCategoriesOwner())
        if (action is CategorySyncAction.UseCloud) {
            prefs.setCustomCategories(action.categories)
            prefs.setCustomCategoriesOwner(uid)
            _customCategories.value = action.categories
        }
        return action
    }

    companion object {
        @Volatile
        private var INSTANCE: CategoryRepository? = null

        fun getInstance(context: Context): CategoryRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: CategoryRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
