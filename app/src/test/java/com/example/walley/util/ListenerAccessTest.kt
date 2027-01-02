package com.example.walley.util

import com.example.walley.service.WalleyNotificationListenerService
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenerAccessTest {

    private val service = "com.example.walley.service.WalleyNotificationListenerService"

    @Test
    fun granted_whenPackageIsListed() {
        assertTrue(ListenerAccess.isGranted("com.lain/com.lain.Layanan:com.example.walley/$service", "com.example.walley"))
    }

    @Test
    fun notGranted_whenOnlyOldAppIsListed() {
        assertFalse(ListenerAccess.isGranted("com.example.walleyapp/$service", "com.example.walley"))
    }

    @Test
    fun notGranted_whenListIsEmpty() {
        assertFalse(ListenerAccess.isGranted(null, "com.example.walley"))
        assertFalse(ListenerAccess.isGranted("", "com.example.walley"))
    }

    @Test
    fun detectsAndroid15SystemRedactedNotificationText() {
        assertTrue(
            WalleyNotificationListenerService.isSystemRedactedNotification(
                title = "Livin' by Mandiri",
                text = "Sensitive notification content hidden"
            )
        )
        assertTrue(
            WalleyNotificationListenerService.isSystemRedactedNotification(
                title = "DANA",
                text = "Konten notifikasi sensitif disembunyikan"
            )
        )
        assertTrue(
            WalleyNotificationListenerService.isSystemRedactedNotification(
                title = "BCA",
                text = "Konten tersembunyi sistem",
                systemRedactedString = "Konten tersembunyi sistem"
            )
        )
        assertFalse(
            WalleyNotificationListenerService.isSystemRedactedNotification(
                title = "DANA",
                text = "Pembayaran Rp 15.000 ke Warung berhasil"
            )
        )
    }
}
