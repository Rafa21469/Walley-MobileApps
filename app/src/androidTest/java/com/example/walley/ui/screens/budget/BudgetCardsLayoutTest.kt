package com.example.walley.ui.screens.budget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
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
import com.example.walley.ui.theme.WalleyLightBackground
import com.example.walley.ui.theme.WalleyTheme
import com.example.walley.util.BudgetStatus
import com.example.walley.util.ForecastOutlook
import com.example.walley.util.ForecastResult
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Hanya tampilan: merender kartu utama, kartu Perkiraan, dan daftar kategori dengan data palsu (tanpa database,
 * tanpa SharedPreferences) pada beberapa lebar layar dan skala font, lalu memastikan tidak ada teks
 * yang terpotong / meluap. Screenshot disimpan ke folder files eksternal aplikasi untuk ditinjau.
 * Tidak memakai Espresso (versi di proyek belum mendukung API emulator terbaru).
 */
@RunWith(AndroidJUnit4::class)
class BudgetCardsLayoutTest {

    private val now = 1_796_544_000_000L // Desember 2026

    private fun forecast(
        outlook: ForecastOutlook,
        spent: Double,
        limit: Double,
        projected: Double? = null,
        allowance: Double? = null,
        spentToday: Double = 0.0,
        oneOffTotal: Double = 0.0,
        oneOffCount: Int = 0,
        daysLeft: Int = 26
    ) = ForecastResult(
        spent = spent, limit = limit, outlook = outlook, projected = projected,
        oneOffTotal = oneOffTotal, oneOffCount = oneOffCount, startDay = 1, trackedDays = 6,
        daysLeft = daysLeft, dailyAllowance = allowance, spentToday = spentToday,
        remainingToday = allowance?.let { it - spentToday }
    )

    private fun category(name: String, spent: Double, limit: Double, f: ForecastResult) =
        CategoryBudget(name, spent, limit, BudgetStatus.of(spent, limit), f)

    private data class Scenario(val name: String, val total: ForecastResult, val categories: List<CategoryBudget>)

    private val noForecast = forecast(ForecastOutlook.ON_TRACK, 0.0, 1.0, projected = 0.0)

    private val scenarios = listOf(
        Scenario(
            "normal",
            forecast(ForecastOutlook.ON_TRACK, 900_000.0, 3_000_000.0, projected = 2_100_000.0, allowance = 80_700.0),
            listOf(
                category("Transport", 200_000.0, 500_000.0, noForecast),
                category("Makan & Minum", 850_000.0, 1_000_000.0, noForecast),
                category("Hiburan", 500_000.0, 300_000.0, noForecast),
                category("Lainnya", 0.0, 250_000.0, noForecast)
            )
        ),
        Scenario(
            "hampir_habis",
            forecast(ForecastOutlook.TIGHT, 2_500_000.0, 3_000_000.0, projected = 2_850_000.0, allowance = 19_200.0, spentToday = 50_000.0),
            listOf(category("Makan & Minum", 850_000.0, 1_000_000.0, noForecast))
        ),
        Scenario(
            "melebihi",
            forecast(ForecastOutlook.ALREADY_OVER, 3_200_000.0, 3_000_000.0),
            listOf(category("Hiburan", 500_000.0, 300_000.0, noForecast))
        ),
        Scenario(
            "diperkirakan_melebihi",
            forecast(
                ForecastOutlook.PROJECTED_OVER, 1_031_000.0, 3_000_000.0, projected = 5_326_833.0, allowance = 75_700.0,
                spentToday = 100_000.0, oneOffTotal = 1_500_000.0, oneOffCount = 1
            ),
            listOf(
                category(
                    "Makan & Minum", 530_000.0, 1_000_000.0,
                    forecast(ForecastOutlook.PROJECTED_OVER, 530_000.0, 1_000_000.0, projected = 2_738_333.0, allowance = 18_000.0)
                )
            )
        ),
        Scenario(
            "data_belum_cukup",
            forecast(ForecastOutlook.INSUFFICIENT_DATA, 150_000.0, 3_000_000.0, allowance = 100_000.0, daysLeft = 29),
            listOf(category("Belanja", 1_000.0, 800_000.0, noForecast))
        ),
        Scenario(
            "nominal_besar",
            forecast(ForecastOutlook.PROJECTED_OVER, 45_500_000.0, 100_000_000.0, projected = 123_456_000.0, allowance = 2_115_300.0, spentToday = 2_500_000.0),
            listOf(
                category("Makan & Minum", 12_500_000.0, 15_000_000.0, noForecast),
                category("Belanja", 125_000_000.0, 100_000_000.0, noForecast),
                category(
                    "Transport", 4_000_000.0, 15_000_000.0,
                    forecast(ForecastOutlook.PROJECTED_OVER, 4_000_000.0, 15_000_000.0, projected = 20_666_000.0, allowance = 423_000.0)
                )
            )
        )
    )

    @Test
    fun cards_noTextOverflow_onAllWidthsAndFontScales() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        var width by mutableStateOf(360)
        var fontScale by mutableStateOf(1f)
        var scenario by mutableStateOf(scenarios.first())
        val problems = mutableListOf<String>()
        var checkedTexts = 0

        ActivityScenario.launch(ComponentActivity::class.java).use { activityScenario ->
            activityScenario.onActivity { activity ->
                activity.setContent {
                    val base = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                        WalleyTheme {
                            Column(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .width(width.dp)
                                    .background(WalleyLightBackground)
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                BudgetHeroCard(BudgetStatus.of(scenario.total.spent, scenario.total.limit), scenario.total)
                                ForecastCard(scenario.total, now)
                                CategoryBudgetList(scenario.categories)
                            }
                        }
                    }
                }
            }

            for (w in listOf(320, 360, 390)) {
                for (fs in listOf(1f, 1.3f)) {
                    for (s in scenarios) {
                        instrumentation.runOnMainSync { width = w; fontScale = fs; scenario = s }
                        instrumentation.waitForIdleSync()
                        Thread.sleep(150)
                        instrumentation.waitForIdleSync()
                        activityScenario.onActivity { activity ->
                            val root = findRoot(activity.findViewById(android.R.id.content))!!
                            val nodes = textNodes(root.semanticsOwner.unmergedRootSemanticsNode)
                            nodes.forEach { (text, layout, node) ->
                                checkedTexts++
                                val ellipsized = (0 until layout.lineCount).any { layout.isLineEllipsized(it) }
                                // Lebar teks sebenarnya (baris terpanjang) harus muat di ruang yang diberikan.
                                val textWidth = (0 until layout.lineCount).maxOf { layout.getLineRight(it) - layout.getLineLeft(it) }
                                val clipped = textWidth > node.size.width + 1f
                                if (ellipsized || clipped || layout.didOverflowHeight) {
                                    problems += "${s.name} w=$w fs=$fs: \"$text\" terpotong (lebar teks ${textWidth.toInt()} > ruang ${node.size.width})"
                                }
                            }
                            // Tidak boleh ada dua teks yang saling bertumpuk (tabrakan).
                            for (i in nodes.indices) for (j in i + 1 until nodes.size) {
                                val a = nodes[i].third.boundsInRoot
                                val b = nodes[j].third.boundsInRoot
                                val overlap = a.intersect(b)
                                if (overlap.width > 1f && overlap.height > 1f) {
                                    problems += "${s.name} w=$w fs=$fs: \"${nodes[i].first}\" bertabrakan dengan \"${nodes[j].first}\""
                                }
                            }
                            run {
                                save(root as View, "budget_${s.name}_w${w}_fs${(fs * 10).toInt()}.png")
                            }
                        }
                    }
                }
            }
        }
        assertTrue("Tidak ada teks yang diperiksa", checkedTexts > 0)
        assertTrue("Teks terpotong/meluap:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    private fun findRoot(view: View): RootForTest? {
        if (view is RootForTest) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) findRoot(view.getChildAt(i))?.let { return it }
        }
        return null
    }

    private fun textNodes(node: SemanticsNode): List<Triple<String, TextLayoutResult, SemanticsNode>> {
        val own = node.config.getOrNull(SemanticsProperties.Text)?.let { texts ->
            val results = mutableListOf<TextLayoutResult>()
            node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
            results.firstOrNull()?.let { listOf(Triple(texts.joinToString { it.text }, it, node)) }
        }.orEmpty()
        return own + node.children.flatMap { textNodes(it) }
    }

    private fun save(view: View, name: String) {
        if (view.width <= 0 || view.height <= 0) return
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir("budget_layout") ?: return
        FileOutputStream(File(dir, name)).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
