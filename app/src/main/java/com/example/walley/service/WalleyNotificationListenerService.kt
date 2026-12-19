package com.example.walley.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.walley.data.local.entity.TransactionEntity
import com.example.walley.data.repository.AppSourceRepository
import com.example.walley.data.repository.TransactionRepository
import com.example.walley.data.repository.CategoryRepository
import com.example.walley.model.Category
import com.example.walley.model.SourceCategory
import com.example.walley.model.TransactionType
import com.example.walley.parser.GmailBankTransferParser
import com.example.walley.parser.NotificationParserEngine
import com.example.walley.util.NotificationPermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class WalleyNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val recentNotifications = ConcurrentHashMap<String, Long>()

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.d("WalleyService", "NotificationListenerService terputus, meminta rebind otomatis")
        NotificationPermissionHelper.requestNotificationListenerRebind(applicationContext)
    }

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
        // Gunakan getCharSequence agar SpannableString tidak jadi null, dan gabungkan subjek + isi + text lines (penting untuk Gmail InboxStyle)
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim() ?: ""
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim() ?: ""
        val smallText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim() ?: ""
        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf { line -> line.isNotBlank() } }
            ?: emptyList()
        val combinedParts = linkedSetOf<String>()
        if (smallText.isNotBlank()) combinedParts.add(smallText)
        if (bigText.isNotBlank() && combinedParts.none { it.contains(bigText, ignoreCase = true) }) {
            if (smallText.isNotBlank() && bigText.contains(smallText, ignoreCase = true)) {
                combinedParts.clear()
            }
            combinedParts.add(bigText)
        }
        textLines.forEach { line ->
            if (combinedParts.none { it.contains(line, ignoreCase = true) }) {
                combinedParts.add(line)
            }
        }
        val text = combinedParts.joinToString("\n")

        if (title.isBlank() && text.isBlank()) return

        Log.d("WalleyService", "Notifikasi masuk dari $packageName (${appRule.displayName}): $title | $text")

        val parsed = NotificationParserEngine.parseNotification(packageName, title, text)
        val unparsedGmailHint = if (appRule.category == SourceCategory.EMAIL && parsed == null) {
            GmailBankTransferParser().detectUnparsedBankTransaction(title, text)
        } else {
            null
        }

        // Terapkan aturan routing sumber:
        // - Gmail (EMAIL): catat pemasukan & pengeluaran bank resmi; jika cuplikan terpotong, simpan sebagai Perlu ditinjau
        // - M_BANKING & E_WALLET: catat pemasukan & pengeluaran yang valid
        if (appRule.category == SourceCategory.EMAIL) {
            if (parsed == null && unparsedGmailHint == null) {
                Log.d("WalleyService", "Mengabaikan email Gmail non-transaksi bank")
                return
            }
            if (parsed != null && !NotificationParserEngine.shouldRecordTransaction(appRule, parsed)) {
                Log.d("WalleyService", "Mengabaikan email Gmail tidak valid")
                return
            }
        } else if (parsed != null && !NotificationParserEngine.shouldRecordTransaction(appRule, parsed)) {
            Log.d("WalleyService", "Mengabaikan transaksi ${parsed.type} dari ${appRule.displayName}")
            return
        }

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

        // Deduplikasi lintas sumber (aplikasi m-banking + Gmail) dalam jendela 2 menit untuk nominal & arah yang sama
        val crossSourceKey = if (parsed != null &&
            (appRule.category == SourceCategory.EMAIL || appRule.category == SourceCategory.M_BANKING)
        ) {
            "BANK_TX|${parsed.type.name}|${parsed.amount.toLong()}"
        } else {
            null
        }
        if (crossSourceKey != null) {
            val lastCrossSeen = recentNotifications[crossSourceKey]
            if (lastCrossSeen != null && (now - lastCrossSeen) < CROSS_SOURCE_DEDUP_WINDOW_MS) {
                Log.d("WalleyService", "Mengabaikan duplikat lintas sumber m-banking/Gmail: $crossSourceKey")
                return
            }
            recentNotifications[crossSourceKey] = now
        }

        recentNotifications[dupKey] = now
        if (recentNotifications.size > 100) {
            recentNotifications.entries.removeIf { now - it.value > CROSS_SOURCE_DEDUP_WINDOW_MS * 2 }
        }

        // Jika tidak ter-parse: hanya simpan needsReview jika benar-benar terlihat seperti pengeluaran nyata
        // atau email bukti transaksi bank yang cuplikannya terpotong
        if (parsed == null && unparsedGmailHint == null && !looksLikeUnparsedExpense("$title $text")) {
            Log.d("WalleyService", "Mengabaikan notifikasi non-transaksi / acak dari $packageName")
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
                        sourceAppName = parsed.sourceLabelOverride ?: appRule.displayName,
                        rawText = "$title: $text"
                    )
                    repo.insertTransaction(entity)
                    sourceRepo.updateLastReadTime(appRule.id, now)
                    Log.d("WalleyService", "Transaksi otomatis berhasil dicatat: ${parsed.type} ${parsed.merchant} - ${parsed.amount}")
                } else if (unparsedGmailHint != null) {
                    val fallbackCategory = if (unparsedGmailHint.likelyType == TransactionType.INCOME) "Pemasukan" else "Lainnya"
                    val entity = TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        merchant = unparsedGmailHint.fallbackMerchant,
                        amount = 0.0,
                        type = unparsedGmailHint.likelyType.name,
                        categoryId = resolveCategoryId(fallbackCategory),
                        categoryName = fallbackCategory,
                        timestamp = now,
                        dayGroup = "Hari ini",
                        isAutoParsed = true,
                        needsReview = true,
                        sourceAppName = "Gmail • ${unparsedGmailHint.bankName}",
                        rawText = "$title: $text"
                    )
                    repo.insertTransaction(entity)
                    sourceRepo.updateLastReadTime(appRule.id, now)
                    Log.d("WalleyService", "Email transaksi bank terpotong di notifikasi Gmail, ditandai Perlu Ditinjau")
                } else {
                    val entity = TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        merchant = title.ifBlank { "Transaksi ${appRule.displayName}" },
                        amount = 0.0,
                        type = TransactionType.EXPENSE.name,
                        categoryId = resolveCategoryId("Lainnya"),
                        categoryName = "Lainnya",
                        timestamp = now,
                        dayGroup = "Hari ini",
                        isAutoParsed = true,
                        needsReview = true,
                        sourceAppName = appRule.displayName,
                        rawText = "$title: $text"
                    )
                    repo.insertTransaction(entity)
                    sourceRepo.updateLastReadTime(appRule.id, now)
                    Log.d("WalleyService", "Notifikasi pengeluaran tidak berhasil diparse penuh, ditandai Perlu Ditinjau")
                }
            } catch (e: Throwable) {
                Log.e("WalleyService", "Error saving transaction to DB: ${e.message}")
            }
        }
    }

    private fun looksLikeUnparsedExpense(fullText: String): Boolean {
        val lower = fullText.lowercase().replace("terima kasih", "")
        if (lower.contains("otp") ||
            lower.contains("kode verifikasi") ||
            lower.contains("promo") ||
            lower.contains("diskon") ||
            lower.contains("cashback") ||
            lower.contains("voucher")
        ) {
            return false
        }
        // Jangan tangkap indikasi pemasukan sebagai fallback random
        if (lower.contains("saldo masuk") ||
            lower.contains("dana masuk") ||
            lower.contains("uang masuk") ||
            lower.contains("transfer masuk") ||
            lower.contains("menerima") ||
            lower.contains("diterima") ||
            lower.contains("bertambah") ||
            lower.contains("mutasi cr") ||
            lower.contains("kredit")
        ) {
            return false
        }
        val hasCurrency = lower.contains("rp") || lower.contains("idr")
        val hasExpenseWord = lower.contains("pembayaran") ||
            lower.contains("membayar") ||
            lower.contains("qris") ||
            lower.contains("terdebit") ||
            lower.contains("mutasi db") ||
            lower.contains("tarik tunai") ||
            lower.contains("pembelian")
        return hasCurrency && hasExpenseWord
    }

    private fun resolveCategoryId(categoryName: String): String {
        // Kategori kustom ikut dikenali (misalnya dari pemetaan merchant yang diubah pengguna).
        return CategoryRepository.getInstance(applicationContext).resolveId(categoryName)
    }

    companion object {
        private const val DEDUP_WINDOW_MS = 10_000L
        private const val CROSS_SOURCE_DEDUP_WINDOW_MS = 120_000L
    }
}
