package com.example.walley.util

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
}
