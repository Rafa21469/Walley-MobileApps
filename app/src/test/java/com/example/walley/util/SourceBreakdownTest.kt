package com.example.walley.util

import com.example.walley.model.Transaction
import com.example.walley.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceBreakdownTest {

    private fun tx(
        id: String,
        amount: Double,
        type: TransactionType,
        source: String?
    ) = Transaction(
        id = id,
        merchant = "Merchant $id",
        amount = amount,
        type = type,
        categoryId = "cat_1",
        categoryName = "Belanja",
        timestamp = 1_700_000_000_000L,
        dateFormatted = "10:00",
        dayGroup = "Hari ini",
        isAutoParsed = source != null,
        needsReview = false,
        sourceAppName = source
    )

    @Test
    fun build_groupsSpecificSourcesSeparatelyForExpenseAndIncome() {
        val list = listOf(
            tx("1", 100_000.0, TransactionType.EXPENSE, "GoPay"),
            tx("2", 50_000.0, TransactionType.EXPENSE, "GoPay"),
            tx("3", 200_000.0, TransactionType.EXPENSE, "Livin' by Mandiri"),
            tx("4", 50_000.0, TransactionType.EXPENSE, null),
            tx("5", 300_000.0, TransactionType.INCOME, "Livin' by Mandiri"),
            tx("6", 100_000.0, TransactionType.INCOME, "DANA")
        )

        val expenses = SourceBreakdown.build(list, TransactionType.EXPENSE)
        assertEquals(3, expenses.size)
        assertEquals("Livin' by Mandiri", expenses[0].sourceName)
        assertEquals(SourceChannel.M_BANKING, expenses[0].channel)
        assertEquals(200_000.0, expenses[0].amount, 0.01)
        assertEquals(1, expenses[0].transactionCount)
        assertEquals(50, expenses[0].percent)

        assertEquals("GoPay", expenses[1].sourceName)
        assertEquals(SourceChannel.E_WALLET, expenses[1].channel)
        assertEquals(150_000.0, expenses[1].amount, 0.01)
        assertEquals(2, expenses[1].transactionCount)

        assertEquals("Manual", expenses[2].sourceName)
        assertEquals(SourceChannel.MANUAL, expenses[2].channel)
        assertEquals(50_000.0, expenses[2].amount, 0.01)
        assertEquals(100, expenses.sumOf { it.percent })

        val incomes = SourceBreakdown.build(list, TransactionType.INCOME)
        assertEquals(2, incomes.size)
        assertEquals("Livin' by Mandiri", incomes[0].sourceName)
        assertEquals(75, incomes[0].percent)
        assertEquals("DANA", incomes[1].sourceName)
        assertEquals(SourceChannel.E_WALLET, incomes[1].channel)
        assertEquals(25, incomes[1].percent)
    }

    @Test
    fun build_detectsGmailBankAndSmallPercent() {
        val list = listOf(
            tx("1", 1_000_000.0, TransactionType.INCOME, "Gmail • Bank Mandiri"),
            tx("2", 2_000.0, TransactionType.INCOME, "GoPay")
        )

        val incomes = SourceBreakdown.build(list, TransactionType.INCOME)
        assertEquals(2, incomes.size)
        assertEquals(SourceChannel.EMAIL_BANK, incomes[0].channel)
        assertEquals("<1%", incomes[1].percentLabel)
        assertEquals(100, incomes.sumOf { it.percent })
    }

    @Test
    fun build_emptyOrZeroReturnsEmpty() {
        val list = listOf(
            tx("1", 0.0, TransactionType.EXPENSE, "BCA")
        )
        assertTrue(SourceBreakdown.build(list, TransactionType.EXPENSE).isEmpty())
        assertTrue(SourceBreakdown.build(emptyList(), TransactionType.INCOME).isEmpty())
    }
}
