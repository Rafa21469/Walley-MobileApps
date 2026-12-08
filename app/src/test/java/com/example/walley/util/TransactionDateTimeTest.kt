package com.example.walley.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class TransactionDateTimeTest {

    private val wib: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")
    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    /** month: 1-12. */
    private fun local(year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0, second: Int = 0): Long =
        Calendar.getInstance(wib).apply {
            clear()
            set(year, month - 1, day, hour, minute, second)
        }.timeInMillis

    /** Nilai yang dikembalikan DatePicker untuk tanggal tertentu (tengah malam UTC). */
    private fun pickerDate(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance(utc).apply {
            clear()
            set(year, month - 1, day)
        }.timeInMillis

    @Test
    fun toUtcDateMillis_earlyMorningWib_doesNotShiftToPreviousDay() {
        // 3 Des 2026 pukul 01.00 WIB = 2 Des 18.00 UTC; tanggal tetap 3 Des.
        assertEquals(pickerDate(2026, 12, 3), TransactionDateTime.toUtcDateMillis(local(2026, 12, 3, 1, 0), wib))
        assertEquals(pickerDate(2026, 12, 3), TransactionDateTime.toUtcDateMillis(local(2026, 12, 3, 23, 59), wib))
    }

    @Test
    fun withDate_keepsTimeAndChangesDate() {
        val original = local(2026, 12, 6, 14, 30, 45)
        val result = TransactionDateTime.withDate(original, pickerDate(2026, 12, 5), wib)
        assertEquals(local(2026, 12, 5, 14, 30, 45), result)
    }

    @Test
    fun withDate_monthYearAndLeapYear() {
        val original = local(2027, 1, 1, 8, 15)
        assertEquals(local(2026, 12, 31, 8, 15), TransactionDateTime.withDate(original, pickerDate(2026, 12, 31), wib))
        assertEquals(local(2028, 2, 29, 8, 15), TransactionDateTime.withDate(original, pickerDate(2028, 2, 29), wib))
        assertEquals(local(2026, 11, 30, 8, 15), TransactionDateTime.withDate(original, pickerDate(2026, 11, 30), wib))
    }

    @Test
    fun withTime_changesHourMinuteOnly() {
        val original = local(2026, 12, 6, 14, 30, 45)
        assertEquals(local(2026, 12, 6, 9, 5, 0), TransactionDateTime.withTime(original, 9, 5, wib))
        assertEquals(local(2026, 12, 6, 0, 0, 0), TransactionDateTime.withTime(original, 0, 0, wib))
        assertEquals(local(2026, 12, 6, 23, 59, 0), TransactionDateTime.withTime(original, 23, 59, wib))
    }

    @Test
    fun withTime_sameHourMinute_keepsOriginalExactly() {
        val original = local(2026, 12, 6, 14, 30, 45) + 123
        assertEquals(original, TransactionDateTime.withTime(original, 14, 30, wib))
    }

    @Test
    fun hourAndMinuteOf() {
        val ts = local(2026, 12, 6, 7, 9)
        assertEquals(7, TransactionDateTime.hourOf(ts, wib))
        assertEquals(9, TransactionDateTime.minuteOf(ts, wib))
    }

    @Test
    fun futureCheck() {
        val now = local(2026, 12, 6, 16, 0)
        assertFalse(TransactionDateTime.isInFuture(now, now))
        assertFalse(TransactionDateTime.isInFuture(local(2026, 12, 6, 15, 59), now))
        assertTrue(TransactionDateTime.isInFuture(local(2026, 12, 6, 16, 1), now))
        assertTrue(TransactionDateTime.isInFuture(local(2026, 12, 7, 0, 0), now))
    }

    @Test
    fun selectableDates_upToTodayOnly() {
        val now = local(2026, 12, 6, 0, 30) // dini hari WIB, masih 5 Des di UTC
        assertTrue(TransactionDateTime.isSelectableDate(pickerDate(2026, 12, 6), now, wib))
        assertTrue(TransactionDateTime.isSelectableDate(pickerDate(2025, 1, 1), now, wib))
        assertFalse(TransactionDateTime.isSelectableDate(pickerDate(2026, 12, 7), now, wib))
    }
}
