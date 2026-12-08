package com.example.walley.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class DayGroupLabelTest {

    private val tz: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")
    private val fallback = SimpleDateFormat("EEE, dd MMM yyyy", Locale("id", "ID")).apply { timeZone = tz }

    /** month: 1-12. */
    private fun at(year: Int, month: Int, day: Int, hour: Int = 12, minute: Int = 0): Long =
        Calendar.getInstance(tz).apply {
            clear()
            set(year, month - 1, day, hour, minute, 0)
        }.timeInMillis

    private fun label(tx: Long, now: Long) = DayGroupLabel.format(tx, now, fallback, tz)

    @Test
    fun sameDay_isToday() {
        assertEquals("Hari ini", label(at(2026, 12, 3, 0, 1), at(2026, 12, 3, 23, 59)))
        assertEquals("Hari ini", label(at(2026, 12, 3, 9), at(2026, 12, 3, 9)))
    }

    @Test
    fun previousDay_isYesterday() {
        assertEquals("Kemarin", label(at(2026, 12, 2, 23, 59), at(2026, 12, 3, 0, 1)))
        assertEquals("Kemarin", label(at(2026, 12, 2, 0, 1), at(2026, 12, 3, 23, 59)))
    }

    @Test
    fun monthChange_isYesterday() {
        assertEquals("Kemarin", label(at(2027, 1, 31), at(2027, 2, 1)))
        assertEquals("Kemarin", label(at(2026, 11, 30), at(2026, 12, 1)))
    }

    @Test
    fun yearChange_dec31ToJan1_isYesterday() {
        assertEquals("Kemarin", label(at(2026, 12, 31, 23, 30), at(2027, 1, 1, 0, 15)))
        // Tanggal yang sama tahun lalu bukan "Hari ini".
        assertEquals(fallback.format(java.util.Date(at(2026, 1, 1))), label(at(2026, 1, 1), at(2027, 1, 1)))
    }

    @Test
    fun leapYear_isHandled() {
        assertEquals("Kemarin", label(at(2028, 2, 28), at(2028, 2, 29)))
        assertEquals("Kemarin", label(at(2028, 2, 29), at(2028, 3, 1)))
        assertEquals("Hari ini", label(at(2028, 2, 29, 8), at(2028, 2, 29, 20)))
        // Tahun bukan kabisat: 28 Feb langsung ke 1 Mar.
        assertEquals("Kemarin", label(at(2027, 2, 28), at(2027, 3, 1)))
    }

    @Test
    fun twoDaysAgo_usesFullDate() {
        val tx = at(2026, 12, 1)
        assertEquals(fallback.format(java.util.Date(tx)), label(tx, at(2026, 12, 3)))
        val txOverYear = at(2026, 12, 30)
        assertEquals(fallback.format(java.util.Date(txOverYear)), label(txOverYear, at(2027, 1, 1)))
    }

    @Test
    fun futureDate_usesFullDate() {
        val tomorrow = at(2026, 12, 4)
        assertEquals(fallback.format(java.util.Date(tomorrow)), label(tomorrow, at(2026, 12, 3)))
        val nextYear = at(2027, 1, 1)
        assertEquals(fallback.format(java.util.Date(nextYear)), label(nextYear, at(2026, 12, 31)))
    }

    @Test
    fun dayKey_sameDay_isEqual() {
        assertEquals(DayGroupLabel.dayKey(at(2026, 12, 3, 0, 0), tz), DayGroupLabel.dayKey(at(2026, 12, 3, 23, 59), tz))
    }

    @Test
    fun dayKey_changesAfterMidnight_monthAndYear() {
        assertNotEquals(DayGroupLabel.dayKey(at(2026, 12, 3, 23, 59), tz), DayGroupLabel.dayKey(at(2026, 12, 4, 0, 1), tz))
        assertNotEquals(DayGroupLabel.dayKey(at(2027, 1, 31), tz), DayGroupLabel.dayKey(at(2027, 2, 1), tz))
        assertNotEquals(DayGroupLabel.dayKey(at(2026, 12, 31, 23, 59), tz), DayGroupLabel.dayKey(at(2027, 1, 1, 0, 1), tz))
        // Hari ke-n yang sama di tahun berbeda tidak boleh dianggap sama.
        assertNotEquals(DayGroupLabel.dayKey(at(2026, 6, 1), tz), DayGroupLabel.dayKey(at(2027, 6, 1), tz))
    }

    @Test
    fun backgroundOverMidnight_labelsShiftWhenRecomputed() {
        // Aplikasi dibuka 3 Des 23.55, lalu kembali aktif 4 Des 08.00.
        val before = at(2026, 12, 3, 23, 55)
        val after = at(2026, 12, 4, 8, 0)
        val txToday = at(2026, 12, 3, 21, 0)
        val txYesterday = at(2026, 12, 2, 10, 0)

        assertEquals("Hari ini", label(txToday, before))
        assertEquals("Kemarin", label(txYesterday, before))

        // Kunci hari berubah, sehingga ViewModel menghitung ulang label.
        assertNotEquals(DayGroupLabel.dayKey(before, tz), DayGroupLabel.dayKey(after, tz))
        assertEquals("Kemarin", label(txToday, after))
        assertEquals(fallback.format(java.util.Date(txYesterday)), label(txYesterday, after))
    }

    @Test
    fun missingTimestamp_isToday() {
        assertEquals("Hari ini", label(0L, at(2026, 12, 3)))
    }
}
