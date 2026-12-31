package com.example.walley.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.example.walley.util.AmountInput

/** Menampilkan angka mentah "3000000" sebagai "3.000.000" saat diketik, tanpa mengubah nilai aslinya. */
object ThousandsSeparatorTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text
        val grouped = AmountInput.group(digits)
        // Posisi tiap angka di teks bertitik, supaya kursor tetap di tempat yang benar.
        val positions = grouped.indices.filter { grouped[it] != '.' } + grouped.length

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = positions[offset.coerceIn(0, digits.length)]

            override fun transformedToOriginal(offset: Int): Int =
                positions.count { it < offset.coerceIn(0, grouped.length) }.coerceAtMost(digits.length)
        }
        return TransformedText(AnnotatedString(grouped), mapping)
    }
}
