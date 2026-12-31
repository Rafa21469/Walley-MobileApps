package com.example.walley.util

import kotlin.math.roundToLong

/**
 * Isian nominal Rupiah. Kolom menyimpan angka mentah ("1500000") dan menampilkannya dengan titik ribuan
 * ("1.500.000"), sehingga titik tidak pernah ikut tersimpan.
 */
object AmountInput {

    private const val MAX_DIGITS = 13

    /** Sen pada nominal yang ditempel lengkap, misalnya "Rp 15.000,00" atau "15,000.00". */
    private val PASTED_CENTS = Regex("([.,]\\d{3})[.,]\\d{1,2}\\s*$")

    /** Menyisakan angka saja dari ketikan atau tempelan, tanpa nol di depan. */
    fun clean(input: String): String =
        input.replace(PASTED_CENTS, "$1").filter { it in '0'..'9' }.trimStart('0').take(MAX_DIGITS)

    /** "1500000" menjadi "1.500.000". */
    fun group(digits: String): String = digits.reversed().chunked(3).joinToString(".").reversed()

    /** Nominal dari angka mentah; null jika kosong atau nol. */
    fun parse(digits: String): Double? = digits.toLongOrNull()?.takeIf { it > 0L }?.toDouble()

    /** Isian awal dari nominal tersimpan; kosong jika belum ada nominal. */
    fun fromAmount(amount: Double): String = amount.roundToLong().takeIf { it > 0L }?.toString().orEmpty()
}
