package com.example.walley.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/**
 * Offset bulan terbesar yang boleh dibuka: 0 = bulan berjalan menurut tanggal HP.
 * Bulan yang belum datang tidak bisa dipilih.
 */
const val MAX_MONTH_OFFSET = 0

fun canGoToNextMonth(monthOffset: Int): Boolean = monthOffset < MAX_MONTH_OFFSET

/**
 * Pemilih bulan (panah kiri, nama bulan, panah kanan) untuk header Transaksi dan Ringkasan.
 * Panah kanan tetap tampil di tempatnya tetapi redup dan tidak bisa ditekan saat sudah di bulan berjalan.
 */
@Composable
fun MonthSwitcher(
    label: String,
    monthOffset: Int,
    onMonthOffsetChange: (Int) -> Unit,
    iconSize: Dp,
    fontSize: TextUnit,
    iconPadding: Dp = 0.dp,
    contentColor: Color = Color.White
) {
    val canGoNext = canGoToNextMonth(monthOffset)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = WalleyIcons.ChevronLeft,
            contentDescription = "Bulan sebelumnya",
            tint = contentColor,
            modifier = Modifier
                .size(iconSize)
                .clickable(role = Role.Button) { onMonthOffsetChange(monthOffset - 1) }
                .padding(iconPadding)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            color = contentColor,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = WalleyIcons.ChevronRight,
            contentDescription = if (canGoNext) "Bulan berikutnya" else "Bulan berikutnya belum tersedia",
            tint = if (canGoNext) contentColor else contentColor.copy(alpha = 0.3f),
            modifier = Modifier
                .size(iconSize)
                .clickable(enabled = canGoNext, role = Role.Button) {
                    if (canGoToNextMonth(monthOffset)) onMonthOffsetChange(monthOffset + 1)
                }
                .padding(iconPadding)
        )
    }
}
