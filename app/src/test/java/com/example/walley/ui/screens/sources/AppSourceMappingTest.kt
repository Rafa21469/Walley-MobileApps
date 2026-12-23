package com.example.walley.ui.screens.sources

import com.example.walley.data.local.entity.AppSourceEntity
import com.example.walley.model.SourceCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class AppSourceMappingTest {

    private fun entity(category: String, lastRead: Long? = null, enabled: Boolean = true) =
        AppSourceEntity("dana", "DANA", category, enabled, lastRead)

    @Test
    fun category_isMappedForEachSourceType() {
        assertEquals(SourceCategory.EMAIL, entity("EMAIL").toAppSource().category)
        assertEquals(SourceCategory.E_WALLET, entity("E_WALLET").toAppSource().category)
        assertEquals(SourceCategory.M_BANKING, entity("M_BANKING").toAppSource().category)
    }

    @Test
    fun lastReadTime_isFormatted_andStaysNullWhenNeverRead() {
        val time = Calendar.getInstance().apply { clear(); set(2026, Calendar.JULY, 5, 16, 4) }.timeInMillis
        assertEquals("05 Jul, 16.04", entity("E_WALLET", time).toAppSource().lastReadNotificationTime)
        assertNull(entity("E_WALLET").toAppSource().lastReadNotificationTime)
    }

    @Test
    fun nameAndStatus_areKept() {
        val source = entity("E_WALLET", enabled = false).toAppSource()
        assertEquals("dana", source.packageName)
        assertEquals("DANA", source.appName)
        assertEquals(false, source.isEnabled)
    }
}
