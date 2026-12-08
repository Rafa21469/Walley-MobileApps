package com.example.walley.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryBreakdownTest {

    private fun numericSum(list: List<CategoryShare>) = list.sumOf { it.percent }

    @Test
    fun empty_or_nonPositive_returnsEmpty() {
        assertTrue(CategoryBreakdown.build(emptyMap()).isEmpty())
        assertTrue(CategoryBreakdown.build(mapOf("Belanja" to 0.0, "Hiburan" to -5.0)).isEmpty())
    }

    @Test
    fun decemberSample_sortedAndSumsTo100() {
        // Data emulator Desember: 530.000 / 500.000 / 1.000 (dulu tampil 51% + 0% + 48% = 99%)
        val s = CategoryBreakdown.build(
            mapOf("Makan & Minum" to 530_000.0, "Belanja" to 1_000.0, "Hiburan" to 500_000.0)
        )
        assertEquals(listOf("Makan & Minum", "Hiburan", "Belanja"), s.map { it.name })
        assertEquals(listOf("51%", "49%", "<1%"), s.map { it.percentLabel })
        assertEquals(100, numericSum(s))
    }

    @Test
    fun largestRemainder_equalThirds() {
        val s = CategoryBreakdown.build(mapOf("Makan & Minum" to 1.0, "Transport" to 1.0, "Belanja" to 1.0))
        assertEquals(listOf(34, 33, 33), s.map { it.percent })
        assertEquals(100, numericSum(s))
    }

    @Test
    fun largestRemainder_givesExtraPointToLargestFraction() {
        // 12.5 / 37.5 / 50 -> lantai 12 + 37 + 50 = 99; sisa 1 ke pecahan .5 pertama sesuai urutan
        val s = CategoryBreakdown.build(mapOf("Transport" to 125.0, "Belanja" to 375.0, "Hiburan" to 500.0))
        assertEquals(listOf("Hiburan", "Belanja", "Transport"), s.map { it.name })
        assertEquals(listOf(50, 38, 12), s.map { it.percent })
        assertEquals(100, numericSum(s))
    }

    @Test
    fun fiveCategories_alwaysSumTo100() {
        val s = CategoryBreakdown.build(
            mapOf(
                "Makan & Minum" to 333_333.0, "Transport" to 222_222.0, "Belanja" to 111_111.0,
                "Hiburan" to 77_777.0, "Lainnya" to 55_555.0
            )
        )
        assertEquals(5, s.size)
        assertEquals(100, numericSum(s))
        assertTrue(s.zipWithNext().all { (a, b) -> a.amount >= b.amount })
    }

    @Test
    fun tinyShare_labelledBelowOne_notZero() {
        val s = CategoryBreakdown.build(mapOf("Makan & Minum" to 1_000_000.0, "Belanja" to 1.0))
        val tiny = s.first { it.name == "Belanja" }
        assertEquals("<1%", tiny.percentLabel)
        assertEquals("100%", s.first().percentLabel)
        assertTrue(tiny.fraction > 0f)
    }

    @Test
    fun exactlyOnePercent_isNotBelowOne() {
        val s = CategoryBreakdown.build(mapOf("Makan & Minum" to 99.0, "Belanja" to 1.0))
        assertEquals("1%", s.first { it.name == "Belanja" }.percentLabel)
        assertEquals(100, numericSum(s))
    }

    @Test
    fun tiesFollowDisplayOrder() {
        val s = CategoryBreakdown.build(mapOf("Lainnya" to 10.0, "Hiburan" to 50.0, "Transport" to 10.0))
        assertEquals(listOf("Hiburan", "Transport", "Lainnya"), s.map { it.name })
    }

    @Test
    fun unknownCategories_mergeIntoLainnya_totalPreserved() {
        val input = mapOf("Pemasukan" to 100.0, "Kategori Aneh" to 50.0, "lainnya" to 50.0, "makan & minum" to 200.0)
        val s = CategoryBreakdown.build(input)
        assertEquals(listOf("Makan & Minum", "Lainnya"), s.map { it.name })
        assertEquals(200.0, s.first { it.name == "Lainnya" }.amount, 0.0)
        assertEquals(input.values.sum(), s.sumOf { it.amount }, 0.0)
        assertEquals(100, numericSum(s))
    }

    @Test
    fun fraction_isExactShareOfTotal() {
        val s = CategoryBreakdown.build(mapOf("Belanja" to 250.0, "Hiburan" to 750.0))
        assertEquals(0.75f, s[0].fraction, 1e-6f)
        assertEquals(0.25f, s[1].fraction, 1e-6f)
    }
}
