package com.example.walley.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenerHealthTest {

    @Test
    fun withoutAccess_isNoAccess_evenIfStillConnected() {
        assertEquals(ListenerHealth.NO_ACCESS, ListenerHealth.of(hasAccess = false, isConnected = true, waitedMs = 0))
    }

    @Test
    fun connected_isAlwaysConnected() {
        assertEquals(ListenerHealth.CONNECTED, ListenerHealth.of(true, true, 0))
        assertEquals(ListenerHealth.CONNECTED, ListenerHealth.of(true, true, 60_000))
    }

    @Test
    fun notConnected_waitsBeforeWarning() {
        assertEquals(ListenerHealth.CONNECTING, ListenerHealth.of(true, false, ListenerHealth.WARN_AFTER_MS - 1))
        assertEquals(ListenerHealth.DISCONNECTED, ListenerHealth.of(true, false, ListenerHealth.WARN_AFTER_MS))
    }

    @Test
    fun repairRunsBeforeTheUserIsWarned() {
        assertTrue(ListenerHealth.REPAIR_AFTER_MS < ListenerHealth.WARN_AFTER_MS)
    }
}
