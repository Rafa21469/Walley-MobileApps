package com.example.walley.data.auth

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.walley.data.local.AppPreferences
import com.example.walley.data.repository.BudgetRepository
import com.example.walley.data.repository.CategoryRepository
import com.example.walley.data.sync.CloudSyncRepository
import com.example.walley.model.StorageMode
import com.example.walley.model.UserAccount
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

class AuthRepository private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = AppPreferences(appContext)
    private val cloudSync = CloudSyncRepository.getInstance(appContext)
    private val budgetRepository = BudgetRepository.getInstance(appContext)
    private val categoryRepository = CategoryRepository.getInstance(appContext)

    private val _currentUser = MutableStateFlow<UserAccount?>(readCurrentFirebaseUser())
    val currentUser: StateFlow<UserAccount?> = _currentUser.asStateFlow()

    private val _storageMode = MutableStateFlow(prefs.getStorageMode())
    val storageMode: StateFlow<StorageMode> = _storageMode.asStateFlow()

    fun isFirebaseConfigured(): Boolean {
        return ensureFirebaseInitialized() && resolveWebClientId() != null
    }

    private fun ensureFirebaseInitialized(): Boolean {
        if (FirebaseApp.getApps(appContext).isNotEmpty()) return true
        return runCatching { FirebaseApp.initializeApp(appContext) != null }.getOrDefault(false)
    }

    private fun resolveWebClientId(): String? {
        val resId = appContext.resources.getIdentifier(
            "default_web_client_id",
            "string",
            appContext.packageName
        )
        if (resId == 0) return null
        return runCatching { appContext.getString(resId) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() && !it.startsWith("REPLACE_") }
    }

    private fun readCurrentFirebaseUser(): UserAccount? {
        if (!ensureFirebaseInitialized()) return null
        return runCatching { FirebaseAuth.getInstance().currentUser?.toUserAccount() }.getOrNull()
    }

    suspend fun resumeSessionIfSignedIn() {
        val user = readCurrentFirebaseUser()
        _currentUser.value = user
        if (user != null && prefs.getStorageMode() == StorageMode.GOOGLE_CLOUD) {
            budgetRepository.onAccountSelected(user.uid)
            categoryRepository.onAccountSelected(user.uid)
            cloudSync.startSyncForUser(user.uid)
        } else if (user == null && prefs.getStorageMode() == StorageMode.GOOGLE_CLOUD) {
            // Session expired or cleared; revert gracefully to local mode
            prefs.setStorageMode(StorageMode.LOCAL)
            _storageMode.value = StorageMode.LOCAL
            cloudSync.stopRealtimeSync(markLocalOnly = true)
        } else if (user == null && prefs.hasCompletedOnboarding()) {
            // Mode lokal yang sudah berjalan: batas lama tanpa pemilik dianggap milik mode lokal.
            budgetRepository.claimIfUnowned(AppPreferences.LOCAL_BUDGET_OWNER)
            categoryRepository.claimIfUnowned(AppPreferences.LOCAL_BUDGET_OWNER)
        }
    }

    suspend fun signInWithGoogle(activityContext: Context): Result<UserAccount> {
        if (!ensureFirebaseInitialized()) {
            return Result.failure(
                IllegalStateException(
                    "Konfigurasi Firebase belum ditemukan. Tambahkan file google-services.json ke folder app/ lalu bangun ulang aplikasi."
                )
            )
        }

        val webClientId = resolveWebClientId()
            ?: return Result.failure(
                IllegalStateException(
                    "Web Client ID Google belum tersedia. Pastikan Google Sign-In sudah diaktifkan di Firebase Console dan file google-services.json terbaru sudah dipasang di app/."
                )
            )

        return try {
            val credentialManager = CredentialManager.create(activityContext)
            val googleOption = GetSignInWithGoogleOption.Builder(webClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleOption)
                .build()

            val credentialResponse = credentialManager.getCredential(
                request = request,
                context = activityContext
            )

            val credential = credentialResponse.credential
            if (credential !is CustomCredential ||
                credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                return Result.failure(IllegalStateException("Tipe kredensial Google tidak dikenali."))
            }

            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
            val authResult = FirebaseAuth.getInstance().signInWithCredential(firebaseCredential).await()
            val firebaseUser = authResult.user
                ?: return Result.failure(IllegalStateException("Akun Google gagal diverifikasi."))

            val account = firebaseUser.toUserAccount()
            prefs.setStorageMode(StorageMode.GOOGLE_CLOUD)
            _storageMode.value = StorageMode.GOOGLE_CLOUD
            _currentUser.value = account

            // Batas anggaran milik akun lain di HP ini dihapus; akun yang sama tetap memakai batasnya.
            budgetRepository.onAccountSelected(account.uid)
            categoryRepository.onAccountSelected(account.uid)
            cloudSync.startSyncForUser(account.uid)
            Result.success(account)
        } catch (e: GetCredentialCancellationException) {
            Log.d(TAG, "Login Google dibatalkan oleh pengguna")
            Result.failure(SignInCancelledException())
        } catch (e: NoCredentialException) {
            Log.w(TAG, "Tidak ada akun Google di perangkat: ${e.message}")
            Result.failure(
                IllegalStateException(
                    "Tidak ditemukan akun Google di perangkat ini. Tambahkan akun Google di Pengaturan HP terlebih dahulu."
                )
            )
        } catch (e: GoogleIdTokenParsingException) {
            Log.e(TAG, "Gagal parsing Google ID token: ${e.message}", e)
            Result.failure(IllegalStateException("Gagal memproses token akun Google."))
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Credential Manager error: ${e.message}", e)
            Result.failure(
                IllegalStateException(
                    "Login Google gagal (${e.type}). Pastikan SHA-1 aplikasi sudah terdaftar di Firebase Console."
                )
            )
        } catch (e: Throwable) {
            Log.e(TAG, "Error saat login Google: ${e.message}", e)
            Result.failure(
                IllegalStateException(e.localizedMessage ?: "Terjadi kesalahan saat masuk dengan Google.")
            )
        }
    }

    fun selectLocalMode() {
        cloudSync.stopRealtimeSync(markLocalOnly = true)
        prefs.setStorageMode(StorageMode.LOCAL)
        _storageMode.value = StorageMode.LOCAL
        // Batas anggaran milik akun Google sebelumnya tidak dibawa ke mode lokal.
        budgetRepository.onAccountSelected(AppPreferences.LOCAL_BUDGET_OWNER)
        categoryRepository.onAccountSelected(AppPreferences.LOCAL_BUDGET_OWNER)
    }

    suspend fun signOut() {
        cloudSync.stopRealtimeSync(markLocalOnly = true)
        if (ensureFirebaseInitialized()) {
            runCatching { FirebaseAuth.getInstance().signOut() }
        }
        runCatching {
            CredentialManager.create(appContext).clearCredentialState(ClearCredentialStateRequest())
        }
        cloudSync.clearLocalUserData()
        // Mode lokal tidak punya cadangan cloud: anggaran, riwayat, dan kategori kustomnya
        // ikut dihapus bersama transaksi supaya pengguna lokal berikutnya mulai dari kosong.
        budgetRepository.clearIfLocalOwner()
        categoryRepository.clearIfLocalOwner()
        prefs.setStorageMode(StorageMode.LOCAL)
        _storageMode.value = StorageMode.LOCAL
        _currentUser.value = null
    }

    suspend fun triggerSyncNow() {
        val uid = _currentUser.value?.uid ?: return
        cloudSync.startSyncForUser(uid)
    }

    private fun FirebaseUser.toUserAccount(): UserAccount = UserAccount(
        uid = uid,
        displayName = displayName,
        email = email,
        photoUrl = photoUrl?.toString()
    )

    class SignInCancelledException : Exception("Login dibatalkan")

    companion object {
        private const val TAG = "AuthRepository"

        @Volatile
        private var INSTANCE: AuthRepository? = null

        fun getInstance(context: Context): AuthRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AuthRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
