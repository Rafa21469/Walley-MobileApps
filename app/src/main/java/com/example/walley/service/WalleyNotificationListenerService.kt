package com.example.walley.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.walley.data.local.NotificationDedupStore
import com.example.walley.data.local.entity.TransactionEntity
import com.example.walley.data.repository.AppSourceRepository
import com.example.walley.data.repository.TransactionRepository
import com.example.walley.data.repository.CategoryRepository
import com.example.walley.model.Category
import com.example.walley.model.SourceCategory
import com.example.walley.model.TransactionType
import com.example.walley.notification.BudgetNotifier
import com.example.walley.parser.GmailBankTransferParser
import com.example.walley.parser.NotificationParserEngine
import com.example.walley.util.NotificationDedup
import com.example.walley.util.NotificationEvent
import com.example.walley.util.NotificationPermissionHelper
import com.example.walley.util.TopUpTransferDetector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

class WalleyNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val dedupStore by lazy { NotificationDedupStore(applicationContext) }

    override fun onListenerConnected() {
        super.onListenerConnected()
        synchronized(stateLock) {
            connectedInstances.add(this)
            _isListenerConnected.value = true
        }
        Log.d("WalleyService", "NotificationListenerService terhubung")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        val anyRemaining = synchronized(stateLock) {
            connectedInstances.remove(this)
            val connected = connectedInstances.isNotEmpty()
            _isListenerConnected.value = connected
            connected
        }
        Log.d("WalleyService", "NotificationListenerService terputus (masih aktif lain=$anyRemaining)")
        if (!anyRemaining) {
            NotificationPermissionHelper.requestNotificationListenerRebind(applicationContext)
        }
    }

    override fun onDestroy() {
        synchronized(stateLock) {
            connectedInstances.remove(this)
            _isListenerConnected.value = connectedInstances.isNotEmpty()
        }
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        synchronized(stateLock) {
            connectedInstances.add(this)
            _isListenerConnected.value = true
        }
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

        // Jika tidak ter-parse: hanya simpan needsReview jika benar-benar terlihat seperti pengeluaran nyata
        // atau email bukti transaksi bank yang cuplikannya terpotong
        if (parsed == null && unparsedGmailHint == null && !looksLikeUnparsedExpense("$title $text")) {
            Log.d("WalleyService", "Mengabaikan notifikasi non-transaksi / acak dari $packageName")
            return
        }

        // Notifikasi kembar: dikirim ulang/diperbarui, dobel kirim, atau transfer yang sama dari bank dan Gmail.
        // Jejaknya disimpan 24 jam sehingga tetap dikenali setelah layanan dimulai ulang (lihat NotificationDedup).
        val event = NotificationEvent(
            key = sbn.key ?: "$packageName|${sbn.id}|${sbn.tag}",
            packageName = packageName,
            whenTime = notification.`when`,
            postTime = now,
            fingerprint = NotificationDedup.fingerprint(appRule.id, title, text),
            signature = parsed?.let { "${it.type.name}|${it.amount.toLong()}" },
            bankSource = parsed != null &&
                (appRule.category == SourceCategory.EMAIL || appRule.category == SourceCategory.M_BANKING)
        )
        if (dedupStore.checkAndRecord(event)) {
            Log.d("WalleyService", "Mengabaikan notifikasi kembar dari $packageName")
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
                    val sourceLabel = parsed.sourceLabelOverride ?: appRule.displayName
                    val rawCombined = "$title: $text"
                    val recentTxs = repo.getAllTransactionsSnapshot()

                    // Kasus A: Notifikasi Top Up e-wallet masuk setelah debit m-banking/email bank (<= 2 menit)
                    if (appRule.category == SourceCategory.E_WALLET &&
                        parsed.type == TransactionType.INCOME &&
                        TopUpTransferDetector.isEWalletTopUpText(parsed.merchant, rawCombined)
                    ) {
                        val matchedBankDebit = TopUpTransferDetector.findMatchingBankDebit(
                            recentTransactions = recentTxs,
                            topUpAmount = parsed.amount,
                            nowMillis = now
                        )
                        if (matchedBankDebit != null) {
                            val reviewNote = TopUpTransferDetector.buildReviewNote(appRule.displayName)
                            val updatedNote = if (matchedBankDebit.note.isNullOrBlank()) {
                                reviewNote
                            } else {
                                "${matchedBankDebit.note} ($reviewNote)"
                            }
                            repo.insertTransaction(
                                matchedBankDebit.copy(
                                    needsReview = true,
                                    note = updatedNote
                                )
                            )
                            sourceRepo.updateLastReadTime(appRule.id, now)
                            BudgetNotifier(applicationContext).notifyNeedsReview(
                                merchant = matchedBankDebit.merchant,
                                sourceName = matchedBankDebit.sourceAppName ?: "Bank",
                                amount = matchedBankDebit.amount,
                                reasonNote = reviewNote
                            )
                            Log.d(
                                "WalleyService",
                                "Top up ${appRule.displayName} cocok dengan debit bank ${matchedBankDebit.id}; pemasukan semu dilewati dan debit ditandai Perlu Ditinjau"
                            )
                            return@launch
                        }
                    }

                    // Kasus B: Notifikasi debit m-banking/email bank masuk setelah Top Up e-wallet (<= 2 menit)
                    var flaggedTopUpReviewNote: String? = null
                    if ((appRule.category == SourceCategory.M_BANKING || appRule.category == SourceCategory.EMAIL) &&
                        parsed.type == TransactionType.EXPENSE
                    ) {
                        val matchedTopUp = TopUpTransferDetector.findMatchingEWalletTopUp(
                            recentTransactions = recentTxs,
                            debitAmount = parsed.amount,
                            nowMillis = now
                        )
                        if (matchedTopUp != null) {
                            repo.deleteTransaction(matchedTopUp.id)
                            flaggedTopUpReviewNote = TopUpTransferDetector.buildReviewNote(
                                matchedTopUp.sourceAppName ?: "e-wallet"
                            )
                            Log.d(
                                "WalleyService",
                                "Debit bank cocok dengan top up e-wallet ${matchedTopUp.id}; top up semu dihapus dan debit ditandai Perlu Ditinjau"
                            )
                        }
                    }

                    // Kasus C: Jika m-banking mencatat transaksi penuh, hapus placeholder Gmail terpotong (-Rp 0)
                    // dari bank yang sama yang sempat masuk lebih dulu dalam jendela anti-dobel.
                    if (appRule.category == SourceCategory.M_BANKING) {
                        val gmailPlaceholder = NotificationDedup.findMatchingUnparsedGmailPlaceholder(
                            recentTransactions = recentTxs,
                            bankSourceName = sourceLabel,
                            txType = parsed.type.name,
                            nowMillis = now
                        )
                        if (gmailPlaceholder != null) {
                            repo.deleteTransaction(gmailPlaceholder.id)
                            Log.d(
                                "WalleyService",
                                "Placeholder Gmail terpotong ${gmailPlaceholder.id} diganti oleh notifikasi lengkap $sourceLabel"
                            )
                        }
                    }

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
                        needsReview = flaggedTopUpReviewNote != null,
                        sourceAppName = sourceLabel,
                        rawText = rawCombined,
                        note = flaggedTopUpReviewNote
                    )
                    // Satu transfer bisa dikabarkan dua notifikasi berbeda dari bank yang sama: simpan satu, pakai yang bernama.
                    recordMutex.withLock {
                        val twin = NotificationDedup.findSameBankTwin(repo.getAllTransactionsSnapshot(), entity)
                        when {
                            twin == null -> repo.insertTransaction(entity)
                            NotificationDedup.isGenericMerchant(twin.merchant) -> repo.insertTransaction(
                                entity.copy(
                                    id = twin.id,
                                    timestamp = twin.timestamp,
                                    needsReview = entity.needsReview || twin.needsReview,
                                    note = entity.note ?: twin.note
                                )
                            )
                        }
                        if (twin != null) {
                            sourceRepo.updateLastReadTime(appRule.id, now)
                            Log.d("WalleyService", "Notifikasi kedua untuk transfer yang sama dari $sourceLabel digabung")
                            return@launch
                        }
                    }
                    sourceRepo.updateLastReadTime(appRule.id, now)
                    if (flaggedTopUpReviewNote != null) {
                        BudgetNotifier(applicationContext).notifyNeedsReview(
                            merchant = entity.merchant,
                            sourceName = sourceLabel,
                            amount = entity.amount,
                            reasonNote = flaggedTopUpReviewNote
                        )
                    }
                    Log.d("WalleyService", "Transaksi otomatis berhasil dicatat: ${parsed.type} ${parsed.merchant} - ${parsed.amount}")
                } else if (unparsedGmailHint != null) {
                    val recentTxs = repo.getAllTransactionsSnapshot()
                    if (NotificationDedup.hasRecentMatchingBankTransaction(
                            recentTransactions = recentTxs,
                            bankName = unparsedGmailHint.bankName,
                            likelyType = unparsedGmailHint.likelyType.name,
                            nowMillis = now
                        )
                    ) {
                        Log.d(
                            "WalleyService",
                            "Mengabaikan email Gmail terpotong (${unparsedGmailHint.bankName}) karena push notifikasi m-banking sudah tercatat"
                        )
                        return@launch
                    }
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
                    BudgetNotifier(applicationContext).notifyNeedsReview(
                        merchant = entity.merchant,
                        sourceName = "Gmail • ${unparsedGmailHint.bankName}",
                        amount = 0.0
                    )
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
                    BudgetNotifier(applicationContext).notifyNeedsReview(
                        merchant = entity.merchant,
                        sourceName = appRule.displayName,
                        amount = 0.0
                    )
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
        private val stateLock = Any()
        private val connectedInstances = mutableSetOf<WalleyNotificationListenerService>()
        private val recordMutex = Mutex()
        private val _isListenerConnected = MutableStateFlow(false)
        val isListenerConnected: StateFlow<Boolean> = _isListenerConnected.asStateFlow()
    }

}
