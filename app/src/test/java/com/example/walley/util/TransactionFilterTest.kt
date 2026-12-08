package com.example.walley.util

import com.example.walley.model.Transaction
import com.example.walley.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionFilterTest {

    private fun tx(
        id: String,
        merchant: String,
        type: TransactionType = TransactionType.EXPENSE,
        category: String = "Makan & Minum",
        auto: Boolean = false,
        source: String? = null,
        note: String? = null
    ) = Transaction(
        id = id, merchant = merchant, amount = 1000.0, type = type,
        categoryId = "cat_x", categoryName = category, dateFormatted = "10.00",
        dayGroup = "Hari ini", isAutoParsed = auto, needsReview = false,
        sourceAppName = source, note = note, timestamp = 1L
    )

    private val kopi = tx("1", "Kopi Kenangan", note = "rapat tim")
    private val gaji = tx("2", "Gaji Kantor", type = TransactionType.INCOME, category = "Pemasukan")
    private val gopay = tx("3", "Gojek", category = "Transport", auto = true, source = "GoPay")
    private val bca = tx("4", "Indomaret", category = "Belanja", auto = true, source = "BCA")
    private val gmail = tx("5", "Transfer Masuk Bank Mandiri", type = TransactionType.INCOME,
        category = "Pemasukan", auto = true, source = "Gmail • Bank Mandiri")
    private val unknown = tx("6", "Toko X", category = "Lainnya", auto = true, source = "Aplikasi Lain")
    private val all = listOf(kopi, gaji, gopay, bca, gmail, unknown)

    private fun ids(filter: TransactionFilter) = filter.apply(all).map { it.id }

    @Test
    fun emptyFilter_returnsEverything_andIsInactive() {
        val f = TransactionFilter()
        assertFalse(f.isActive)
        assertEquals(0, f.activeFilterCount)
        assertEquals(all, f.apply(all))
    }

    @Test
    fun search_matchesMerchantAndNote_caseInsensitive_trimmed() {
        assertEquals(listOf("1"), ids(TransactionFilter(query = "  KOPI ")))
        assertEquals(listOf("1"), ids(TransactionFilter(query = "Rapat")))
        assertEquals(emptyList<String>(), ids(TransactionFilter(query = "tidak ada")))
    }

    @Test
    fun blankSearch_isIgnored() {
        assertEquals(all.size, ids(TransactionFilter(query = "   ")).size)
        assertFalse(TransactionFilter(query = "   ").isActive)
    }

    @Test
    fun search_doesNotMatchCategoryName() {
        assertEquals(emptyList<String>(), ids(TransactionFilter(query = "Transport")))
    }

    @Test
    fun typeFilter() {
        assertEquals(listOf("2", "5"), ids(TransactionFilter(type = TransactionType.INCOME)))
        assertEquals(listOf("1", "3", "4", "6"), ids(TransactionFilter(type = TransactionType.EXPENSE)))
    }

    @Test
    fun categoryFilter_multipleIsOr() {
        assertEquals(listOf("3", "4"), ids(TransactionFilter(categories = setOf("Transport", "Belanja"))))
    }

    @Test
    fun sourceFilter_manualBankEwallet() {
        assertEquals(listOf("1", "2"), ids(TransactionFilter(sources = setOf(TransactionSourceKind.MANUAL))))
        assertEquals(listOf("4", "5"), ids(TransactionFilter(sources = setOf(TransactionSourceKind.BANK))))
        assertEquals(listOf("3"), ids(TransactionFilter(sources = setOf(TransactionSourceKind.E_WALLET))))
        assertEquals(
            listOf("3", "4", "5"),
            ids(TransactionFilter(sources = setOf(TransactionSourceKind.BANK, TransactionSourceKind.E_WALLET)))
        )
    }

    @Test
    fun resolveSource_rules() {
        assertEquals(TransactionSourceKind.MANUAL, TransactionFilter.resolveSource(false, null))
        assertEquals(TransactionSourceKind.E_WALLET, TransactionFilter.resolveSource(true, "DANA"))
        assertEquals(TransactionSourceKind.E_WALLET, TransactionFilter.resolveSource(true, "ShopeePay"))
        assertEquals(TransactionSourceKind.BANK, TransactionFilter.resolveSource(true, "Livin' by Mandiri"))
        assertEquals(TransactionSourceKind.BANK, TransactionFilter.resolveSource(true, "Gmail (Transfer Bank)"))
        assertEquals(TransactionSourceKind.BANK, TransactionFilter.resolveSource(true, "Gmail • BCA"))
        assertNull(TransactionFilter.resolveSource(true, "Aplikasi Lain"))
        assertNull(TransactionFilter.resolveSource(true, null))
    }

    @Test
    fun unknownAutoSource_onlyShownWithoutSourceFilter() {
        assertTrue(ids(TransactionFilter()).contains("6"))
        assertFalse(ids(TransactionFilter(sources = TransactionSourceKind.entries.toSet())).contains("6"))
    }

    @Test
    fun combinedFilters_areAnd() {
        val f = TransactionFilter(
            type = TransactionType.INCOME,
            categories = setOf("Pemasukan"),
            sources = setOf(TransactionSourceKind.BANK)
        )
        assertEquals(listOf("5"), ids(f))
        assertEquals(3, f.activeFilterCount)
        assertEquals(listOf("5"), ids(f.copy(query = "mandiri")))
        assertEquals(emptyList<String>(), ids(f.copy(query = "kopi")))
    }

    @Test
    fun removingSingleFilter_keepsOthers() {
        val f = TransactionFilter(type = TransactionType.EXPENSE, categories = setOf("Transport", "Belanja"))
        val removed = f.copy(categories = f.categories - "Belanja")
        assertEquals(listOf("3"), ids(removed))
        assertEquals(TransactionType.EXPENSE, removed.type)
    }
}
