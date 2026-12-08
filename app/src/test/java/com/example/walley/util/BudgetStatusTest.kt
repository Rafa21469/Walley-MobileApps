package com.example.walley.util

import com.example.walley.notification.BudgetAlertEvaluator
import com.example.walley.notification.BudgetAlertLevel
import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetStatusTest {

    private val limit = 1_000_000.0

    @Test
    fun below80_isSafe_withRemaining() {
        val s = BudgetStatus.of(799_000.0, limit)
        assertEquals(BudgetLevel.SAFE, s.level)
        assertEquals(79, s.usedPercent)
        assertEquals(201_000.0, s.remaining, 0.0)
        assertEquals(0.0, s.overBy, 0.0)
    }

    @Test
    fun exactly80_isNearLimit() {
        assertEquals(BudgetLevel.NEAR_LIMIT, BudgetStatus.of(800_000.0, limit).level)
    }

    @Test
    fun justBelow100_isNearLimit() {
        val s = BudgetStatus.of(999_000.0, limit)
        assertEquals(BudgetLevel.NEAR_LIMIT, s.level)
        assertEquals(1_000.0, s.remaining, 0.0)
    }

    @Test
    fun exactly100_isOverLimit_likeNotifications() {
        val s = BudgetStatus.of(1_000_000.0, limit)
        assertEquals(BudgetLevel.OVER_LIMIT, s.level)
        assertEquals(0.0, s.remaining, 0.0)
        assertEquals(0.0, s.overBy, 0.0)
    }

    @Test
    fun over_showsOverAmount_andFullBar() {
        // Hiburan di emulator: Rp 500.000 dari Rp 300.000
        val s = BudgetStatus.of(500_000.0, 300_000.0)
        assertEquals(BudgetLevel.OVER_LIMIT, s.level)
        assertEquals(166, s.usedPercent)
        assertEquals(200_000.0, s.overBy, 0.0)
        assertEquals(0.0, s.remaining, 0.0)
        assertEquals(1f, s.progress, 0f)
    }

    @Test
    fun usedPercent_hasNoFloatRoundingError() {
        // Makan & Minum di emulator: 530.000 dari 1.000.000 harus 53%
        assertEquals(53, BudgetStatus.of(530_000.0, 1_000_000.0).usedPercent)
        assertEquals(34, BudgetStatus.of(1_031_000.0, 3_000_000.0).usedPercent)
    }

    @Test
    fun zeroLimit_isSafe_noCrash() {
        val s = BudgetStatus.of(50_000.0, 0.0)
        assertEquals(BudgetLevel.SAFE, s.level)
        assertEquals(0, s.usedPercent)
        assertEquals(0f, s.progress, 0f)
    }

    @Test
    fun statusMatchesNotificationEvaluator_atBoundaries() {
        val spents = listOf(1.0, 790_000.0, 799_999.0, 800_000.0, 800_001.0, 990_000.0, 999_999.0, 1_000_000.0, 1_010_000.0)
        spents.forEach { spent ->
            val alert = BudgetAlertEvaluator.evaluate(
                expenseByCategory = mapOf("X" to spent),
                monthlyLimit = 1e12,
                categoryLimits = listOf("X" to limit),
                monthKey = "2026-12",
                alreadySentKeys = emptySet()
            ).firstOrNull { it.categoryName == "X" }
            val expected = when (alert?.level) {
                BudgetAlertLevel.EXCEEDED -> BudgetLevel.OVER_LIMIT
                BudgetAlertLevel.WARNING -> BudgetLevel.NEAR_LIMIT
                null -> BudgetLevel.SAFE
            }
            assertEquals("spent=$spent", expected, BudgetStatus.of(spent, limit).level)
        }
    }
}
