package com.example.walley.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SummaryDonutDataTest {

    @Test
    fun incomeBySource_emptyOrNonPositive_returnsEmpty() {
        assertTrue(SummaryDonutData.incomeBySource(emptyList()).isEmpty())
        assertTrue(SummaryDonutData.incomeBySource(listOf("Gaji" to 0.0, "Bonus" to -5.0)).isEmpty())
    }

    @Test
    fun incomeBySource_singleSource_isWhole() {
        val result = SummaryDonutData.incomeBySource(listOf("Kiriman Orang Tua" to 2_000_000.0))
        assertEquals(1, result.size)
        assertEquals("Kiriman Orang Tua", result[0].name)
        assertEquals(100, result[0].percent)
        assertEquals(1f, result[0].fraction, 0.0001f)
    }

    @Test
    fun incomeBySource_mergesSameNameIgnoringCaseAndSpaces_keepsFirstSpelling() {
        val result = SummaryDonutData.incomeBySource(
            listOf("Kiriman Orang Tua" to 1_000_000.0, " kiriman orang tua " to 500_000.0, "Honor" to 500_000.0)
        )
        assertEquals(listOf("Kiriman Orang Tua", "Honor"), result.map { it.name })
        assertEquals(1_500_000.0, result[0].amount, 0.01)
        assertEquals(listOf(75, 25), result.map { it.percent })
    }

    @Test
    fun incomeBySource_moreThanMax_restMergedIntoLainnya() {
        val result = SummaryDonutData.incomeBySource(
            listOf("A" to 500.0, "B" to 400.0, "C" to 300.0, "D" to 200.0, "E" to 60.0, "F" to 40.0),
            maxSources = 4
        )
        assertEquals(listOf("A", "B", "C", "D", "Lainnya"), result.map { it.name })
        assertEquals(100.0, result.last().amount, 0.01)
        assertEquals(100, result.sumOf { it.percent })
    }

    @Test
    fun incomeBySource_blankMerchant_countsAsLainnya() {
        val result = SummaryDonutData.incomeBySource(listOf("" to 100.0, "Gaji" to 300.0))
        assertEquals(listOf("Gaji", "Lainnya"), result.map { it.name })
    }

    @Test
    fun cashflow_bothPresent_incomeFirst() {
        val result = SummaryDonutData.cashflow(income = 2_000_000.0, expense = 815_000.0)
        assertEquals(listOf("Pemasukan", "Pengeluaran"), result.map { it.name })
        assertEquals(100, result.sumOf { it.percent })
        assertEquals(71, result[0].percent)
    }

    @Test
    fun cashflow_onlyOneSide_skipsZero() {
        assertEquals(listOf("Pengeluaran"), SummaryDonutData.cashflow(0.0, 50_000.0).map { it.name })
        assertTrue(SummaryDonutData.cashflow(0.0, 0.0).isEmpty())
    }

    @Test
    fun remainingPercent_ofIncome() {
        assertEquals(59, SummaryDonutData.remainingPercent(income = 2_000_000.0, expense = 815_000.0))
        assertEquals(0, SummaryDonutData.remainingPercent(income = 100.0, expense = 150.0))
        assertEquals(null, SummaryDonutData.remainingPercent(income = 0.0, expense = 10.0))
    }
}
