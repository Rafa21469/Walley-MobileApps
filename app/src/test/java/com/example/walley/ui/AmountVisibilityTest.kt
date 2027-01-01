package com.example.walley.ui

import com.example.walley.ui.components.rupiahText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AmountVisibilityTest {

    @Test
    fun hiddenAmount_showsNoDigits_andSameLengthForAnyAmount() {
        val small = rupiahText(500.0, hidden = true)
        val large = rupiahText(25_000_000.0, hidden = true)
        assertTrue(small.none { it.isDigit() })
        assertEquals("panjangnya tidak boleh membocorkan besar nominal", small, large)
    }

    @Test
    fun visibleAmount_isUnchanged() {
        assertTrue(rupiahText(1_500_000.0, hidden = false).endsWith("1.500.000"))
    }
}
