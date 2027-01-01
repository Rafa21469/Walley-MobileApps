package com.example.walley.util

import com.example.walley.model.Category
import com.example.walley.model.CustomCategory
import com.example.walley.model.CustomCategoryRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryPicksTest {

    private val arisan = CustomCategory("custom_1", "Arisan", "gift")
    private val kosLama = CustomCategory("custom_2", "Kos", "home")

    private fun quick(
        selected: String = "Makan & Minum",
        isIncome: Boolean = false,
        usage: Map<String, Int> = emptyMap(),
        custom: List<CustomCategory> = emptyList(),
        slots: Int = 7
    ) = CategoryPicks.quick(selected, isIncome, usage, custom, slots)

    @Test
    fun quick_newUser_showsMainCategoriesFirst() {
        assertEquals(
            listOf("Makan & Minum", "Transport", "Belanja", "Hiburan", "Kos", "Listrik", "Internet"),
            quick()
        )
    }

    @Test
    fun quick_usedAndCustomCategoriesComeBeforeOthers() {
        val picks = quick(usage = mapOf("Donasi" to 1, "Kuliah" to 5), custom = listOf(arisan))
        assertEquals(listOf("Kuliah", "Donasi", "Arisan"), picks.drop(4))
    }

    @Test
    fun quick_alwaysContainsSelected_withoutChangingCount() {
        val picks = quick(selected = "Liburan")
        assertEquals(7, picks.size)
        assertEquals("Liburan", picks.last())
    }

    @Test
    fun quick_income_showsOnlyIncomeCategories() {
        assertEquals(listOf("Pemasukan", "Gaji", "Uang saku"), quick("Pemasukan", isIncome = true, slots = 3))
    }

    @Test
    fun frequent_isSortedAndIgnoresUnknownNames() {
        val usage = mapOf("Transport" to 2, "kuliah" to 3, "Tidak dikenal" to 9, "Gaji" to 8)
        assertEquals(listOf("Kuliah", "Transport"), CategoryPicks.frequent(false, usage, emptyList(), 4))
        assertTrue(CategoryPicks.frequent(false, emptyMap(), emptyList(), 4).isEmpty())
    }

    @Test
    fun oldCustomCategory_replacesBuiltInWithSameName() {
        val kos = CustomCategoryRules.allCategories(listOf(kosLama)).filter { it.name == "Kos" }
        assertEquals(listOf("custom_2"), kos.map { it.id })
        assertEquals("custom_2", CustomCategoryRules.resolveId("kos", listOf(kosLama)))
        assertEquals("cat_7", CustomCategoryRules.resolveId("kos", emptyList()))
    }

    @Test
    fun newCustomCategory_cannotUseBuiltInName() {
        assertNotNull(CustomCategoryRules.validateName("Kuliah", emptyList()))
    }

    @Test
    fun builtInIds_areUnique_andIncomeIsSeparated() {
        val all = Category.DEFAULT_CATEGORIES + Category.EXTRA_CATEGORIES
        assertEquals(20, all.map { it.id }.toSet().size)
        assertEquals(20, all.map { it.name.lowercase() }.toSet().size)
        assertTrue(CustomCategoryRules.isIncomeCategory("gaji", emptyList()))
        assertFalse(CustomCategoryRules.isIncomeCategory("Lainnya", emptyList()))
    }

    @Test
    fun filterCategories_showsExtraOnlyWhenUsed() {
        val names = CustomCategoryRules.filterCategories(listOf(arisan), setOf("Kuliah")).map { it.name }
        assertEquals(
            listOf("Makan & Minum", "Transport", "Belanja", "Hiburan", "Kuliah", "Arisan", "Pemasukan", "Lainnya"),
            names
        )
    }

    @Test
    fun breakdown_keepsExtraCategoryAsOwnRow() {
        val names = CustomCategoryRules.allCategories(emptyList()).map { it.name }
        val shares = CategoryBreakdown.build(mapOf("Kuliah" to 75_000.0, "Lainnya" to 25_000.0), names)
        assertEquals(listOf("Kuliah", "Lainnya"), shares.map { it.name })
    }
}
