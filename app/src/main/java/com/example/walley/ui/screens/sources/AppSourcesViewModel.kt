package com.example.walley.ui.screens.sources

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.walley.data.local.entity.AppSourceEntity
import com.example.walley.data.repository.AppSourceRepository
import com.example.walley.model.AppSource
import com.example.walley.model.SourceCategory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** State halaman Pengaturan & Sumber: daftar aplikasi yang notifikasinya dibaca Walley. */
class AppSourcesViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AppSourceRepository(application)

    val sources: StateFlow<List<AppSource>> = repository.allAppSources
        .map { entities -> entities.map { it.toAppSource() } }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            repository.allAppSources.value.map { it.toAppSource() }
        )

    init {
        viewModelScope.launch {
            try {
                repository.ensureLoaded()
            } catch (e: Throwable) {
                Log.e("AppSourcesVM", "Error loading sources: ${e.message}")
            }
        }
    }

    /** Menyalakan atau mematikan pembacaan notifikasi dari satu sumber. */
    fun setSourceEnabled(packageName: String, isEnabled: Boolean) {
        viewModelScope.launch {
            try {
                repository.updateSourceStatus(packageName, isEnabled)
            } catch (e: Throwable) {
                Log.e("AppSourcesVM", "Error updating source: ${e.message}")
            }
        }
    }
}

/** Mengubah data SQLite menjadi model tampilan. */
internal fun AppSourceEntity.toAppSource(): AppSource = AppSource(
    packageName = packageName,
    appName = appName,
    category = when (category) {
        "EMAIL" -> SourceCategory.EMAIL
        "E_WALLET" -> SourceCategory.E_WALLET
        else -> SourceCategory.M_BANKING
    },
    isEnabled = isEnabled,
    lastReadNotificationTime = lastReadNotificationTime?.let { ts ->
        SimpleDateFormat("dd MMM, HH.mm", Locale("id", "ID")).format(Date(ts))
    }
)
