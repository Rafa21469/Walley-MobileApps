package com.example.walley.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.walley.R
import com.example.walley.ui.screens.transactions.formatRupiah

/** Pilihan "sembunyikan nominal" yang berlaku bersama untuk Transaksi, Ringkasan, dan Anggaran. */
data class AmountVisibility(val hidden: Boolean = false, val onToggle: () -> Unit = {})

val LocalAmountVisibility = compositionLocalOf { AmountVisibility() }

private const val HIDDEN_RUPIAH = "Rp ••••••"

fun rupiahText(amount: Double, hidden: Boolean): String = if (hidden) HIDDEN_RUPIAH else formatRupiah(amount)

/** Nominal untuk layar: disamarkan jika pengguna menyembunyikannya lewat [AmountVisibilityButton]. */
@Composable
@ReadOnlyComposable
fun shownRupiah(amount: Double): String = rupiahText(amount, LocalAmountVisibility.current.hidden)

/** Tombol mata di kartu utama untuk menyembunyikan atau menampilkan semua nominal. */
@Composable
fun AmountVisibilityButton(modifier: Modifier = Modifier) {
    val visibility = LocalAmountVisibility.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = visibility.onToggle)
    ) {
        Icon(
            painter = painterResource(if (visibility.hidden) R.drawable.ic_eye_off else R.drawable.ic_eye),
            contentDescription = if (visibility.hidden) "Tampilkan nominal" else "Sembunyikan nominal",
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(20.dp)
        )
    }
}
