package com.example.walley.ui.screens.budget

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.walley.R
import com.example.walley.model.TransactionType
import com.example.walley.ui.components.WalleyIcons
import com.example.walley.ui.screens.transactions.TransactionsViewModel
import com.example.walley.ui.components.shownRupiah
import com.example.walley.ui.theme.BadgeManualBg
import com.example.walley.ui.theme.BadgeReviewText
import com.example.walley.ui.theme.ExpenseRed
import com.example.walley.ui.theme.IconTileCyan
import com.example.walley.ui.theme.IconTileTint
import com.example.walley.ui.theme.TextDarkMuted
import com.example.walley.ui.theme.TextDarkPrimary
import com.example.walley.ui.theme.TextDarkSecondary
import com.example.walley.ui.theme.WalleyCardBorder
import com.example.walley.ui.theme.WalleyCardWhite
import com.example.walley.ui.theme.WalleyCyan
import com.example.walley.ui.theme.WalleyDarkNavy
import com.example.walley.ui.theme.WalleyHeroBrush
import com.example.walley.ui.theme.isWalleyDark
import com.example.walley.util.BudgetHistory
import com.example.walley.util.ExpenseEntry
import com.example.walley.util.HistoryStats
import com.example.walley.util.MonthBudgetSummary
import com.example.walley.util.MonthStatus
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val IdLocale = Locale("id", "ID")

/**
 * Riwayat Anggaran: pengeluaran 6 bulan terakhir dibanding batas yang berlaku di tiap bulan.
 * Grafik batang bisa diketuk untuk melihat rincian satu bulan; daftar di bawahnya juga bisa diketuk.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetHistoryScreen(
    viewModel: TransactionsViewModel,
    onBack: () -> Unit
) {
    val allTransactions by viewModel.transactionsState.collectAsState()
    val budgetLimits by viewModel.budgetLimits.collectAsState()
    val nowMillis = remember(allTransactions) { System.currentTimeMillis() }

    val months = remember(allTransactions, budgetLimits, nowMillis) {
        BudgetHistory.build(
            expenses = allTransactions
                .filter { !it.needsReview && it.type == TransactionType.EXPENSE }
                .map { ExpenseEntry(it.amount, it.timestamp) },
            history = budgetLimits.monthlyHistory,
            fallbackLimit = budgetLimits.monthlyLimit,
            nowMillis = nowMillis
        )
    }
    val stats = remember(months) { BudgetHistory.stats(months) }
    var selectedIndex by rememberSaveable { mutableIntStateOf(months.lastIndex) }
    val selected = months[selectedIndex.coerceIn(0, months.lastIndex)]

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Riwayat Anggaran", color = MaterialTheme.colorScheme.onBackground, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("${months.size} bulan terakhir", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(WalleyIcons.ChevronLeft, contentDescription = "Kembali", tint = MaterialTheme.colorScheme.onBackground)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                ChartCard(
                    months = months,
                    selectedIndex = selectedIndex,
                    onSelect = { selectedIndex = it }
                )
            }

            if (stats.monthsWithData > 0) {
                item { StatsCard(stats) }
            } else {
                item { EmptyHistoryCard() }
            }

            item {
                Text(
                    "Rincian per bulan",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // Terbaru di atas.
            val newestFirst = months.indices.reversed().toList()
            items(newestFirst, key = { months[it].monthKey }) { index ->
                MonthRow(
                    month = months[index],
                    selected = months[index].monthKey == selected.monthKey,
                    onClick = { selectedIndex = index }
                )
            }
        }
    }
}

/** Kartu navy: rincian bulan terpilih dan grafik batang 6 bulan dengan garis batas anggaran. */
@Composable
private fun ChartCard(months: List<MonthBudgetSummary>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    val selected = months[selectedIndex.coerceIn(0, months.lastIndex)]
    val onNavyMuted = Color.White.copy(alpha = 0.7f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(WalleyHeroBrush)
            .then(if (isWalleyDark) Modifier.border(1.dp, WalleyCardBorder, RoundedCornerShape(20.dp)) else Modifier)
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Pengeluaran ${fullMonthLabel(selected)}",
                color = onNavyMuted,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f)
            )
            StatusPill(selected.status, onNavy = true)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            shownRupiah(selected.spent),
            color = Color.White,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(limitLine(selected), color = onNavyMuted, fontSize = 13.sp)

        Spacer(modifier = Modifier.height(20.dp))
        BarChart(months = months, selectedIndex = selectedIndex, onSelect = onSelect)

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendDot(WalleyCyan, "Aman")
            LegendDot(amberOnNavy(), "Hampir habis")
            LegendDot(redOnNavy(), "Melebihi")
            LegendDash("Batas")
        }
    }
}

@Composable
private fun BarChart(months: List<MonthBudgetSummary>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    // Skala sama untuk semua bulan: nilai tertinggi (pengeluaran atau batas) plus ruang 12%.
    val maxValue = remember(months) {
        (months.maxOfOrNull { maxOf(it.spent, it.limit ?: 0.0) } ?: 0.0).let { if (it <= 0.0) 1.0 else it * 1.12 }
    }
    // Batang tumbuh dari bawah saat halaman dibuka.
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val grow by animateFloatAsState(if (started) 1f else 0f, tween(700), label = "grow")

    val stubColor = Color.White.copy(alpha = 0.14f)
    val limitColor = Color.White.copy(alpha = 0.55f)
    val baseColor = Color.White.copy(alpha = 0.12f)
    val amber = amberOnNavy()
    val red = redOnNavy()

    Row(modifier = Modifier.fillMaxWidth()) {
        months.forEachIndexed { index, month ->
            val isSelected = index == selectedIndex
            val spentText = shownRupiah(month.spent)
            val barColor = when (month.status) {
                MonthStatus.OVER_LIMIT -> red
                MonthStatus.NEAR_LIMIT -> amber
                MonthStatus.NO_LIMIT -> Color.White.copy(alpha = 0.75f)
                else -> WalleyCyan
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) Color.White.copy(alpha = 0.06f) else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(index) }
                    .semantics {
                        this.selected = isSelected
                        contentDescription = "${fullMonthLabel(month)}, $spentText, ${statusLabel(month.status)}"
                    }
                    .padding(top = 6.dp, bottom = 6.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                ) {
                    val barWidth = minOf(26.dp.toPx(), size.width * 0.5f)
                    val left = (size.width - barWidth) / 2f
                    val radius = CornerRadius(7.dp.toPx(), 7.dp.toPx())

                    drawLine(baseColor, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())

                    if (month.status == MonthStatus.NO_DATA) {
                        val stub = 4.dp.toPx()
                        drawRoundRect(stubColor, Offset(left, size.height - stub), Size(barWidth, stub), CornerRadius(stub / 2, stub / 2))
                    } else {
                        val h = (month.spent / maxValue * size.height * grow).toFloat().coerceAtLeast(4.dp.toPx())
                        drawRoundRect(
                            color = if (isSelected) barColor else barColor.copy(alpha = 0.7f),
                            topLeft = Offset(left, size.height - h),
                            size = Size(barWidth, h),
                            cornerRadius = radius
                        )
                    }

                    month.limit?.let { limit ->
                        val y = (size.height - limit / maxValue * size.height).toFloat()
                        drawLine(
                            color = limitColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    shortMonthLabel(month),
                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.55f),
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

/** Tiga angka ringkas: rata-rata, jumlah bulan melebihi batas, dan bulan paling hemat. */
@Composable
private fun StatsCard(stats: HistoryStats) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(WalleyCardWhite)
            .border(1.dp, WalleyCardBorder, RoundedCornerShape(16.dp))
            .padding(vertical = 14.dp)
    ) {
        StatItem(
            label = "Rata-rata/bulan",
            value = if (stats.averageSpent > 0.0) shownRupiah(stats.averageSpent) else "Belum ada",
            modifier = Modifier.weight(1.3f)
        )
        StatDivider()
        StatItem(
            label = "Melebihi batas",
            value = "${stats.monthsOverLimit} bulan",
            valueColor = if (stats.monthsOverLimit > 0) statusColor(MonthStatus.OVER_LIMIT) else TextDarkPrimary,
            modifier = Modifier.weight(1f)
        )
        StatDivider()
        StatItem(
            label = "Paling hemat",
            value = stats.lowestMonth?.let { shortMonthLabel(it) + " " + it.year } ?: "Belum ada",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StatItem(label: String, value: String, modifier: Modifier, valueColor: Color = TextDarkPrimary) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier.padding(horizontal = 6.dp)) {
        Text(label, color = TextDarkMuted, fontSize = 11.sp, maxLines = 1, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(4.dp))
        Text(value, color = valueColor, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, textAlign = TextAlign.Center)
    }
}

@Composable
private fun StatDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(34.dp)
            .background(WalleyCardBorder)
    )
}

@Composable
private fun EmptyHistoryCard() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(WalleyCardWhite)
            .border(1.dp, WalleyCardBorder, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        IconBox(R.drawable.ic_chart_column, IconTileCyan, IconTileTint)
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text("Belum ada pengeluaran", color = TextDarkPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(
                "Riwayat terisi otomatis dari transaksi pengeluaran yang tercatat setiap bulan.",
                color = TextDarkSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
    }
}

/** Satu baris bulan: nama bulan, terpakai dari batas, bilah persen, status, dan perubahan dari bulan sebelumnya. */
@Composable
private fun MonthRow(month: MonthBudgetSummary, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(WalleyCardWhite)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) WalleyCyan else WalleyCardBorder, shape)
            .clickable(role = Role.Button, onClickLabel = "Tampilkan di grafik", onClick = onClick)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Kotak bulan, contoh "DES / 2026".
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) IconTileCyan else BadgeManualBg)
                    .padding(top = 6.dp)
            ) {
                Text(
                    shortMonthLabel(month).uppercase(IdLocale),
                    color = if (selected) WalleyCyan else TextDarkPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 14.sp
                )
                Text(month.year.toString(), color = TextDarkMuted, fontSize = 10.sp, lineHeight = 12.sp)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    fullMonthLabel(month) + if (month.isCurrentMonth) " (berjalan)" else "",
                    color = TextDarkPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    if (month.status == MonthStatus.NO_DATA) "Belum ada pengeluaran" else shownRupiah(month.spent) + (month.limit?.let { " dari " + shownRupiah(it) } ?: ""),
                    color = TextDarkSecondary,
                    fontSize = 13.sp,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(month.status, onNavy = false)
        }

        if (month.usedPercent != null && month.status != MonthStatus.NO_DATA) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(BadgeManualBg)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth((month.usedPercent / 100f).coerceIn(0.02f, 1f))
                            .clip(RoundedCornerShape(3.dp))
                            .background(statusColor(month.status))
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text("${month.usedPercent}%", color = TextDarkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        month.changeFromPrevious?.let { change ->
            Spacer(modifier = Modifier.height(10.dp))
            val percent = (abs(change) * 100).roundToInt()
            val up = change > 0
            val color = when {
                percent == 0 -> TextDarkMuted
                up -> statusColor(MonthStatus.OVER_LIMIT)
                else -> WalleyCyan
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (percent != 0) {
                    Icon(
                        painter = painterResource(if (up) R.drawable.ic_trending_up else R.drawable.ic_trending_down),
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = when {
                        percent == 0 -> "Sama dengan bulan sebelumnya"
                        // Bulan berjalan belum selesai, jadi perbandingannya sementara.
                        up -> (if (month.isCurrentMonth) "Sejauh ini naik " else "Naik ") + "$percent% dari bulan sebelumnya"
                        else -> (if (month.isCurrentMonth) "Sejauh ini turun " else "Turun ") + "$percent% dari bulan sebelumnya"
                    },
                    color = color,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun StatusPill(status: MonthStatus, onNavy: Boolean) {
    val color = if (onNavy) {
        when (status) {
            MonthStatus.SAFE -> WalleyCyan
            MonthStatus.NEAR_LIMIT -> amberOnNavy()
            MonthStatus.OVER_LIMIT -> redOnNavy()
            else -> Color.White.copy(alpha = 0.7f)
        }
    } else {
        statusColor(status)
    }
    Box(
        modifier = Modifier
            .background(color.copy(alpha = if (onNavy) 0.16f else 0.12f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(statusLabel(status), color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(label, color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun LegendDash(label: String) {
    val dashColor = Color.White.copy(alpha = 0.55f)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(modifier = Modifier.size(width = 16.dp, height = 8.dp)) {
            drawLine(
                color = dashColor,
                start = Offset(0f, size.height / 2),
                end = Offset(size.width, size.height / 2),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
            )
        }
        Spacer(modifier = Modifier.width(5.dp))
        Text(label, color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun IconBox(@DrawableRes icon: Int, background: Color, tint: Color) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .background(background, RoundedCornerShape(12.dp))
    ) {
        Icon(painter = painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

/** Warna status di kartu putih/gelap: cyan aman, amber hampir habis, merah melebihi. */
@Composable
private fun statusColor(status: MonthStatus): Color = when (status) {
    MonthStatus.SAFE -> WalleyCyan
    MonthStatus.NEAR_LIMIT -> if (isWalleyDark) Color(0xFFF59E0B) else BadgeReviewText
    MonthStatus.OVER_LIMIT -> if (isWalleyDark) Color(0xFFF87171) else ExpenseRed
    MonthStatus.NO_LIMIT, MonthStatus.NO_DATA -> TextDarkMuted
}

/** Di atas latar navy warna dibuat lebih terang supaya tetap terbaca. */
private fun amberOnNavy() = Color(0xFFFBBF24)
private fun redOnNavy() = Color(0xFFF87171)

private fun statusLabel(status: MonthStatus): String = when (status) {
    MonthStatus.SAFE -> "Aman"
    MonthStatus.NEAR_LIMIT -> "Hampir habis"
    MonthStatus.OVER_LIMIT -> "Melebihi"
    MonthStatus.NO_LIMIT -> "Tanpa batas"
    MonthStatus.NO_DATA -> "Belum ada data"
}

@Composable
private fun limitLine(month: MonthBudgetSummary): String = when {
    month.status == MonthStatus.NO_DATA && month.limit != null -> "Batas " + shownRupiah(month.limit)
    month.status == MonthStatus.NO_DATA -> "Belum ada pengeluaran di bulan ini"
    month.limit == null -> "Belum ada batas anggaran di bulan ini"
    month.status == MonthStatus.OVER_LIMIT -> "Melebihi batas ${shownRupiah(month.limit)} sebesar ${shownRupiah(month.spent - month.limit)}"
    else -> "${month.usedPercent}% dari batas ${shownRupiah(month.limit)}"
}

private fun calendarOf(month: MonthBudgetSummary): Calendar = Calendar.getInstance().apply {
    clear()
    set(month.year, month.month, 1)
}

/** Contoh: "Desember 2026". */
private fun fullMonthLabel(month: MonthBudgetSummary): String =
    SimpleDateFormat("MMMM yyyy", IdLocale).format(calendarOf(month).time)

/** Contoh: "Des". */
private fun shortMonthLabel(month: MonthBudgetSummary): String =
    SimpleDateFormat("MMM", IdLocale).format(calendarOf(month).time)
