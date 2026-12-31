package com.example.walley.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetLimitFormTest {

    /** Membuka dialog untuk [limits], lalu mengganti kolom yang disebut. */
    private fun open(limits: BudgetLimits, monthly: String? = null, vararg typed: Pair<String, String>): BudgetLimitForm {
        val saved = limits.dialogCategories()
        return BudgetLimitForm(
            savedMonthly = limits.monthlyLimit,
            savedCategories = saved,
            monthlyText = monthly ?: BudgetLimitForm.initialText(limits.monthlyLimit),
            categoryTexts = saved.associate { (name, limit) -> name to BudgetLimitForm.initialText(limit) } + typed
        )
    }

    private val configured = BudgetLimits(5_000_000.0, mapOf("Belanja" to 1_400_000.0))

    @Test
    fun newUser_startsEmpty_withoutErrors_andCannotSave() {
        val form = open(BudgetLimits())
        assertEquals("", form.monthlyText)
        assertTrue(form.categoryTexts.values.all { it.isEmpty() })
        assertFalse(form.isMonthlyInvalid)
        assertFalse(form.isCategoryInvalid("Transport"))
        assertFalse(form.canSave)
    }

    @Test
    fun newUser_savesOnlyWhatWasTyped() {
        val monthlyOnly = open(BudgetLimits(), "2000000")
        assertTrue(monthlyOnly.canSave)
        assertEquals(2_000_000.0, monthlyOnly.changedMonthly!!, 0.0)
        assertTrue(monthlyOnly.changedCategories.isEmpty())

        val withCategory = open(BudgetLimits(), "2000000", "Belanja" to "500000")
        assertEquals(mapOf("Belanja" to 500_000.0), withCategory.changedCategories)
    }

    @Test
    fun newUser_needsMonthlyTotal_evenWhenCategoryIsFilled() {
        assertFalse(open(BudgetLimits(), "", "Belanja" to "500000").canSave)
    }

    @Test
    fun existingUser_seesSavedValues_andUnsetCategoriesStayEmpty() {
        val form = open(configured)
        assertEquals("5000000", form.monthlyText)
        assertEquals("1400000", form.categoryTexts["Belanja"])
        assertEquals("", form.categoryTexts["Transport"])
        assertFalse("tanpa perubahan", form.canSave)
    }

    @Test
    fun existingUser_changesOnlyEditedValue() {
        val form = open(configured, null, "Transport" to "300000")
        assertTrue(form.canSave)
        assertNull(form.changedMonthly)
        assertEquals(mapOf("Transport" to 300_000.0), form.changedCategories)
    }

    @Test
    fun existingUser_cannotClearSavedValues() {
        assertTrue(open(configured, "").isMonthlyInvalid)
        assertFalse(open(configured, "").canSave)
        val cleared = open(configured, "6000000", "Belanja" to "")
        assertTrue(cleared.isCategoryInvalid("Belanja"))
        assertFalse(cleared.canSave)
    }
}
