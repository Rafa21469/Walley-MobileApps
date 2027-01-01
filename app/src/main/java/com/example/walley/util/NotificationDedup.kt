package com.example.walley.util

import com.example.walley.data.local.entity.TransactionEntity
import java.security.MessageDigest

/**
 * Jejak satu notifikasi transaksi yang sudah dicatat, untuk mengenali notifikasi kembar.
 *
 * @param key kunci notifikasi dari Android (`StatusBarNotification.key`).
 * @param whenTime waktu notifikasi menurut aplikasinya (`Notification.when`), 0 jika tidak diketahui.
 * @param postTime waktu notifikasi diterima HP.
 * @param fingerprint sidik isi notifikasi (sumber + judul + teks).
 * @param signature ringkasan hasil parse, misalnya "EXPENSE|5000"; null jika tidak ter-parse.
 * @param bankSource true untuk m-banking dan Gmail (satu transfer bisa muncul di keduanya).
 */
data class NotificationEvent(
    val key: String,
    val packageName: String,
    val whenTime: Long,
    val postTime: Long,
    val fingerprint: String,
    val signature: String?,
    val bankSource: Boolean
)

/**
 * Aturan notifikasi kembar. Murni Kotlin supaya bisa diuji tanpa Android.
 *
 * - Notifikasi yang sama dikirim ulang atau diperbarui (kunci dan waktu notifikasi sama) tidak dicatat
 *   lagi, berapa lama pun jaraknya.
 * - Isi sama persis yang muncul hampir bersamaan (dobel kirim) dianggap satu.
 * - Isi sama persis dari dua aplikasi milik sumber yang sama (Shopee dan ShopeePay) dalam 15 detik dianggap satu.
 * - Pembayaran identik yang memang terjadi dua kali (waktu notifikasinya berbeda) tetap dicatat dua kali.
 * - Transfer yang sama dari aplikasi bank dan email Gmail dalam 2 menit dianggap satu; dua transfer dengan
 *   nominal sama dari aplikasi yang sama tetap dua transaksi.
 */
object NotificationDedup {

    /** Lama jejak notifikasi disimpan. */
    const val RETENTION_MS = 24 * 60 * 60 * 1000L
    const val MAX_EVENTS = 200

    /** Jarak waktu notifikasi yang masih dianggap dobel kirim. */
    private const val SAME_MOMENT_MS = 2_000L
    /** Jarak dua aplikasi dari sumber yang sama (Shopee dan ShopeePay) mengabarkan transaksi yang sama. */
    private const val SISTER_APP_WINDOW_MS = 15_000L
    /** Jendela cadangan jika aplikasi tidak mengisi waktu notifikasi. */
    private const val FALLBACK_WINDOW_MS = 10_000L
    /** Jendela anti-dobel lintas sumber untuk nominal & arah yang persis sama (m-banking <-> Gmail). */
    const val CROSS_SOURCE_WINDOW_MS = 2 * 60_000L
    /** Jarak dua notifikasi berbeda kalimat dari bank yang sama untuk satu transfer. */
    private const val SAME_BANK_TWIN_WINDOW_MS = 60_000L
    /** Jendela lebih ketat untuk email Gmail terpotong (-Rp 0, tanpa nominal) agar tidak memakan transaksi berikutnya. */
    const val UNPARSED_GMAIL_WINDOW_MS = 90_000L
    /** Jendela pencocokan teks mentah di database saat pemindaian susulan (catch-up scan). */
    const val DB_RAW_MATCH_WINDOW_MS = 10 * 60_000L

    fun fingerprint(sourceId: String, title: String, text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest("$sourceId\n$title\n$text".toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    fun isDuplicate(event: NotificationEvent, previous: List<NotificationEvent>): Boolean = previous.any { p ->
        val sameNotification = event.whenTime > 0 && p.key == event.key && p.whenTime == event.whenTime
        val sameContent = p.fingerprint == event.fingerprint
        val sameTransaction = event.signature != null && p.signature == event.signature
        when {
            sameNotification && (sameContent || sameTransaction) -> true
            sameContent -> if (event.whenTime > 0 && p.whenTime > 0) {
                val window = if (p.packageName == event.packageName) SAME_MOMENT_MS else SISTER_APP_WINDOW_MS
                kotlin.math.abs(event.whenTime - p.whenTime) <= window
            } else {
                kotlin.math.abs(event.postTime - p.postTime) < FALLBACK_WINDOW_MS
            }
            event.bankSource && p.bankSource && sameTransaction && p.packageName != event.packageName ->
                kotlin.math.abs(event.postTime - p.postTime) < CROSS_SOURCE_WINDOW_MS
            else -> false
        }
    }

    /** Membuang jejak yang lebih tua dari [RETENTION_MS] dan membatasi jumlahnya. */
    fun prune(events: List<NotificationEvent>, now: Long): List<NotificationEvent> =
        events.filter { now - it.postTime <= RETENTION_MS }.sortedBy { it.postTime }.takeLast(MAX_EVENTS)

    fun serialize(events: List<NotificationEvent>): String = events.joinToString("\n") { e ->
        listOf(
            clean(e.key), clean(e.packageName), e.whenTime.toString(), e.postTime.toString(),
            e.fingerprint, e.signature?.let(::clean) ?: "", if (e.bankSource) "1" else "0"
        ).joinToString("\t")
    }

    fun deserialize(text: String): List<NotificationEvent> = text.lineSequence().mapNotNull { line ->
        val f = line.split("\t")
        if (f.size != 7) return@mapNotNull null
        NotificationEvent(
            key = f[0], packageName = f[1],
            whenTime = f[2].toLongOrNull() ?: return@mapNotNull null,
            postTime = f[3].toLongOrNull() ?: return@mapNotNull null,
            fingerprint = f[4], signature = f[5].ifEmpty { null }, bankSource = f[6] == "1"
        )
    }.toList()

    private fun clean(value: String) = value.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')

    /**
     * Menyamakan nama bank dari aplikasi m-banking (mis. "Livin' by Mandiri") dan label email
     * Gmail (mis. "Gmail • Bank Mandiri" atau "Bank Mandiri") menjadi satu kunci kanonik.
     */
    fun normalizeBankKey(sourceOrBankName: String?): String? {
        val lower = sourceOrBankName?.lowercase()?.trim().orEmpty()
        if (lower.isEmpty()) return null
        return when {
            lower.contains("mandiri") || lower.contains("livin") -> "mandiri"
            lower.contains("bca") || lower.contains("mybca") || lower.contains("blu") -> "bca"
            lower.contains("bni") || lower.contains("wondr") -> "bni"
            lower.contains("bri") || lower.contains("brimo") -> "bri"
            lower.contains("bsi") || lower.contains("byond") -> "bsi"
            lower.contains("seabank") -> "seabank"
            lower.contains("jago") -> "jago"
            lower.contains("cimb") || lower.contains("octo") -> "cimb"
            lower.contains("permata") -> "permata"
            lower.contains("jenius") || lower.contains("btpn") -> "jenius"
            lower.contains("neobank") || lower.contains("bank neo") -> "neobank"
            lower.contains("allo") -> "allo"
            lower.contains("superbank") -> "superbank"
            lower.contains("krom") -> "krom"
            else -> null
        }
    }

    /**
     * True jika aplikasi m-banking bank yang sama sudah mencatat transaksi nyata (nominal > 0)
     * dengan arah yang sama dalam [UNPARSED_GMAIL_WINDOW_MS]. Dipakai untuk mencegah email Gmail
     * yang cuplikannya terpotong (-Rp 0, Perlu ditinjau) menjadi duplikat dari push notif m-banking,
     * tanpa mengabaikan transaksi baru yang terjadi beberapa menit kemudian.
     */
    fun hasRecentMatchingBankTransaction(
        recentTransactions: List<TransactionEntity>,
        bankName: String,
        likelyType: String,
        nowMillis: Long
    ): Boolean {
        val targetBank = normalizeBankKey(bankName) ?: return false
        return recentTransactions.any { tx ->
            val src = tx.sourceAppName.orEmpty()
            tx.amount > 0.0 &&
                tx.type == likelyType &&
                !src.startsWith("Gmail", ignoreCase = true) &&
                normalizeBankKey(src) == targetBank &&
                kotlin.math.abs(nowMillis - tx.timestamp) <= UNPARSED_GMAIL_WINDOW_MS
        }
    }

    /**
     * Mencari entri placeholder Gmail terpotong (amount == 0, needsReview == true) dari bank dan
     * arah yang sama dalam [UNPARSED_GMAIL_WINDOW_MS], supaya otomatis dibersihkan ketika push
     * notifikasi m-banking yang lebih lengkap datang menyusul.
     */
    fun findMatchingUnparsedGmailPlaceholder(
        recentTransactions: List<TransactionEntity>,
        bankSourceName: String,
        txType: String,
        nowMillis: Long
    ): TransactionEntity? {
        val targetBank = normalizeBankKey(bankSourceName) ?: return null
        return recentTransactions
            .filter { tx ->
                val src = tx.sourceAppName.orEmpty()
                tx.needsReview &&
                    tx.amount == 0.0 &&
                    tx.type == txType &&
                    src.startsWith("Gmail", ignoreCase = true) &&
                    normalizeBankKey(src) == targetBank &&
                    kotlin.math.abs(nowMillis - tx.timestamp) <= UNPARSED_GMAIL_WINDOW_MS
            }
            .maxByOrNull { it.timestamp }
    }

    /** Nama bawaan parser saat notifikasi tidak menyebut pihak lain, misalnya "Transfer Masuk Livin' by Mandiri". */
    fun isGenericMerchant(merchant: String): Boolean =
        listOf("Transfer Masuk", "Transfer Keluar", "Transaksi").any { merchant.startsWith("$it ", ignoreCase = true) }

    /**
     * Mencari transaksi otomatis yang sebenarnya sama dengan [new]: bank, arah, dan nominalnya sama, jaraknya
     * paling lama satu menit, dan tepat satu di antaranya tidak menyebut nama pihak lain. Dua transfer yang
     * sama-sama bernama, atau berasal dari bank dan e-wallet, tetap dianggap dua transaksi.
     */
    fun findSameBankTwin(recentTransactions: List<TransactionEntity>, new: TransactionEntity): TransactionEntity? {
        val bank = normalizeBankKey(new.sourceAppName) ?: return null
        return recentTransactions
            .filter { tx ->
                tx.isAutoParsed &&
                    tx.amount == new.amount &&
                    tx.type == new.type &&
                    normalizeBankKey(tx.sourceAppName) == bank &&
                    isGenericMerchant(tx.merchant) != isGenericMerchant(new.merchant) &&
                    kotlin.math.abs(new.timestamp - tx.timestamp) <= SAME_BANK_TWIN_WINDOW_MS
            }
            .maxByOrNull { it.timestamp }
    }

    /**
     * Pengaman tambahan saat memindai ulang notifikasi aktif di panel status (catch-up scan):
     * mencegah pencatatan ganda jika transaksi yang sama sudah tersimpan di SQLite (misalnya
     * dari sesi sebelumnya atau sinkronisasi cloud) meskipun jejak SharedPreferences kosong.
     */
    fun isAlreadyRecordedInDb(
        recentTransactions: List<TransactionEntity>,
        rawCombined: String,
        parsedType: String?,
        parsedAmount: Double?,
        sourceLabel: String,
        postedAtMillis: Long
    ): Boolean {
        val targetBank = normalizeBankKey(sourceLabel)
        return recentTransactions.any { tx ->
            if (!tx.isAutoParsed) return@any false
            val timeDiff = kotlin.math.abs(tx.timestamp - postedAtMillis)

            // 1. Teks mentah notifikasi identik dalam 10 menit
            if (tx.rawText == rawCombined && timeDiff <= DB_RAW_MATCH_WINDOW_MS) {
                return@any true
            }

            // 2. Nominal, arah, dan sumber/bank sama dalam jendela lintas sumber (2 menit)
            if (parsedType != null &&
                parsedAmount != null &&
                parsedAmount > 0.0 &&
                tx.type == parsedType &&
                kotlin.math.abs(tx.amount - parsedAmount) < 0.01 &&
                timeDiff <= CROSS_SOURCE_WINDOW_MS
            ) {
                val txSource = tx.sourceAppName.orEmpty()
                val sameExactSource = txSource.equals(sourceLabel, ignoreCase = true)
                val sameBank = targetBank != null && normalizeBankKey(txSource) == targetBank
                if (sameExactSource || sameBank) return@any true
            }

            false
        }
    }
}
