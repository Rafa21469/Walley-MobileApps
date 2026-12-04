package com.example.walley.ui.auth

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.walley.data.auth.AuthRepository
import com.example.walley.data.local.AppPreferences
import com.example.walley.data.sync.CloudSyncRepository
import com.example.walley.model.StorageMode
import com.example.walley.model.SyncState
import com.example.walley.model.UserAccount
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AuthUiState(
    val user: UserAccount? = null,
    val storageMode: StorageMode = StorageMode.LOCAL,
    val syncState: SyncState = SyncState.LocalOnly,
    val isSigningIn: Boolean = false,
    val errorMessage: String? = null,
    val isFirebaseConfigured: Boolean = false
)

class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val authRepository = AuthRepository.getInstance(application)
    private val cloudSyncRepository = CloudSyncRepository.getInstance(application)
    private val prefs = AppPreferences(application)

    private val _isSigningIn = MutableStateFlow(false)
    private val _errorMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<AuthUiState> = combine(
        authRepository.currentUser,
        authRepository.storageMode,
        cloudSyncRepository.syncState,
        _isSigningIn,
        _errorMessage
    ) { user, mode, sync, signingIn, error ->
        AuthUiState(
            user = user,
            storageMode = mode,
            syncState = sync,
            isSigningIn = signingIn,
            errorMessage = error,
            isFirebaseConfigured = authRepository.isFirebaseConfigured()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AuthUiState(
            user = authRepository.currentUser.value,
            storageMode = authRepository.storageMode.value,
            syncState = cloudSyncRepository.syncState.value,
            isFirebaseConfigured = authRepository.isFirebaseConfigured()
        )
    )

    init {
        viewModelScope.launch {
            authRepository.resumeSessionIfSignedIn()
        }
    }

    fun hasCompletedOnboarding(): Boolean = prefs.hasCompletedOnboarding()

    fun completeOnboarding() {
        prefs.setOnboardingCompleted(true)
    }

    fun signInWithGoogle(activityContext: Context, onSuccess: () -> Unit = {}) {
        if (_isSigningIn.value) return
        viewModelScope.launch {
            _isSigningIn.value = true
            _errorMessage.value = null
            val result = authRepository.signInWithGoogle(activityContext)
            _isSigningIn.value = false
            result.fold(
                onSuccess = { onSuccess() },
                onFailure = { err ->
                    if (err !is AuthRepository.SignInCancelledException) {
                        _errorMessage.value = err.message ?: "Gagal masuk dengan Google."
                    }
                }
            )
        }
    }

    fun selectLocalMode(onSelected: () -> Unit = {}) {
        _errorMessage.value = null
        authRepository.selectLocalMode()
        onSelected()
    }

    fun syncNow() {
        viewModelScope.launch {
            _errorMessage.value = null
            authRepository.triggerSyncNow()
        }
    }

    fun signOut() {
        viewModelScope.launch {
            _errorMessage.value = null
            authRepository.signOut()
        }
    }

    fun logout() {
        viewModelScope.launch {
            _errorMessage.value = null
            prefs.setOnboardingCompleted(false)
            authRepository.signOut()
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }
}
