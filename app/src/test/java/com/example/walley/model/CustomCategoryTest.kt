package com.example.walley.model

import com.example.walley.util.CategoryBreakdown
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CustomCategoryTest {

    private val kos = CustomCategory(id = "custom_1", name = "Kos", iconKey = "home")
    private val kuliah = CustomCategory(id = "custom_2", name = "Kuliah", iconKey = "book")

    @Test
    fun validName_isAccepted() {
        assertNull(CustomCategoryRules.validateName("  Kos  ", emptyList()))
    }

    @Test
    fun emptyName_isRejected() {
        assertEquals("Nama kategori belum diisi", CustomCategoryRules.validateName("   ", emptyList()))
    }

    @Test
    fun tooLongName_isRejected() {
        val name = "a".repeat(CustomCategoryRules.MAX_NAME_LENGTH + 1)
        assertEquals("Nama maksimal 20 karakter", CustomCategoryRules.validateName(name, emptyList()))
    }

    @Test
    fun nameOfDefaultCategory_isRejected_ignoringCase() {
        assertEquals("Kategori \"belanja\" sudah ada", CustomCategoryRules.validateName("belanja", emptyList()))
    }

    @Test
    fun duplicateCustomName_isRejected_ignoringCase() {
        assertEquals("Kategori \"KOS\" sudah ada", CustomCategoryRules.validateName("KOS", listOf(kos)))
    }

    @Test
    fun tooManyCustomCategories_isRejected() {
        val existing = (1..CustomCategoryRules.MAX_CUSTOM_CATEGORIES).map { CustomCategory("custom_$it", "K$it", "grid") }
        assertEquals("Maksimal 12 kategori buatan sendiri", CustomCategoryRules.validateName("Baru", existing))
    }

    @Test
    fun normalizeName_collapsesSpaces() {
        assertEquals("Pulsa Kuota", CustomCategoryRules.normalizeName("  Pulsa    Kuota "))
    }

    @Test
    fun allCategories_putsCustomBeforeIncomeAndOther() {
        val names = CustomCategoryRules.allCategories(listOf(kos, kuliah)).map { it.name }
        assertEquals(
            listOf("Makan & Minum", "Transport", "Belanja", "Hiburan", "Kos", "Kuliah", "Pemasukan", "Lainnya"),
            names
        )
    }

    @Test
    fun resolveId_findsCustomAndDefault_unknownIsOther() {
        assertEquals("custom_1", CustomCategoryRules.resolveId("kos", listOf(kos)))
        assertEquals("cat_2", CustomCategoryRules.resolveId("Transport", listOf(kos)))
        assertEquals("cat_6", CustomCategoryRules.resolveId("Tidak ada", listOf(kos)))
    }

    @Test
    fun breakdown_showsCustomCategoryAsOwnRow() {
        val shares = CategoryBreakdown.build(
            mapOf("Kos" to 900_000.0, "Belanja" to 100_000.0),
            customCategories = listOf("Kos")
        )
        assertEquals(listOf("Kos", "Belanja"), shares.map { it.name })
        assertEquals(90, shares.first().percent)
    }

    @Test
    fun breakdown_withoutCustomList_mergesUnknownIntoOther() {
        val shares = CategoryBreakdown.build(mapOf("Kos" to 900_000.0, "Belanja" to 100_000.0))
        assertEquals(listOf("Lainnya", "Belanja"), shares.map { it.name })
    }

    @Test
    fun sync_cloudExists_cloudWins() {
        assertEquals(
            CategorySyncAction.UseCloud(listOf(kuliah)),
            decideCategorySync("uidA", cloud = listOf(kuliah), local = listOf(kos), localOwner = "uidA")
        )
    }

    @Test
    fun sync_noCloud_sameOwner_pushesLocal() {
        assertEquals(
            CategorySyncAction.PushLocal(listOf(kos)),
            decideCategorySync("uidA", cloud = null, local = listOf(kos), localOwner = "uidA")
        )
    }

    @Test
    fun sync_noCloud_localModeCategories_notCarriedOver() {
        assertEquals(
            CategorySyncAction.KeepEmpty,
            decideCategorySync("uidA", cloud = null, local = listOf(kos), localOwner = "local")
        )
    }
}
