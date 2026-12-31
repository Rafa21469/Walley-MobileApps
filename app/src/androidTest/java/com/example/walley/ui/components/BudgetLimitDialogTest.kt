package com.example.walley.ui.components

import android.graphics.Bitmap
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.walley.model.BudgetLimits
import com.example.walley.ui.theme.WalleyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Dialog batas anggaran untuk pengguna baru dan lama dengan data palsu (tanpa database dan tanpa akun).
 * Screenshot disimpan ke folder files eksternal aplikasi untuk ditinjau.
 */
@RunWith(AndroidJUnit4::class)
class BudgetLimitDialogTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var saved: Pair<Double?, Map<String, Double>>? = null

    private fun show(name: String, limits: BudgetLimits, dark: Boolean, check: () -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    WalleyTheme(darkTheme = dark) {
                        BudgetLimitDialog(
                            monthlyLimit = limits.monthlyLimit,
                            categoryLimits = limits.dialogCategories(),
                            onDismiss = {},
                            onSave = { monthly, categories -> saved = monthly to categories },
                            isFirstSetup = !limits.hasAnyLimit
                        )
                    }
                }
            }
            waitFor { nodes().any { it.text?.toString() == "Simpan" } }
            Thread.sleep(500)
            screenshot(name)
            check()
        }
    }

    @Test
    fun newUser_isEmpty_andSavesOnlyTypedTotal() {
        show("baru_terang", BudgetLimits(), dark = false) {
            assertTrue(nodes().none { it.text?.toString().orEmpty().contains("500.000") })
            assertNull("Simpan harus mati saat kosong", saveButton())

            nodes().first { it.isEditable }.performAction(
                AccessibilityNodeInfo.ACTION_SET_TEXT,
                Bundle().apply {
                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "2000000")
                }
            )
            waitFor { saveButton() != null }
            screenshot("baru_terisi")
            saveButton()!!.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            waitFor { saved != null }
            assertEquals(2_000_000.0 to emptyMap<String, Double>(), saved)
        }
    }

    @Test
    fun newUser_dark() = show("baru_gelap", BudgetLimits(), dark = true) {}

    @Test
    fun existingUser_seesSavedValues() = show(
        "lama", BudgetLimits(3_500_000.0, mapOf("Belanja" to 800_000.0)), dark = false
    ) {
        assertTrue(nodes().any { it.isEditable && it.text?.toString().orEmpty().filter(Char::isDigit) == "3500000" })
        assertNull("Simpan harus mati tanpa perubahan", saveButton())
    }

    private fun nodes(): List<AccessibilityNodeInfo> {
        val result = mutableListOf<AccessibilityNodeInfo>()
        fun visit(node: AccessibilityNodeInfo?) {
            if (node == null) return
            result += node
            for (i in 0 until node.childCount) visit(node.getChild(i))
        }
        visit(instrumentation.uiAutomation.rootInActiveWindow)
        return result
    }

    /** Tombol Simpan yang bisa ditekan; null jika tombolnya sedang mati. */
    private fun saveButton(): AccessibilityNodeInfo? =
        generateSequence(nodes().first { it.text?.toString() == "Simpan" }) { it.parent }
            .firstOrNull { it.isClickable && it.isEnabled }

    private fun waitFor(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline) {
            if (runCatching(condition).getOrDefault(false)) return
            Thread.sleep(100)
        }
        throw AssertionError("Keadaan yang ditunggu tidak muncul dalam 5 detik")
    }

    private fun screenshot(name: String) {
        val dir = File(instrumentation.targetContext.getExternalFilesDir(null), "dialog_anggaran").apply { mkdirs() }
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        FileOutputStream(File(dir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
