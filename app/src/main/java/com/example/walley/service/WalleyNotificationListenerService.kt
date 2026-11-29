package com.example.walley.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.walley.data.local.WalleyDatabase
import com.example.walley.data.local.entity.TransactionEntity
import com.example.walley.data.repository.TransactionRepository
import com.example.walley.model.TransactionType
import com.example.walley.parser.NotificationParserEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class WalleyNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var recentHashes = mutableSetOf<String>()

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return

        val packageName = sbn.packageName ?: return
        val extras = sbn.notification?.extras ?: return

        val title = extras.getString(Notification.EXTRA_TITLE) ?: ""
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""

        if (title.isBlank() && text.isBlank()) return

        Log.d("WalleyService", "Notifikasi masuk dari $packageName: $title | $text")

        val parsed = NotificationParserEngine.parseNotification(packageName, title, text)
        val now = System.currentTimeMillis()

        // Duplicate prevention hash
        val dupHash = "$packageName-${parsed?.amount}-${parsed?.merchant}"
        if (recentHashes.contains(dupHash)) {
            Log.d("WalleyService", "Mengabaikan notifikasi duplikat: $dupHash")
            return
        }
        recentHashes.add(dupHash)

        serviceScope.launch {
            try {
                val db = WalleyDatabase.getDatabase(applicationContext)
                val repo = TransactionRepository(db.transactionDao(), db.merchantMappingDao())

                if (parsed != null && parsed.amount > 0) {
                    val existingMapping = repo.getCategoryForMerchant(parsed.merchant)
                    val categoryName = existingMapping?.categoryName ?: parsed.suggestedCategoryName
                    val categoryId = existingMapping?.categoryId ?: "cat_6"

                    val entity = TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        merchant = parsed.merchant,
                        amount = parsed.amount,
                        type = parsed.type.name,
                        categoryId = categoryId,
                        categoryName = categoryName,
                        timestamp = now,
                        dayGroup = "Hari Ini",
                        isAutoParsed = true,
                        needsReview = false,
                        sourceAppName = getAppNameFromPackage(packageName),
                        rawText = "$title: $text"
                    )
                    repo.insertTransaction(entity)
                    Log.d("WalleyService", "Transaksi otomatis berhasil dicatat: ${parsed.merchant} - ${parsed.amount}")
                } else {
                    val entity = TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        merchant = title.ifBlank { "Transaksi Notifikasi" },
                        amount = 0.0,
                        type = TransactionType.EXPENSE.name,
                        categoryId = "cat_6",
                        categoryName = "Lainnya",
                        timestamp = now,
                        dayGroup = "Hari Ini",
                        isAutoParsed = true,
                        needsReview = true,
                        sourceAppName = getAppNameFromPackage(packageName),
                        rawText = "$title: $text"
                    )
                    repo.insertTransaction(entity)
                    Log.d("WalleyService", "Notifikasi tidak berhasil diparse penuh, ditandai Perlu Ditinjau")
                }
            } catch (e: Throwable) {
                Log.e("WalleyService", "Error saving transaction to DB: ${e.message}")
            }
        }
    }

    private fun getAppNameFromPackage(pkg: String): String {
        return when {
            pkg.contains("dana") -> "DANA"
            pkg.contains("gopay") || pkg.contains("gojek") -> "GoPay"
            pkg.contains("ovo") -> "OVO"
            pkg.contains("shopee") -> "ShopeePay"
            pkg.contains("bca") -> "BCA Mobile"
            pkg.contains("mandiri") || pkg.contains("livin") -> "Livin' by Mandiri"
            pkg.contains("seabank") -> "SeaBank"
            else -> "Payment App"
        }
    }
}
