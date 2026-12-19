package com.example.walley.util

import com.example.walley.model.BudgetHistoryRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class BudgetHistoryTest {

    private fun millis(year: Int, month0: Int, day: Int): Long =
        Calendar.getInstance().apply {
            clear()
            set(year, month0, day, 12, 0)
        }.timeInMillis

    private val now = millis(2026, Calendar.DECEMBER, 18)

    @Test
    fun monthKey_isZeroPadded() {
        assertEquals("2026-01", BudgetHistoryRules.monthKey(2026, Calendar.JANUARY))
        assertEquals("2026-12", BudgetHistoryRules.monthKey(now))
        assertEquals("2026-11", BudgetHistoryRules.previousMonthKey(now))
        assertEquals("2025-12", BudgetHistoryRules.previousMonthKey(millis(2026, Calendar.JANUARY, 31)))
    }

    @Test
    fun limitForMonth_usesLatestEntryAtOrBeforeMonth() {
        val history = mapOf("2026-09" to 3_000_000.0, "2026-12" to 3_500_000.0)
        assertEquals(3_000_000.0, BudgetHistoryRules.limitForMonth("2026-11", history, 9.0)!!, 0.0)
        assertEquals(3_500_000.0, BudgetHistoryRules.limitForMonth("2026-12", history, 9.0)!!, 0.0)
        // Sebelum entri pertama: memakai batas paling awal yang diketahui.
        assertEquals(3_000_000.0, BudgetHistoryRules.limitForMonth("2026-07", history, 9.0)!!, 0.0)
    }

    @Test
    fun limitForMonth_emptyHistory_usesFallback() {
        assertEquals(2_000_000.0, BudgetHistoryRules.limitForMonth("2026-05", emptyMap(), 2_000_000.0)!!, 0.0)
        assertNull(BudgetHistoryRules.limitForMonth("2026-05", emptyMap(), null))
    }

    @Test
    fun recordMonthly_firstChange_keepsOldLimitForPastMonths() {
        val result = BudgetHistoryRules.recordMonthly(
            history = emptyMap(),
            currentKey = "2026-12",
            previousKey = "2026-11",
            newMonthly = 3_500_000.0,
            previousMonthly = 3_000_000.0
        )
        assertEquals(mapOf("2026-11" to 3_000_000.0, "2026-12" to 3_500_000.0), result)
        assertEquals(3_000_000.0, BudgetHistoryRules.limitForMonth("2026-10", result, null)!!, 0.0)
    }

    @Test
    fun recordMonthly_newUser_onlyCurrentMonth() {
        val result = BudgetHistoryRules.recordMonthly(emptyMap(), "2026-12", "2026-11", 2_000_000.0, null)
        assertEquals(mapOf("2026-12" to 2_000_000.0), result)
    }

    @Test
    fun recordMonthly_sameMonthTwice_overwrites() {
        val first = BudgetHistoryRules.recordMonthly(emptyMap(), "2026-12", "2026-11", 2_000_000.0, null)
        val second = BudgetHistoryRules.recordMonthly(first, "2026-12", "2026-11", 2_500_000.0, 2_000_000.0)
        assertEquals(mapOf("2026-12" to 2_500_000.0), second)
    }

    @Test
    fun recordMonthly_keepsAtMostMaxEntries() {
        var history = emptyMap<String, Double>()
        for (i in 0 until 40) {
            val key = BudgetHistoryRules.monthKey(2023 + i / 12, i % 12)
            history = BudgetHistoryRules.recordMonthly(history, key, "x", 1_000.0 + i, null)
        }
        assertEquals(BudgetHistoryRules.MAX_ENTRIES, history.size)
        assertTrue(history.containsKey("2026-04"))
        assertTrue(!history.containsKey("2023-01"))
    }

    @Test
    fun build_sixMonths_oldestFirst_withStatusPerMonth() {
        val expenses = listOf(
            ExpenseEntry(3_400_000.0, millis(2026, Calendar.NOVEMBER, 10)),
            ExpenseEntry(2_500_000.0, millis(2026, Calendar.OCTOBER, 3)),
            ExpenseEntry(1_000_000.0, millis(2026, Calendar.DECEMBER, 2)),
            ExpenseEntry(500_000.0, millis(2026, Calendar.MAY, 5)) // di luar jendela, hanya pembanding Juni
        )
        val history = mapOf("2026-11" to 3_000_000.0, "2026-12" to 3_500_000.0)

        val result = BudgetHistory.build(expenses, history, fallbackLimit = 3_500_000.0, nowMillis = now)

        assertEquals(listOf("2026-07", "2026-08", "2026-09", "2026-10", "2026-11", "2026-12"), result.map { it.monthKey })
        assertEquals(MonthStatus.NO_DATA, result[0].status)
        assertEquals(MonthStatus.NEAR_LIMIT, result[3].status) // 2,5 jt dari 3 jt = 83%
        assertEquals(MonthStatus.OVER_LIMIT, result[4].status) // 3,4 jt dari 3 jt
        assertEquals(113, result[4].usedPercent)
        assertEquals(MonthStatus.SAFE, result[5].status)
        assertEquals(3_500_000.0, result[5].limit!!, 0.0)
        assertTrue(result[5].isCurrentMonth)
        // Desember 1 jt dibanding November 3,4 jt.
        assertEquals((1_000_000.0 - 3_400_000.0) / 3_400_000.0, result[5].changeFromPrevious!!, 1e-9)
        assertNull(result[3].changeFromPrevious) // September kosong
    }

    @Test
    fun build_noLimit_marksNoLimit() {
        val result = BudgetHistory.build(
            listOf(ExpenseEntry(100_000.0, millis(2026, Calendar.DECEMBER, 1))),
            emptyMap(),
            fallbackLimit = null,
            nowMillis = now
        )
        assertEquals(MonthStatus.NO_LIMIT, result.last().status)
        assertNull(result.last().usedPercent)
    }

    @Test
    fun build_undatedExpense_countsInCurrentMonth() {
        val result = BudgetHistory.build(listOf(ExpenseEntry(50_000.0, 0L)), emptyMap(), null, now)
        assertEquals(50_000.0, result.last().spent, 0.0)
    }

    @Test
    fun build_acrossYearBoundary() {
        val result = BudgetHistory.build(emptyList(), emptyMap(), null, millis(2027, Calendar.FEBRUARY, 1))
        assertEquals(listOf("2026-09", "2026-10", "2026-11", "2026-12", "2027-01", "2027-02"), result.map { it.monthKey })
    }

    @Test
    fun stats_ignoresEmptyAndRunningMonth() {
        val expenses = listOf(
            ExpenseEntry(3_400_000.0, millis(2026, Calendar.NOVEMBER, 10)),
            ExpenseEntry(2_000_000.0, millis(2026, Calendar.OCTOBER, 10)),
            ExpenseEntry(3_100_000.0, millis(2026, Calendar.DECEMBER, 2))
        )
        val stats = BudgetHistory.stats(BudgetHistory.build(expenses, emptyMap(), 3_000_000.0, now))
        assertEquals(3, stats.monthsWithData)
        // Rata-rata dan bulan paling hemat hanya dari bulan yang sudah selesai (Oktober dan November).
        assertEquals(2_700_000.0, stats.averageSpent, 0.0)
        assertEquals("2026-10", stats.lowestMonth!!.monthKey)
        // Bulan berjalan yang sudah melebihi batas tetap dihitung.
        assertEquals(2, stats.monthsOverLimit)
    }
}
