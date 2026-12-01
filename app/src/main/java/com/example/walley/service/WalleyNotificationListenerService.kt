package com.example.walley.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.walley.data.local.entity.TransactionEntity
import com.example.walley.data.repository.AppSourceRepository
import com.example.walley.data.repository.TransactionRepository
import com.example.walley.model.Category
import com.example.walley.model.TransactionType
import com.example.walley.parser.NotificationParserEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class WalleyNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val recentNotifications = ConcurrentHashMap<String, Long>()

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return

        val notification = sbn.notification ?: return

        // Abaikan group summary & ongoing notification (sering memicu duplikat kosong di Android)
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val packageName = sbn.packageName ?: return

        // Filter: HANYA proses jika notifikasi berasal dari aplikasi pembayaran yang didukung
        val appRule = NotificationParserEngine.findAppRule(packageName)
        if (appRule == null) {
            Log.d("WalleyService", "Mengabaikan notifikasi dari aplikasi non-pembayaran: $packageName")
            return
        }

        val extras = notification.extras ?: return
        // Gunakan getCharSequence agar SpannableString tidak jadi null, dan prioritaskan EXTRA_BIG_TEXT
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim() ?: ""
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim() ?: ""
        val smallText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim() ?: ""
        val text = if (bigText.length >= smallText.length) bigText else smallText

        if (title.isBlank() && text.isBlank()) return

        Log.d("WalleyService", "Notifikasi pembayaran masuk dari $packageName (${appRule.displayName}): $title | $text")

        val parsed = NotificationParserEngine.parseNotification(packageName, title, text)
        val now = System.currentTimeMillis()

        // Deduplikasi berbasis isi notifikasi dalam jendela 10 detik (tidak memblokir permanen)
        val dupKey = if (parsed != null) {
            "$packageName|${parsed.type.name}|${parsed.amount}|${parsed.merchant}"
        } else {
            "$packageName|$title|$text"
        }
        val lastSeen = recentNotifications[dupKey]
        if (lastSeen != null && (now - lastSeen) < DEDUP_WINDOW_MS) {
            Log.d("WalleyService", "Mengabaikan notifikasi duplikat dalam 10 detik: $dupKey")
            return
        }
        recentNotifications[dupKey] = now
        if (recentNotifications.size > 100) {
            recentNotifications.entries.removeIf { now - it.value > DEDUP_WINDOW_MS * 6 }
        }

        // Jika tidak ter-parse dan bukan indikasi transaksi (misal promo/chat), jangan simpan
        if (parsed == null && !looksLikeTransaction("$title $text")) {
            Log.d("WalleyService", "Mengabaikan notifikasi non-transaksi dari $packageName")
            return
        }

        serviceScope.launch {
            try {
                val sourceRepo = AppSourceRepository(applicationContext)
                if (!sourceRepo.isSourceEnabled(appRule.id)) {
                    Log.d("WalleyService", "Sumber ${appRule.displayName} dinonaktifkan pengguna, dilewati")
                    return@launch
                }

                val repo = TransactionRepository(applicationContext)

                if (parsed != null && parsed.amount > 0) {
                    val existingMapping = repo.getCategoryForMerchant(parsed.merchant)
                    val categoryName = existingMapping?.categoryName ?: parsed.suggestedCategoryName
                    val categoryId = existingMapping?.categoryId ?: resolveCategoryId(categoryName)

                    val entity = TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        merchant = parsed.merchant,
                        amount = parsed.amount,
                        type = parsed.type.name,
                        categoryId = categoryId,
                        categoryName = categoryName,
                        timestamp = now,
                        dayGroup = "Hari ini",
                        isAutoParsed = true,
                        needsReview = false,
                        sourceAppName = appRule.displayName,
                        rawText = "$title: $text"
                    )
                    repo.insertTransaction(entity)
                    sourceRepo.updateLastReadTime(appRule.id, now)
                    Log.d("WalleyService", "Transaksi otomatis berhasil dicatat: ${parsed.type} ${parsed.merchant} - ${parsed.amount}")
                } else {
                    val lower = "$title $text".lowercase()
                    val guessedIncome = lower.contains("terima") ||
                        lower.contains("menerima") ||
                        lower.contains("diterima") ||
                        lower.contains("masuk") ||
                        lower.contains("bertambah") ||
                        lower.contains("kredit") ||
                        lower.contains("mutasi cr") ||
                        lower.contains("top up")
                    val guessedType = if (guessedIncome) TransactionType.INCOME else TransactionType.EXPENSE
                    val guessedCategory = if (guessedIncome) "Pemasukan" else "Lainnya"

                    val entity = TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        merchant = title.ifBlank { "Transaksi ${appRule.displayName}" },
                        amount = 0.0,
                        type = guessedType.name,
                        categoryId = resolveCategoryId(guessedCategory),
                        categoryName = guessedCategory,
                        timestamp = now,
                        dayGroup = "Hari ini",
                        isAutoParsed = true,
                        needsReview = true,
                        sourceAppName = appRule.displayName,
                        rawText = "$title: $text"
                    )
                    repo.insertTransaction(entity)
                    sourceRepo.updateLastReadTime(appRule.id, now)
                    Log.d("WalleyService", "Notifikasi tidak berhasil diparse penuh, ditandai Perlu Ditinjau")
                }
            } catch (e: Throwable) {
                Log.e("WalleyService", "Error saving transaction to DB: ${e.message}")
            }
        }
    }

    private fun looksLikeTransaction(fullText: String): Boolean {
        val lower = fullText.lowercase()
        if (lower.contains("otp") || lower.contains("kode verifikasi")) return false
        return lower.contains("rp") ||
            lower.contains("idr") ||
            lower.contains("transfer") ||
            lower.contains("pembayaran") ||
            lower.contains("bayar") ||
            lower.contains("qris") ||
            lower.contains("saldo masuk") ||
            lower.contains("menerima") ||
            lower.contains("diterima") ||
            lower.contains("terdebit") ||
            lower.contains("mutasi") ||
            lower.contains("top up")
    }

    private fun resolveCategoryId(categoryName: String): String {
        return Category.DEFAULT_CATEGORIES
            .firstOrNull { it.name.equals(categoryName, ignoreCase = true) }
            ?.id ?: "cat_6"
    }

    companion object {
        private const val DEDUP_WINDOW_MS = 10_000L
    }
}
