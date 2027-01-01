package com.example.walley.ui.components

import android.graphics.Bitmap
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.walley.model.CustomCategory
import com.example.walley.model.Transaction
import com.example.walley.model.TransactionType
import com.example.walley.ui.screens.summary.CategoryProgressRow
import com.example.walley.ui.screens.transactions.TransactionItemRow
import com.example.walley.ui.theme.WalleyLightBackground
import com.example.walley.ui.theme.WalleyTheme
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/** Hanya tampilan dengan data palsu: nama kategori tidak boleh terpotong di layar sempit dan huruf besar. */
@RunWith(AndroidJUnit4::class)
class CategoryPickerLayoutTest {

    private val custom = listOf(
        CustomCategory("custom_1", "Arisan", "gift"),
        CustomCategory("custom_2", "Kos", "home"),
        CustomCategory("custom_3", "Servis motor", "grid")
    )
    private val usage = mapOf("Makan & Minum" to 9, "Transport" to 6, "Nongkrong" to 4, "Arisan" to 2)

    private fun tx(merchant: String, category: String, amount: Double, type: TransactionType = TransactionType.EXPENSE) =
        Transaction(merchant, merchant, amount, type, "", category, "09.00", "Hari ini", false, false)

    private val rows = listOf(
        tx("Warkop Pak Ndut", "Makan & Minum", 25_000.0),
        tx("Fotokopi modul", "Kuliah", 75_000.0),
        tx("Arisan RT", "Arisan", 50_000.0),
        tx("Honor", "Gaji", 500_000.0, TransactionType.INCOME)
    )

    @Test
    fun form_andPickerPage_fitOnNarrowScreenAndLargeFont() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        var width by mutableStateOf(360)
        var fontScale by mutableStateOf(1f)
        var dark by mutableStateOf(false)
        val problems = mutableListOf<String>()
        var checked = 0

        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    val base = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                        WalleyTheme(darkTheme = dark) {
                            key(width, fontScale, dark) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier
                                        .verticalScroll(rememberScrollState())
                                        .width(width.dp)
                                        .background(WalleyLightBackground)
                                        .statusBarsPadding()
                                        .padding(16.dp)
                                ) {
                                    AmountHeroCard(
                                        listOf("Pengeluaran", "Pemasukan"), 0, {}, "9999999999999", {}, "Masukkan nominal yang valid"
                                    )
                                    FormCard {
                                        CategoryPicker(
                                            "Nongkrong", {}, false, usage, custom,
                                            { _, _ -> Result.failure(IllegalStateException()) }, {}
                                        )
                                    }
                                    FormCard {
                                        rows.forEach { TransactionItemRow(it, custom) {} }
                                        CategoryProgressRow(categoryIconRes("Kuliah", custom), "Kuliah", "Rp 75.000", "50%", 0.5f)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            for (d in listOf(false, true)) for (w in listOf(320, 390)) for (fs in listOf(1f, 1.3f)) {
                instrumentation.runOnMainSync { width = w; fontScale = fs; dark = d }
                instrumentation.waitForIdleSync()
                Thread.sleep(300)
                scenario.onActivity { activity ->
                    val root = findRoot(activity.findViewById(android.R.id.content))!!
                    allNodes(root.semanticsOwner.unmergedRootSemanticsNode).forEach { node ->
                        val layout = layoutOf(node) ?: return@forEach
                        val text = layout.layoutInput.text.text
                        // Nama merchant panjang memang dipotong dengan elipsis di daftar transaksi.
                        if (rows.any { it.merchant == text }) return@forEach
                        checked++
                        val textWidth = (0 until layout.lineCount).maxOf { layout.getLineRight(it) - layout.getLineLeft(it) }
                        val ellipsized = (0 until layout.lineCount).any { layout.isLineEllipsized(it) }
                        if (ellipsized || textWidth > node.size.width + 1f || layout.didOverflowHeight) {
                            problems += "w=$w fs=$fs: \"$text\" terpotong (${textWidth.toInt()} > ${node.size.width})"
                        }
                    }
                }
                shot("form_${if (d) "gelap" else "terang"}_w${w}_fs${(fs * 10).toInt()}")
            }

            // Buka halaman penuh lewat tombol "Semua".
            scenario.onActivity { activity ->
                val root = findRoot(activity.findViewById(android.R.id.content))!!
                allNodes(root.semanticsOwner.rootSemanticsNode).first { node ->
                    node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == "Semua" } == true &&
                        node.config.getOrNull(SemanticsActions.OnClick) != null
                }.config[SemanticsActions.OnClick].action!!.invoke()
            }
            instrumentation.waitForIdleSync()
            Thread.sleep(2000)
            shot("halaman_gelap_fs13")
            instrumentation.runOnMainSync { dark = false; fontScale = 1f }
        }
        assertTrue("teks yang diperiksa: $checked", checked > 50)
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    private fun layoutOf(node: SemanticsNode): TextLayoutResult? {
        val out = mutableListOf<TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(out)
        return out.firstOrNull()
    }

    private fun allNodes(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap { allNodes(it) }

    private fun findRoot(view: View): RootForTest? {
        if (view is RootForTest) return view
        if (view is ViewGroup) for (i in 0 until view.childCount) findRoot(view.getChildAt(i))?.let { return it }
        return null
    }

    private fun shot(name: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return
        val dir = File(instrumentation.targetContext.getExternalFilesDir(null), "category_layout").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 90, it) }
    }
}
