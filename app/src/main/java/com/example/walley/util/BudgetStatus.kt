package com.example.walley.util

import com.example.walley.model.BudgetConfig
import kotlin.math.floor

/** Tingkat status satu batas anggaran. */
enum class BudgetLevel {
    /** Di bawah 80% batas. */
    SAFE,

    /** 80% sampai di bawah 100% batas. */
    NEAR_LIMIT,

    /** 100% batas atau lebih (sama dengan notifikasi "terlampaui"). */
    OVER_LIMIT
}

/** Status satu batas anggaran (total bulanan atau satu kategori). */
data class BudgetState(
    val spent: Double,
    val limit: Double,
    val level: BudgetLevel,
    /** Persen terpakai dibulatkan ke bawah, sama seperti tampilan sebelumnya. */
    val usedPercent: Int,
    /** Sisa anggaran; 0 jika sudah habis atau melebihi. */
    val remaining: Double,
    /** Kelebihan di atas batas; 0 jika belum melebihi. */
    val overBy: Double,
    /** Panjang progress bar (0..1). */
    val progress: Float
)

/**
 * Menentukan status anggaran. Perbandingan sengaja dibuat sama persis dengan
 * BudgetAlertEvaluator (rasio Float, ambang [BudgetConfig.WARNING_THRESHOLD]) supaya
 * status di layar dan notifikasi tidak pernah berbeda.
 */
object BudgetStatus {

    fun of(spent: Double, limit: Double): BudgetState {
        if (limit <= 0.0) {
            return BudgetState(spent, limit, BudgetLevel.SAFE, 0, 0.0, 0.0, 0f)
        }
        val ratio = (spent / limit).toFloat()
        val level = when {
            ratio >= 1f -> BudgetLevel.OVER_LIMIT
            ratio >= BudgetConfig.WARNING_THRESHOLD -> BudgetLevel.NEAR_LIMIT
            else -> BudgetLevel.SAFE
        }
        return BudgetState(
            spent = spent,
            limit = limit,
            level = level,
            // Persen dihitung dengan Double: 530.000 / 1.000.000 harus 53%, bukan 52% (galat Float).
            usedPercent = floor(spent / limit * 100.0).toInt(),
            remaining = (limit - spent).coerceAtLeast(0.0),
            overBy = (spent - limit).coerceAtLeast(0.0),
            progress = ratio.coerceIn(0f, 1f)
        )
    }
}
