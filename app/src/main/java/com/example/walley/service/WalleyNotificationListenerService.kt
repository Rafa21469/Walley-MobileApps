package com.example.walley.service

import android.app.Notification
import android.content.Intent
import android.content.res.Resources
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
import com.example.walley.util.DayGroupLabel
import com.example.walley.util.NotificationDedup
import com.example.walley.util.NotificationEvent
import com.example.walley.util.NotificationPermissionHelper
import com.example.walley.util.TopUpTransferDetector
import com.example.walley.util.UnparsedExpenseDetector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID

class WalleyNotificationListenerService : NotificationListenerService() {

    private val dedupStore by lazy { NotificationDedupStore(applicationContext) }

    override fun onListenerConnected() {
        super.onListenerConnected()
        synchronized(stateLock) {
            connectedInstances.add(this)
            _isListenerConnected.value = true
        }
        Log.d("WalleyService", "NotificationListenerService terhubung")
        WalleyListenerWatchdogJobService.ensurePeriodicWatchdogScheduled(applicationContext)
        lastCatchUpScanAtMs = System.currentTimeMillis()
        scanActiveNotifications(reason = "onListenerConnected")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        synchronized(stateLock) {
            connectedInstances.remove(this)
        }
        val anyRemaining = verifyLiveConnection()
        Log.d("WalleyService", "NotificationListenerService terputus (masih aktif lain=$anyRemaining)")
        if (!anyRemaining) {
            NotificationPermissionHelper.requestNotificationListenerRebind(applicationContext)
            WalleyListenerWatchdogJobService.scheduleOneShotHeal(applicationContext, delayMs = 2_000L)
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // Saat pengguna menutup Walley dari Recent Apps (Tutup Semua), jadwalkan pemeriksaan di
        // system_server 2.5 detik kemudian agar segera disambungkan kembali bila ikut dihentikan OEM.
        WalleyListenerWatchdogJobService.ensurePeriodicWatchdogScheduled(applicationContext)
        WalleyListenerWatchdogJobService.scheduleOneShotHeal(applicationContext, delayMs = 2_500L)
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
        processingScope.launch {
            processStatusBarNotification(sbn, isCatchUpScan = false)
        }
    }

    /**
     * Memvalidasi langsung ke NotificationManagerService bahwa token binder mWrapper milik
     * instance ini masih terdaftar resmi dan belum menjadi koneksi zombie.
     */
    private fun isBinderTokenAlive(): Boolean {
        return try {
            activeNotifications != null
        } catch (e: Throwable) {
            Log.w(
                "WalleyService",
                "Token NotificationListenerService sudah tidak dikenali sistem (${e.javaClass.simpleName}): ${e.message}"
            )
            false
        }
    }

    /**
     * Mengambil daftar notifikasi aktif sambil memverifikasi kesehatan token binder.
     * Bila sistem menolak token (null atau SecurityException), instance zombie ini langsung
     * dibersihkan dan pemulihan otomatis dijadwalkan.
     */
    private fun fetchActiveNotificationsOrEvict(): Array<StatusBarNotification>? {
        val result = runCatching { activeNotifications }
        val active = result.getOrNull()
        if (active != null) return active

        val err = result.exceptionOrNull()
        Log.w(
            "WalleyService",
            "Gagal membaca activeNotifications, menandai instance tidak aktif: ${err?.message ?: "null binder"}"
        )
        val anyRemaining = synchronized(stateLock) {
            connectedInstances.remove(this)
            val stillConnected = connectedInstances.isNotEmpty()
            _isListenerConnected.value = stillConnected
            stillConnected
        }
        runCatching { requestUnbind() }
        if (!anyRemaining) {
            WalleyListenerWatchdogJobService.scheduleOneShotHeal(applicationContext, delayMs = 1_200L)
        }
        return null
    }

    /**
     * Memindai notifikasi yang masih menempel di panel status ketika layanan baru saja tersambung
     * kembali (atau saat aplikasi dibuka), sehingga transaksi yang masuk sewaktu layanan sempat
     * tertidur tetap ikut tercatat selama notifikasinya belum dihapus pengguna.
     */
    private fun scanActiveNotifications(reason: String) {
        processingScope.launch {
            val active = fetchActiveNotificationsOrEvict() ?: return@launch
            if (active.isEmpty()) return@launch
            val sorted = active.sortedBy { sbn ->
                sbn.postTime.takeIf { it > 0L } ?: sbn.notification?.`when` ?: 0L
            }
            Log.d("WalleyService", "Memindai ${sorted.size} notifikasi aktif ($reason)")
            for (sbn in sorted) {
                runCatching {
                    processStatusBarNotification(sbn, isCatchUpScan = true)
                }.onFailure { e ->
                    Log.w("WalleyService", "Gagal memindai notifikasi aktif: ${e.message}")
                }
            }
        }
    }

    private suspend fun processStatusBarNotification(
        sbn: StatusBarNotification,
        isCatchUpScan: Boolean
    ) {
        val notification = sbn.notification ?: return

        // Abaikan group summary & ongoing notification (sering memicu duplikat kosong di Android)
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val packageName = sbn.packageName ?: return

        // Filter: HANYA proses jika notifikasi berasal dari aplikasi pembayaran yang didukung
        val appRule = NotificationParserEngine.findAppRule(packageName)
        if (appRule == null) {
            if (!isCatchUpScan) {
                Log.d("WalleyService", "Mengabaikan notifikasi dari aplikasi non-pembayaran: $packageName")
            }
            return
        }

        val nowWall = System.currentTimeMillis()
        val postedAt = sbn.postTime.takeIf { it in 1..(nowWall + 60_000L) } ?: nowWall
        // Saat pemindaian susulan, abaikan notifikasi yang lebih tua dari masa simpan dedup (24 jam).
        if (isCatchUpScan && nowWall - postedAt > NotificationDedup.RETENTION_MS) {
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

        // Deteksi bila Android 15 menyembunyikan isi notifikasi sensitif ("Sensitive notification content hidden")
        if (isSystemRedactedNotification(title, text, getSystemRedactedString())) {
            val isEnabledSource = runCatching {
                AppSourceRepository(applicationContext).isSourceEnabled(appRule.id)
            }.getOrDefault(true)
            if (isEnabledSource) {
                _hasDetectedRedactedNotification.value = true
                Log.w(
                    "WalleyService",
                    "Isi notifikasi dari ${appRule.displayName} ($packageName) disembunyikan oleh fitur privasi notifikasi sensitif sistem"
                )
            }
            return
        }

        val parsed = NotificationParserEngine.parseNotification(packageName, title, text)
        if (parsed != null) {
            _hasDetectedRedactedNotification.value = false
        }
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
                if (!isCatchUpScan) Log.d("WalleyService", "Mengabaikan email Gmail non-transaksi bank")
                return
            }
            if (parsed != null && !NotificationParserEngine.shouldRecordTransaction(appRule, parsed)) {
                if (!isCatchUpScan) Log.d("WalleyService", "Mengabaikan email Gmail tidak valid")
                return
            }
        } else if (parsed != null && !NotificationParserEngine.shouldRecordTransaction(appRule, parsed)) {
            if (!isCatchUpScan) Log.d("WalleyService", "Mengabaikan transaksi ${parsed.type} dari ${appRule.displayName}")
            return
        }

        // Jika tidak ter-parse: hanya simpan needsReview jika benar-benar terlihat seperti pengeluaran nyata
        // atau email bukti transaksi bank yang cuplikannya terpotong
        if (parsed == null && unparsedGmailHint == null && !UnparsedExpenseDetector.looksLikeExpense("$title $text")) {
            if (!isCatchUpScan) Log.d("WalleyService", "Mengabaikan notifikasi non-transaksi / acak dari $packageName")
            return
        }

        processingMutex.withLock {
            try {
                val sourceRepo = AppSourceRepository(applicationContext)
                if (!sourceRepo.isSourceEnabled(appRule.id)) {
                    if (!isCatchUpScan) {
                        Log.d("WalleyService", "Sumber ${appRule.displayName} dinonaktifkan pengguna, dilewati")
                    }
                    return@withLock
                }

                // Notifikasi kembar: dikirim ulang/diperbarui, dobel kirim, atau transfer yang sama dari bank dan Gmail.
                // Jejaknya disimpan 24 jam sehingga tetap dikenali setelah layanan dimulai ulang (lihat NotificationDedup).
                val event = NotificationEvent(
                    key = sbn.key ?: "$packageName|${sbn.id}|${sbn.tag}",
                    packageName = packageName,
                    whenTime = notification.`when`,
                    postTime = postedAt,
                    fingerprint = NotificationDedup.fingerprint(appRule.id, title, text),
                    signature = parsed?.let { "${it.type.name}|${it.amount.toLong()}" },
                    bankSource = parsed != null &&
                        (appRule.category == SourceCategory.EMAIL || appRule.category == SourceCategory.M_BANKING)
                )
                if (dedupStore.checkAndRecord(event, nowMillis = nowWall)) {
                    if (!isCatchUpScan) {
                        Log.d("WalleyService", "Mengabaikan notifikasi kembar dari $packageName")
                    }
                    return@withLock
                }

                Log.d(
                    "WalleyService",
                    "Memproses notifikasi (catchUp=$isCatchUpScan) dari $packageName (${appRule.displayName}): $title | $text"
                )

                val repo = TransactionRepository(applicationContext)
                val rawCombined = "$title: $text"
                val recentTxs = repo.getAllTransactionsSnapshot()
                val dayGroupLabel = DayGroupLabel.format(
                    timestamp = postedAt,
                    nowMillis = nowWall,
                    fallbackFormat = SimpleDateFormat("EEE, dd MMM yyyy", Locale("id", "ID"))
                )

                if (parsed != null && parsed.amount > 0) {
                    val sourceLabel = parsed.sourceLabelOverride ?: appRule.displayName
                    if (isCatchUpScan && NotificationDedup.isAlreadyRecordedInDb(
                            recentTransactions = recentTxs,
                            rawCombined = rawCombined,
                            parsedType = parsed.type.name,
                            parsedAmount = parsed.amount,
                            sourceLabel = sourceLabel,
                            postedAtMillis = postedAt
                        )
                    ) {
                        Log.d("WalleyService", "Lewati catch-up $sourceLabel karena sudah ada di database")
                        return@withLock
                    }

                    // Kasus A: Notifikasi Top Up e-wallet masuk setelah debit m-banking/email bank (<= 2 menit)
                    if (appRule.category == SourceCategory.E_WALLET &&
                        parsed.type == TransactionType.INCOME &&
                        TopUpTransferDetector.isEWalletTopUpText(parsed.merchant, rawCombined)
                    ) {
                        val matchedBankDebit = TopUpTransferDetector.findMatchingBankDebit(
                            recentTransactions = recentTxs,
                            topUpAmount = parsed.amount,
                            nowMillis = postedAt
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
                            sourceRepo.updateLastReadTime(appRule.id, nowWall)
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
                            return@withLock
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
                            nowMillis = postedAt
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
                            nowMillis = postedAt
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
                        timestamp = postedAt,
                        dayGroup = dayGroupLabel,
                        isAutoParsed = true,
                        needsReview = flaggedTopUpReviewNote != null,
                        sourceAppName = sourceLabel,
                        rawText = rawCombined,
                        note = flaggedTopUpReviewNote
                    )
                    // Satu transfer bisa dikabarkan dua notifikasi berbeda dari bank yang sama: simpan satu, pakai yang bernama.
                    val twin = NotificationDedup.findSameBankTwin(repo.getAllTransactionsSnapshot(), entity)
                    when {
                        twin == null -> repo.insertTransaction(entity)
                        NotificationDedup.isGenericMerchant(twin.merchant) -> repo.insertTransaction(
                            entity.copy(
                                id = twin.id,
                                timestamp = twin.timestamp,
                                dayGroup = twin.dayGroup,
                                needsReview = entity.needsReview || twin.needsReview,
                                note = entity.note ?: twin.note
                            )
                        )
                    }
                    sourceRepo.updateLastReadTime(appRule.id, nowWall)
                    if (twin != null) {
                        Log.d("WalleyService", "Notifikasi kedua untuk transfer yang sama dari $sourceLabel digabung")
                        return@withLock
                    }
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
                    val gmailSourceLabel = "Gmail • ${unparsedGmailHint.bankName}"
                    if (isCatchUpScan && NotificationDedup.isAlreadyRecordedInDb(
                            recentTransactions = recentTxs,
                            rawCombined = rawCombined,
                            parsedType = unparsedGmailHint.likelyType.name,
                            parsedAmount = null,
                            sourceLabel = gmailSourceLabel,
                            postedAtMillis = postedAt
                        )
                    ) {
                        Log.d("WalleyService", "Lewati catch-up Gmail terpotong karena sudah ada di database")
                        return@withLock
                    }
                    if (NotificationDedup.hasRecentMatchingBankTransaction(
                            recentTransactions = recentTxs,
                            bankName = unparsedGmailHint.bankName,
                            likelyType = unparsedGmailHint.likelyType.name,
                            nowMillis = postedAt
                        )
                    ) {
                        Log.d(
                            "WalleyService",
                            "Mengabaikan email Gmail terpotong (${unparsedGmailHint.bankName}) karena push notifikasi m-banking sudah tercatat"
                        )
                        return@withLock
                    }
                    val fallbackCategory = if (unparsedGmailHint.likelyType == TransactionType.INCOME) "Pemasukan" else "Lainnya"
                    val entity = TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        merchant = unparsedGmailHint.fallbackMerchant,
                        amount = 0.0,
                        type = unparsedGmailHint.likelyType.name,
                        categoryId = resolveCategoryId(fallbackCategory),
                        categoryName = fallbackCategory,
                        timestamp = postedAt,
                        dayGroup = dayGroupLabel,
                        isAutoParsed = true,
                        needsReview = true,
                        sourceAppName = gmailSourceLabel,
                        rawText = rawCombined
                    )
                    repo.insertTransaction(entity)
                    sourceRepo.updateLastReadTime(appRule.id, nowWall)
                    BudgetNotifier(applicationContext).notifyNeedsReview(
                        merchant = entity.merchant,
                        sourceName = gmailSourceLabel,
                        amount = 0.0
                    )
                    Log.d("WalleyService", "Email transaksi bank terpotong di notifikasi Gmail, ditandai Perlu Ditinjau")
                } else {
                    if (isCatchUpScan && NotificationDedup.isAlreadyRecordedInDb(
                            recentTransactions = recentTxs,
                            rawCombined = rawCombined,
                            parsedType = TransactionType.EXPENSE.name,
                            parsedAmount = null,
                            sourceLabel = appRule.displayName,
                            postedAtMillis = postedAt
                        )
                    ) {
                        Log.d("WalleyService", "Lewati catch-up pengeluaran belum terparse karena sudah ada di database")
                        return@withLock
                    }
                    val entity = TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        merchant = title.ifBlank { "Transaksi ${appRule.displayName}" },
                        amount = 0.0,
                        type = TransactionType.EXPENSE.name,
                        categoryId = resolveCategoryId("Lainnya"),
                        categoryName = "Lainnya",
                        timestamp = postedAt,
                        dayGroup = dayGroupLabel,
                        isAutoParsed = true,
                        needsReview = true,
                        sourceAppName = appRule.displayName,
                        rawText = rawCombined
                    )
                    repo.insertTransaction(entity)
                    sourceRepo.updateLastReadTime(appRule.id, nowWall)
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

    private fun resolveCategoryId(categoryName: String): String {
        // Kategori kustom ikut dikenali (misalnya dari pemetaan merchant yang diubah pengguna).
        return CategoryRepository.getInstance(applicationContext).resolveId(categoryName)
    }

    companion object {
        private const val SCAN_COOLDOWN_MS = 5_000L
        private val stateLock = Any()
        private val processingMutex = Mutex()
        private val processingScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        private val connectedInstances = LinkedHashSet<WalleyNotificationListenerService>()
        private val _isListenerConnected = MutableStateFlow(false)
        val isListenerConnected: StateFlow<Boolean> = _isListenerConnected.asStateFlow()

        private val _hasDetectedRedactedNotification = MutableStateFlow(false)
        val hasDetectedRedactedNotification: StateFlow<Boolean> = _hasDetectedRedactedNotification.asStateFlow()

        @Volatile
        private var lastCatchUpScanAtMs: Long = 0L

        /**
         * Memverifikasi secara nyata ke NotificationManagerService apakah minimal satu instance
         * WalleyNotificationListenerService masih memegang token binder aktif (bukan zombie).
         */
        fun verifyLiveConnection(): Boolean {
            val snapshot = synchronized(stateLock) { connectedInstances.toList() }
            if (snapshot.isEmpty()) {
                _isListenerConnected.value = false
                return false
            }

            val deadInstances = mutableListOf<WalleyNotificationListenerService>()
            var anyAlive = false
            for (instance in snapshot) {
                if (instance.isBinderTokenAlive()) {
                    anyAlive = true
                } else {
                    deadInstances.add(instance)
                }
            }

            if (deadInstances.isNotEmpty()) {
                synchronized(stateLock) {
                    connectedInstances.removeAll(deadInstances.toSet())
                    anyAlive = connectedInstances.isNotEmpty()
                    _isListenerConnected.value = anyAlive
                }
                deadInstances.forEach { dead ->
                    runCatching { dead.requestUnbind() }
                }
            } else {
                _isListenerConnected.value = anyAlive
            }
            return anyAlive
        }

        /**
         * Memanggil requestUnbind() resmi pada seluruh instance yang tersisa di memori agar
         * ManagedServices menaruh komponen ke daftar mSnoozing sehingga requestRebind() berikutnya
         * benar-benar dieksekusi oleh sistem Android (bukan diabaikan sebagai no-op).
         */
        fun unbindAllInstancesForReset(): Boolean {
            val snapshot = synchronized(stateLock) {
                val list = connectedInstances.toList()
                connectedInstances.clear()
                _isListenerConnected.value = false
                list
            }
            snapshot.forEach { instance ->
                runCatching { instance.requestUnbind() }
            }
            return snapshot.isNotEmpty()
        }

        fun clearRedactedNotificationWarning() {
            _hasDetectedRedactedNotification.value = false
        }

        internal fun isSystemRedactedNotification(
            title: String,
            text: String,
            systemRedactedString: String? = null
        ): Boolean {
            val combined = "$title\n$text".lowercase()
            if (!systemRedactedString.isNullOrBlank() &&
                combined.contains(systemRedactedString.trim().lowercase())
            ) {
                return true
            }
            return REDACTED_MARKERS.any { marker -> combined.contains(marker) }
        }

        private fun getSystemRedactedString(): String? {
            return runCatching {
                val sys = Resources.getSystem()
                val resId = sys.getIdentifier("redacted_notification_message", "string", "android")
                if (resId != 0) sys.getString(resId) else null
            }.getOrNull()
        }

        private val REDACTED_MARKERS = listOf(
            "sensitive notification content hidden",
            "konten notifikasi sensitif disembunyikan",
            "isi notifikasi sensitif disembunyikan"
        )

        /**
         * Memindai ulang notifikasi aktif di panel status jika layanan pembaca notifikasi sedang
         * terhubung sehat, dengan batas jeda agar tidak berulang-ulang saat pindah layar.
         */
        fun scanActiveNotificationsIfConnected(reason: String = "resume", force: Boolean = false) {
            val now = System.currentTimeMillis()
            if (!force && now - lastCatchUpScanAtMs < SCAN_COOLDOWN_MS) return
            if (!verifyLiveConnection()) return
            val instance = synchronized(stateLock) { connectedInstances.lastOrNull() } ?: return
            lastCatchUpScanAtMs = now
            instance.scanActiveNotifications(reason)
        }
    }

}
