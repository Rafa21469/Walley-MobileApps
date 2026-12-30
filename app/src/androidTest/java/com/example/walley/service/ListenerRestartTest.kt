package com.example.walley.service

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.walley.util.NotificationPermissionHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Menyambungkan ulang layanan secara paksa tidak boleh menghilangkan izin akses notifikasi. */
@RunWith(AndroidJUnit4::class)
class ListenerRestartTest {

    @Test
    fun restart_keepsAccessAndConnection() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val component = "${context.packageName}/${WalleyNotificationListenerService::class.java.name}"
        instrumentation.uiAutomation.executeShellCommand("cmd notification allow_listener $component").close()

        runBlocking {
            withTimeout(20_000) { ListenerConnection.isConnected.first { it } }
            NotificationPermissionHelper.restartNotificationListener(context)
            // Android memproses perubahan komponen setelah jeda singkat.
            delay(5_000)
            withTimeout(20_000) { ListenerConnection.isConnected.first { it } }
        }
        assertTrue(ListenerConnection.isConnected.value)
        assertTrue(NotificationPermissionHelper.isNotificationAccessGranted(context))
    }
}
