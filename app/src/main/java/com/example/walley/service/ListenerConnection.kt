package com.example.walley.service

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Status sambungan [WalleyNotificationListenerService] yang sebenarnya, bukan sekadar izinnya. */
object ListenerConnection {
    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected

    private val _waitingSince = MutableStateFlow(SystemClock.elapsedRealtime())

    /** Awal menunggu sambungan (elapsedRealtime), dipakai bersama agar semua layar sepakat kapan memberi peringatan. */
    val waitingSince: StateFlow<Long> = _waitingSince

    /** Dipanggil saat aplikasi kembali aktif. */
    fun restartWaiting() {
        _waitingSince.value = SystemClock.elapsedRealtime()
    }

    internal fun update(connected: Boolean) {
        if (_isConnected.value && !connected) restartWaiting()
        _isConnected.value = connected
    }
}
