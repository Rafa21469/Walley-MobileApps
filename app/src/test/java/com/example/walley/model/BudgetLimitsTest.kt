package com.example.walley.model

import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetLimitsTest {

    @Test
    fun noSavedValues_areEmpty_notDefaults() {
        val limits = BudgetLimits()
        assertEquals(null, limits.monthlyLimit)
        assertEquals(
            listOf<Pair<String, Double?>>("Transport" to null, "Belanja" to null, "Hiburan" to null),
            limits.dialogCategories()
        )
    }

    @Test
    fun savedValues_areShown_inFixedOrder() {
        val limits = BudgetLimits(5_000_000.0, mapOf("Hiburan" to 250_000.0, "Belanja" to 1_400_000.0))
        assertEquals(
            listOf("Transport" to null, "Belanja" to 1_400_000.0, "Hiburan" to 250_000.0),
            limits.dialogCategories()
        )
    }

    @Test
    fun legacyMakanMinumLimit_isNotShownAsCategory() {
        // "Makan & Minum" sudah digabung ke "Belanja": batas lama dengan nama itu tidak ikut ditampilkan.
        val limits = BudgetLimits(categoryLimits = mapOf("Makan & Minum" to 1_000_000.0, "Belanja" to 900_000.0))
        assertEquals(listOf("Belanja" to 900_000.0), limits.configuredCategories())
        assertEquals(listOf("Transport", "Belanja", "Hiburan"), limits.dialogCategories().map { it.first })
    }

    @Test
    fun budgetConfig_pointsToSameDefaults() {
        assertEquals(BudgetDefaults.MONTHLY_LIMIT, BudgetConfig.MONTHLY_LIMIT, 0.0)
        assertEquals(BudgetDefaults.CATEGORY_LIMITS, BudgetConfig.CATEGORY_LIMITS)
        assertEquals(1_600_000.0, BudgetDefaults.CATEGORY_LIMITS.sumOf { it.second }, 0.0)
    }
}
