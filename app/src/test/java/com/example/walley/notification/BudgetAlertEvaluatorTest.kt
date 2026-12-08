package com.example.walley.notification

import com.example.walley.data.local.entity.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class BudgetAlertEvaluatorTest {

    private val month = "2026-12"
    private val categories = listOf("Makan & Minum" to 1_000_000.0, "Transport" to 500_000.0)

    private fun evaluate(
        expenses: Map<String, Double>,
        monthly: Double = 3_000_000.0,
        sent: Set<String> = emptySet()
    ) = BudgetAlertEvaluator.evaluate(expenses, monthly, categories, month, sent)

    @Test
    fun belowEightyPercent_noAlert() {
        assertTrue(evaluate(mapOf("Makan & Minum" to 790_000.0)).isEmpty())
    }

    @Test
    fun exactlyEightyPercent_sendsWarning() {
        val alerts = evaluate(mapOf("Makan & Minum" to 800_000.0))
        assertEquals(1, alerts.size)
        assertEquals("Makan & Minum", alerts[0].categoryName)
        assertEquals(BudgetAlertLevel.WARNING, alerts[0].level)
        assertEquals(80, alerts[0].usedPercent)
    }

    @Test
    fun overLimit_sendsOnlyExceeded() {
        val alerts = evaluate(mapOf("Transport" to 600_000.0))
        assertEquals(1, alerts.size)
        assertEquals(BudgetAlertLevel.EXCEEDED, alerts[0].level)
    }

    @Test
    fun totalScope_usesAllExpensesIncludingUnlimitedCategories() {
        val alerts = evaluate(mapOf("Lainnya" to 2_500_000.0), monthly = 3_000_000.0)
        assertEquals(1, alerts.size)
        assertEquals(null, alerts[0].categoryName)
        assertEquals(BudgetAlertEvaluator.TOTAL_SCOPE, alerts[0].scope)
        assertEquals(BudgetAlertLevel.WARNING, alerts[0].level)
    }

    @Test
    fun sameLevelAlreadySent_notSentAgain() {
        val sent = setOf(BudgetAlertEvaluator.alertKey(month, "Makan & Minum", BudgetAlertLevel.WARNING))
        assertTrue(evaluate(mapOf("Makan & Minum" to 900_000.0), sent = sent).isEmpty())
    }

    @Test
    fun warningSent_thenExceeded_sendsExceeded() {
        val sent = setOf(BudgetAlertEvaluator.alertKey(month, "Makan & Minum", BudgetAlertLevel.WARNING))
        val alerts = evaluate(mapOf("Makan & Minum" to 1_100_000.0), sent = sent)
        assertEquals(listOf(BudgetAlertLevel.EXCEEDED), alerts.map { it.level })
    }

    @Test
    fun exceededMarksWarningToo_soWarningNeverFollows() {
        val alert = BudgetAlert("Transport", BudgetAlertLevel.EXCEEDED, 600_000.0, 500_000.0)
        val keys = BudgetAlertEvaluator.keysToMarkSent(month, alert)
        assertTrue(BudgetAlertEvaluator.alertKey(month, "Transport", BudgetAlertLevel.WARNING) in keys)
        assertTrue(evaluate(mapOf("Transport" to 450_000.0), sent = keys).isEmpty())
    }

    @Test
    fun newMonth_resetsAntiSpam() {
        val sentLastMonth = setOf(BudgetAlertEvaluator.alertKey("2026-11", "Transport", BudgetAlertLevel.WARNING))
        val alerts = evaluate(mapOf("Transport" to 450_000.0), sent = sentLastMonth)
        assertEquals(listOf(BudgetAlertLevel.WARNING), alerts.map { it.level })
    }

    @Test
    fun zeroLimit_isIgnored() {
        val alerts = BudgetAlertEvaluator.evaluate(
            mapOf("Transport" to 100.0), 0.0, listOf("Transport" to 0.0), month, emptySet()
        )
        assertTrue(alerts.isEmpty())
    }

    @Test
    fun currentMonthExpenses_onlyCountsThisMonthsExpenses() {
        val now = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 15, 12, 0) }.timeInMillis
        val lastMonth = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 30, 12, 0) }.timeInMillis
        val txs = listOf(
            tx("1", 100_000.0, "EXPENSE", "Transport", now),
            tx("2", 50_000.0, "EXPENSE", "Transport", now),
            tx("3", 999_000.0, "EXPENSE", "Transport", lastMonth),
            tx("4", 500_000.0, "INCOME", "Pemasukan", now)
        )
        val result = BudgetAlertEvaluator.currentMonthExpenseByCategory(txs, now)
        assertEquals(mapOf("Transport" to 150_000.0), result)
        assertEquals("2026-12", BudgetAlertEvaluator.monthKey(now))
    }

    private fun tx(id: String, amount: Double, type: String, category: String, timestamp: Long) =
        TransactionEntity(
            id = id,
            merchant = "Tes",
            amount = amount,
            type = type,
            categoryId = "cat",
            categoryName = category,
            timestamp = timestamp,
            dayGroup = "Hari ini",
            isAutoParsed = false,
            needsReview = false
        )
}
