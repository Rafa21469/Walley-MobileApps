package com.example.walley.model

import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetLimitsTest {

    @Test
    fun noSavedValues_useSharedDefaults() {
        val limits = BudgetLimits()
        assertEquals(3_000_000.0, limits.effectiveMonthly(), 0.0)
        assertEquals(
            listOf(
                "Transport" to 500_000.0,
                "Belanja" to 800_000.0,
                "Hiburan" to 300_000.0
            ),
            limits.effectiveCategories()
        )
    }

    @Test
    fun savedValues_alwaysWinOverDefaults() {
        // Pengguna pernah menyimpan Belanja 1,4 juta dan bulanan 5 juta: nilai bawaan tidak boleh menimpanya.
        val limits = BudgetLimits(
            monthlyLimit = 5_000_000.0,
            categoryLimits = mapOf("Belanja" to 1_400_000.0, "Hiburan" to 250_000.0)
        )
        assertEquals(5_000_000.0, limits.effectiveMonthly(), 0.0)
        val cats = limits.effectiveCategories().toMap()
        assertEquals(1_400_000.0, cats.getValue("Belanja"), 0.0)
        assertEquals(250_000.0, cats.getValue("Hiburan"), 0.0)
        assertEquals(500_000.0, cats.getValue("Transport"), 0.0)
        assertEquals(setOf("Transport", "Belanja", "Hiburan"), cats.keys)
    }

    @Test
    fun readingEffectiveValues_doesNotModifySavedValues() {
        val saved = mapOf("Belanja" to 900_000.0)
        val limits = BudgetLimits(monthlyLimit = null, categoryLimits = saved)
        limits.effectiveCategories()
        limits.effectiveMonthly()
        assertEquals(saved, limits.categoryLimits)
        assertEquals(null, limits.monthlyLimit)
    }

    @Test
    fun categoryOrder_isFixed() {
        assertEquals(
            listOf("Transport", "Belanja", "Hiburan"),
            BudgetLimits(categoryLimits = mapOf("Hiburan" to 1.0, "Belanja" to 2.0)).effectiveCategories().map { it.first }
        )
    }

    @Test
    fun legacyMakanMinumLimit_isNotShownAsCategory() {
        // "Makan & Minum" sudah digabung ke "Belanja": batas lama dengan nama itu tidak ikut ditampilkan.
        val limits = BudgetLimits(categoryLimits = mapOf("Makan & Minum" to 1_000_000.0, "Belanja" to 900_000.0))
        assertEquals(listOf("Belanja" to 900_000.0), limits.configuredCategories())
        assertEquals(listOf("Transport", "Belanja", "Hiburan"), limits.effectiveCategories().map { it.first })
    }

    @Test
    fun budgetConfig_pointsToSameDefaults() {
        assertEquals(BudgetDefaults.MONTHLY_LIMIT, BudgetConfig.MONTHLY_LIMIT, 0.0)
        assertEquals(BudgetDefaults.CATEGORY_LIMITS, BudgetConfig.CATEGORY_LIMITS)
        assertEquals(1_600_000.0, BudgetDefaults.CATEGORY_LIMITS.sumOf { it.second }, 0.0)
    }
}
