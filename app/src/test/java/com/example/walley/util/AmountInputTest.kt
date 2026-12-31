package com.example.walley.util

import androidx.compose.ui.text.AnnotatedString
import com.example.walley.ui.components.ThousandsSeparatorTransformation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountInputTest {

    @Test
    fun group_addsDots_forThousandsUntilBillions() {
        val expected = mapOf(
            "" to "", "5" to "5", "500" to "500", "1000" to "1.000", "15000" to "15.000", "150000" to "150.000",
            "1500000" to "1.500.000", "25000000" to "25.000.000", "1000000000" to "1.000.000.000"
        )
        expected.forEach { (digits, shown) -> assertEquals(shown, AmountInput.group(digits)) }
    }

    @Test
    fun clean_keepsOnlyDigits() {
        assertEquals("15000", AmountInput.clean("15000,"))
        assertEquals("15000", AmountInput.clean("-15 000."))
        assertEquals("1500", AmountInput.clean("15.00"))
        assertEquals("5", AmountInput.clean("005"))
        assertEquals("", AmountInput.clean("0"))
    }

    @Test
    fun clean_pastedRupiah_ignoresCents() {
        assertEquals("15000", AmountInput.clean("Rp 15.000"))
        assertEquals("15000", AmountInput.clean("Rp15.000,00"))
        assertEquals("1500000", AmountInput.clean("1,500,000.50"))
    }

    @Test
    fun parse_and_fromAmount_roundTrip() {
        assertEquals(1_500_000.0, AmountInput.parse("1500000")!!, 0.0)
        assertNull(AmountInput.parse(""))
        assertEquals("1500000", AmountInput.fromAmount(1_500_000.0))
        assertEquals("", AmountInput.fromAmount(0.0))
    }

    @Test
    fun cursor_staysNextToTheSameDigit() {
        val result = ThousandsSeparatorTransformation.filter(AnnotatedString("1500000"))
        assertEquals("1.500.000", result.text.text)
        for (offset in 0..7) {
            val shown = result.offsetMapping.originalToTransformed(offset)
            assertEquals(offset, result.offsetMapping.transformedToOriginal(shown))
        }
        assertEquals(9, result.offsetMapping.originalToTransformed(7))
        assertEquals(0, ThousandsSeparatorTransformation.filter(AnnotatedString("")).offsetMapping.originalToTransformed(0))
    }
}
