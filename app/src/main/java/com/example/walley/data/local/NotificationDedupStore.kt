package com.example.walley.data.local

import android.content.Context
import com.example.walley.util.NotificationDedup
import com.example.walley.util.NotificationEvent

/**
 * Menyimpan jejak notifikasi transaksi yang sudah dicatat (24 jam terakhir) supaya notifikasi kembar
 * tetap dikenali walaupun layanan pembaca notifikasi dimulai ulang oleh sistem.
 */
class NotificationDedupStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** true jika [event] kembar dengan notifikasi yang sudah dicatat; jika tidak, jejaknya disimpan. */
    fun checkAndRecord(
        event: NotificationEvent,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean = synchronized(LOCK) {
        val effectiveNow = maxOf(nowMillis, event.postTime)
        val recent = NotificationDedup.prune(
            NotificationDedup.deserialize(prefs.getString(KEY_EVENTS, "") ?: ""),
            now = effectiveNow
        )
        if (NotificationDedup.isDuplicate(event, recent)) return true
        prefs.edit().putString(KEY_EVENTS, NotificationDedup.serialize(recent + event)).apply()
        false
    }

    private companion object {
        const val PREFS_NAME = "walley_notification_dedup"
        const val KEY_EVENTS = "events"
        val LOCK = Any()
    }
}
