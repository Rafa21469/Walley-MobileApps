package com.example.walley.util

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
    private const val CROSS_SOURCE_WINDOW_MS = 120_000L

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
}
