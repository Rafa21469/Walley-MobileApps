package com.example.walley.ui.screens.summary

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.example.walley.util.NotificationPermissionHelper

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walley.R
import com.example.walley.model.TransactionType
import com.example.walley.ui.components.AmountVisibilityButton
import com.example.walley.ui.components.shownRupiah
import com.example.walley.ui.components.MAX_MONTH_OFFSET
import com.example.walley.ui.components.MonthSwitcher
import com.example.walley.ui.components.monthSwipe
import com.example.walley.ui.components.TransactionCalendarSheet
import com.example.walley.ui.components.BudgetLimitDialog
import com.example.walley.util.CategoryBreakdown
import com.example.walley.ui.components.categoryIconRes
import com.example.walley.util.CategoryShare
import com.example.walley.util.SourceBreakdown
import com.example.walley.util.SourceChannel
import com.example.walley.util.SourceShare
import com.example.walley.util.SummaryDonutData
import com.example.walley.ui.components.SlidingSegmentedControl
import com.example.walley.ui.components.WalleyIcons
import com.example.walley.ui.screens.budget.formatPercentage
import com.example.walley.ui.screens.transactions.TransactionsViewModel
import com.example.walley.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
@Composable
fun SummaryScreen(
    viewModel: TransactionsViewModel = viewModel(),
    onNavigateToBudget: () -> Unit = {}
) {
    val transactions by viewModel.transactionsState.collectAsState()

    var monthOffset by remember { mutableIntStateOf(0) }
    var showCalendar by remember { mutableStateOf(false) }
    if (showCalendar) {
        TransactionCalendarSheet(
            transactions = transactions,
            monthOffset = monthOffset,
            onPickMonth = { offset ->
                monthOffset = offset.coerceAtMost(MAX_MONTH_OFFSET)
                showCalendar = false
            },
            onDismiss = { showCalendar = false }
        )
    }
    val selectedMonthCal = remember(monthOffset) {
        Calendar.getInstance().apply { add(Calendar.MONTH, monthOffset) }
    }
    val selectedMonthLabel = remember(monthOffset) {
        SimpleDateFormat("MMMM yyyy", Locale("id", "ID")).format(selectedMonthCal.time)
            .replaceFirstChar { it.uppercase() }
    }

    val filteredTransactions = remember(transactions, monthOffset) {
        val targetYear = selectedMonthCal.get(Calendar.YEAR)
        val targetMonth = selectedMonthCal.get(Calendar.MONTH)
        val cal = Calendar.getInstance()
        transactions.filter { tx ->
            !tx.needsReview && if (tx.timestamp <= 0L) {
                monthOffset == 0
            } else {
                cal.timeInMillis = tx.timestamp
                cal.get(Calendar.YEAR) == targetYear && cal.get(Calendar.MONTH) == targetMonth
            }
        }
    }

    // Hitung pengeluaran per kategori (case & trim insensitive)
    val expenseByCategory = remember(filteredTransactions) {
        filteredTransactions
            .filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.categoryName.trim() }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
    }
    val totalExpense = remember(expenseByCategory) { expenseByCategory.values.sum() }
    // Data daftar "Per kategori" untuk bulan terpilih (tampilan saja; Batas anggaran tetap pakai expenseByCategory).
    val customCategories by viewModel.customCategories.collectAsState()
    val categoryShares = remember(expenseByCategory, customCategories) {
        CategoryBreakdown.build(expenseByCategory, customCategories.map { it.name })
    }
    val totalIncome = remember(filteredTransactions) {
        filteredTransactions
            .filter { it.type == TransactionType.INCOME }
            .sumOf { it.amount }
    }
    val expenseBySource = remember(filteredTransactions) {
        SourceBreakdown.build(filteredTransactions, TransactionType.EXPENSE)
    }
    val incomeBySource = remember(filteredTransactions) {
        SourceBreakdown.build(filteredTransactions, TransactionType.INCOME)
    }
    val netBalance = totalIncome - totalExpense

    // Batas anggaran yang disimpan pengguna. Jika belum diatur, kartu Status dan Insight tampil netral;
    // nilai bawaan (BudgetDefaults) hanya menjadi contoh angka di dialog.
    val budgetLimits by viewModel.budgetLimits.collectAsState()
    var showBudgetDialog by remember { mutableStateOf(false) }
    val monthlyBudget = budgetLimits.monthlyLimit ?: 0.0
    val hasAnyBudget = budgetLimits.isMonthlySet || budgetLimits.configuredCategories().isNotEmpty()
    val catLimits = remember(budgetLimits) { budgetLimits.configuredCategories() }
    val totalBudgetPct = if (monthlyBudget > 0) (totalExpense / monthlyBudget).toFloat() else 0f

    // Pemakaian per kategori anggaran (Makan & Minum digabung ke Belanja, sama seperti halaman Anggaran).
    val budgetExpenseByCategory = remember(expenseByCategory) {
        expenseByCategory.entries
            .groupBy { (cat, _) ->
                if (cat.trim().equals("Makan & Minum", ignoreCase = true)) "Belanja" else cat.trim()
            }
            .mapValues { (_, entries) -> entries.sumOf { it.value } }
    }
    val categoryBudgetPcts = catLimits.map { (catName, limit) ->
        val spent = budgetExpenseByCategory[catName] ?: 0.0
        catName to (if (limit > 0) (spent / limit).toFloat() else 0f)
    }
    val overBudgetNames = categoryBudgetPcts.filter { it.second >= 1f }.map { it.first }
    val nearBudgetNames = categoryBudgetPcts.filter { it.second >= 0.8f && it.second < 1f }.map { it.first }
    val safeBudgetCount = categoryBudgetPcts.size - overBudgetNames.size - nearBudgetNames.size

    // Izin notifikasi (Android 13+) diminta saat batas disimpan. Hasilnya tidak memengaruhi penyimpanan.
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Ditolak atau diizinkan: batas tetap tersimpan, notifikasi hanya dikirim jika diizinkan. */ }

    if (showBudgetDialog) {
        BudgetLimitDialog(
            monthlyLimit = budgetLimits.monthlyLimit,
            categoryLimits = budgetLimits.dialogCategories(),
            isFirstSetup = !budgetLimits.hasAnyLimit,
            onDismiss = { showBudgetDialog = false },
            onSave = { monthly, categories ->
                viewModel.saveBudgetLimits(monthly, categories)
                showBudgetDialog = false
                if (NotificationPermissionHelper.needsPostNotificationPermission(context)) {
                    runCatching {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
        )
    }

    val categoryList = remember {
        listOf(
            "Makan & Minum" to R.drawable.ic_soup,
            "Transport" to R.drawable.ic_car_front,
            "Belanja" to R.drawable.ic_handbag,
            "Hiburan" to R.drawable.ic_gamepad,
            "Lainnya" to R.drawable.ic_more_horizontal
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Dark Header Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                    .background(WalleyHeroBrush, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .monthSwipe(
                                monthOffset = monthOffset,
                                onMonthOffsetChange = { monthOffset = it.coerceAtMost(MAX_MONTH_OFFSET) }
                            )
                            .padding(20.dp)
                    ) {
                        // Header: navigasi bulan
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MonthSwitcher(
                                label = selectedMonthLabel,
                                monthOffset = monthOffset,
                                onMonthOffsetChange = { monthOffset = it.coerceAtMost(MAX_MONTH_OFFSET) },
                                iconSize = 20.dp,
                                fontSize = 15.sp,
                                onLabelClick = { showCalendar = true }
                            )
                            AmountVisibilityButton()
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text("Total pengeluaran", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = shownRupiah(totalExpense),
                            color = Color.White,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Total pemasukan", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                                Text(
                                    text = "+${shownRupiah(totalIncome)}",
                                    color = IncomeCyan,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Selisih bersih", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                                Text(
                                    text = if (netBalance >= 0) "+${shownRupiah(netBalance)}" else "-${shownRupiah(-netBalance)}",
                                    color = if (netBalance >= 0) Color.White else Color(0xFFFCA5A5),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${filteredTransactions.size} Transaksi Tercatat", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                            Text(
                                text = if (monthlyBudget > 0) "${formatPercentage(totalBudgetPct)} dari anggaran" else "Belum ada batas anggaran",
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // Kartu "Insight bulan ini": kesimpulan singkat dari data yang sudah ada.
            item {
                val hasAlert = overBudgetNames.isNotEmpty() || nearBudgetNames.isNotEmpty()
                val insightColor = when {
                    overBudgetNames.isNotEmpty() -> ExpenseRed
                    nearBudgetNames.isNotEmpty() -> BadgeReviewText
                    else -> WalleyCyan
                }
                val firstSentence = if (totalExpense == 0.0) {
                    "Belum ada pengeluaran di $selectedMonthLabel."
                } else {
                    val largest = categoryShares.first()
                    "Pengeluaran terbesar di ${largest.name} (${largest.percentLabel} dari total)."
                }
                val secondSentence = when {
                    totalExpense == 0.0 -> "Catat transaksi untuk melihat ringkasan pengeluaranmu."
                    !hasAnyBudget -> "Batas anggaran belum diatur."
                    catLimits.isEmpty() -> "Batas per kategori belum diatur."
                    overBudgetNames.isNotEmpty() -> "${overBudgetNames.joinToString(", ")} sudah melewati batas anggaran."
                    nearBudgetNames.isNotEmpty() -> "${nearBudgetNames.joinToString(", ")} hampir mencapai batas anggaran."
                    else -> "Semua kategori masih di bawah batas anggaran."
                }
                SummarySectionCard {
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(insightColor.copy(alpha = 0.12f))
                        ) {
                            Icon(
                                painter = painterResource(if (hasAlert) R.drawable.ic_alert_triangle else R.drawable.ic_shield_check),
                                contentDescription = if (hasAlert) "Perlu perhatian" else "Insight",
                                tint = insightColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Insight bulan ini", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(firstSentence, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                secondSentence,
                                color = if (hasAlert) insightColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            // Section rincian bulan ini: donat Pengeluaran / Pemasukan / Selisih
            item {
                Text("Rincian bulan ini", color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            item {
                var donutMode by remember { mutableIntStateOf(0) }
                val darkChart = isWalleyDark
                val iconByCategory = categoryList.toMap()

                val incomeShares = remember(filteredTransactions) {
                    SummaryDonutData.incomeBySource(
                        filteredTransactions
                            .filter { it.type == TransactionType.INCOME }
                            .map { it.merchant to it.amount }
                    )
                }
                val cashflowShares = remember(totalIncome, totalExpense) {
                    SummaryDonutData.cashflow(totalIncome, totalExpense)
                }
                val expenseCount = filteredTransactions.count { it.type == TransactionType.EXPENSE }
                val incomeCount = filteredTransactions.count { it.type == TransactionType.INCOME }

                // Potongan yang disorot (dari donat atau daftar); null = semua penuh dan tengahnya total.
                // Kembali ke null saat ganti tampilan atau datanya berubah (misalnya ganti bulan).
                var selectedIndex by remember(donutMode, categoryShares, incomeShares, cashflowShares) {
                    mutableStateOf<Int?>(null)
                }
                val toggle: (Int?) -> Unit = { index ->
                    selectedIndex = if (index == null || index == selectedIndex) null else index
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SlidingSegmentedControl(
                            options = listOf("Pengeluaran", "Pemasukan", "Selisih"),
                            selectedIndex = donutMode,
                            onSelect = { donutMode = it },
                            itemHeight = 40.dp,
                            fontSize = 13.sp
                        )

                        when (donutMode) {
                            0 -> if (categoryShares.isEmpty()) {
                                DonutEmptyText("Belum ada transaksi pengeluaran bulan ini.")
                            } else {
                                SummaryDonut(
                                    segments = categoryShares.map { share ->
                                        DonutSegment(
                                            share = share,
                                            color = categoryColor(share.name, darkChart),
                                            iconRes = iconByCategory[share.name] ?: categoryIconRes(share.name, customCategories)
                                        )
                                    },
                                    selectedIndex = selectedIndex,
                                    onSelect = toggle,
                                    totalTitle = "Total pengeluaran",
                                    totalAmount = totalExpense,
                                    totalPrefix = "",
                                    totalColor = MaterialTheme.colorScheme.onSurface,
                                    totalCaption = "$expenseCount transaksi",
                                    animationKey = Triple(donutMode, monthOffset, categoryShares)
                                )
                                val largest = categoryShares.first()
                                DonutEmptyText("Terbesar: ${largest.name}, ${largest.percentLabel} dari pengeluaran")
                                categoryShares.forEachIndexed { index, share ->
                                    CategoryProgressRow(
                                        iconByCategory[share.name] ?: categoryIconRes(share.name, customCategories),
                                        share.name,
                                        shownRupiah(share.amount),
                                        share.percentLabel,
                                        share.fraction,
                                        isSelected = index == selectedIndex,
                                        onClick = { toggle(index) }
                                    )
                                }
                            }

                            1 -> if (incomeShares.isEmpty()) {
                                DonutEmptyText("Belum ada pemasukan bulan ini.")
                            } else {
                                val segments = incomeShares.mapIndexed { index, share ->
                                    DonutSegment(
                                        share = share,
                                        color = incomeSourceColor(index, share.name),
                                        iconRes = if (share.name == SummaryDonutData.OTHER) R.drawable.ic_more_horizontal else R.drawable.ic_wallet
                                    )
                                }
                                SummaryDonut(
                                    segments = segments,
                                    selectedIndex = selectedIndex,
                                    onSelect = toggle,
                                    totalTitle = "Total pemasukan",
                                    totalAmount = totalIncome,
                                    totalPrefix = "",
                                    totalColor = IncomeCyan,
                                    totalCaption = "$incomeCount transaksi",
                                    animationKey = Triple(donutMode, monthOffset, incomeShares)
                                )
                                segments.forEachIndexed { index, seg ->
                                    DonutLegendRow(seg, isSelected = index == selectedIndex, onClick = { toggle(index) })
                                }
                            }

                            else -> if (cashflowShares.isEmpty()) {
                                DonutEmptyText("Belum ada transaksi bulan ini.")
                            } else {
                                val remaining = SummaryDonutData.remainingPercent(totalIncome, totalExpense)
                                val segments = cashflowShares.map { share ->
                                    val isIncome = share.name == SummaryDonutData.INCOME
                                    DonutSegment(
                                        share = share,
                                        color = if (isIncome) IncomeCyan else ExpenseRed,
                                        iconRes = if (isIncome) R.drawable.ic_trending_up else R.drawable.ic_trending_down
                                    )
                                }
                                SummaryDonut(
                                    segments = segments,
                                    selectedIndex = selectedIndex,
                                    onSelect = toggle,
                                    totalTitle = if (netBalance >= 0) "Sisa uang bulan ini" else "Pengeluaran melebihi pemasukan",
                                    totalAmount = kotlin.math.abs(netBalance),
                                    totalPrefix = if (netBalance >= 0) "+" else "-",
                                    totalColor = if (netBalance >= 0) IncomeCyan else ExpenseRed,
                                    totalCaption = remaining?.let { "$it% pemasukan tersisa" } ?: "Belum ada pemasukan",
                                    animationKey = Triple(donutMode, monthOffset, cashflowShares)
                                )
                                segments.forEachIndexed { index, seg ->
                                    DonutLegendRow(seg, isSelected = index == selectedIndex, onClick = { toggle(index) })
                                }
                            }
                        }
                    }
                }
            }

            // Section "Per sumber (bank & e-wallet)"
            item {
                Text("Per sumber (bank & e-wallet)", color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            item {
                var sourceMode by remember { mutableIntStateOf(0) }
                val activeShares = if (sourceMode == 0) expenseBySource else incomeBySource
                val isIncomeMode = sourceMode == 1

                SummarySectionCard {
                    SlidingSegmentedControl(
                        options = listOf("Pengeluaran", "Pemasukan"),
                        selectedIndex = sourceMode,
                        onSelect = { sourceMode = it },
                        itemHeight = 40.dp,
                        fontSize = 13.sp
                    )

                    if (activeShares.isEmpty()) {
                        Text(
                            text = if (isIncomeMode) {
                                "Belum ada pemasukan tercatat bulan ini."
                            } else {
                                "Belum ada pengeluaran tercatat bulan ini."
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp
                        )
                    } else {
                        activeShares.forEachIndexed { index, share ->
                            SourceBreakdownRow(
                                share = share,
                                isIncome = isIncomeMode
                            )
                            if (index < activeShares.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }

            // Section "Dibanding bulan lalu"
            item {
                Text("Dibanding bulan lalu", color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            item {
                val previousMonthCal = remember(monthOffset) {
                    Calendar.getInstance().apply { add(Calendar.MONTH, monthOffset - 1) }
                }
                val previousMonthLabel = remember(monthOffset) {
                    SimpleDateFormat("MMMM yyyy", Locale("id", "ID")).format(previousMonthCal.time)
                        .replaceFirstChar { it.uppercase() }
                }
                // Filter bulan sebelumnya memakai aturan yang sama dengan bulan terpilih.
                val previousExpense = remember(transactions, monthOffset) {
                    val targetYear = previousMonthCal.get(Calendar.YEAR)
                    val targetMonth = previousMonthCal.get(Calendar.MONTH)
                    transactions.filter { tx ->
                        !tx.needsReview && tx.type == TransactionType.EXPENSE && if (tx.timestamp <= 0L) {
                            monthOffset - 1 == 0
                        } else {
                            val cal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
                            cal.get(Calendar.YEAR) == targetYear && cal.get(Calendar.MONTH) == targetMonth
                        }
                    }.sumOf { it.amount }
                }
                val diff = totalExpense - previousExpense

                SummarySectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(selectedMonthLabel, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(shownRupiah(totalExpense), color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text(previousMonthLabel, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(shownRupiah(previousExpense), color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Tanpa data bulan lalu tidak ada pembanding, jadi tampil netral (bukan naik/turun).
                    val hasComparison = previousExpense > 0.0 && diff != 0.0
                    val isUp = diff > 0
                    val trendColor = when {
                        !hasComparison -> MaterialTheme.colorScheme.onSurfaceVariant
                        isUp -> ExpenseRed
                        else -> Color(0xFF16A34A)
                    }
                    val trendText = when {
                        previousExpense == 0.0 -> "Belum ada data bulan lalu untuk dibandingkan"
                        diff == 0.0 -> "Sama dengan bulan lalu"
                        else -> {
                            val pct = kotlin.math.abs(diff) / previousExpense * 100
                            val pctLabel = if (pct > 0 && pct < 1) "<1%" else "${pct.toInt()}%"
                            (if (isUp) "Naik " else "Turun ") + "${shownRupiah(kotlin.math.abs(diff))} ($pctLabel)"
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (hasComparison) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(trendColor.copy(alpha = 0.12f))
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_arrow_down),
                                    contentDescription = if (isUp) "Pengeluaran naik" else "Pengeluaran turun",
                                    tint = trendColor,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .rotate(if (isUp) 180f else 0f)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        Text(
                            trendText,
                            color = trendColor,
                            fontSize = 13.sp,
                            fontWeight = if (hasComparison) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            // Section "Transaksi terbesar"
            item {
                Text("Transaksi terbesar", color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            item {
                val topExpenses = remember(filteredTransactions) {
                    filteredTransactions
                        .filter { it.type == TransactionType.EXPENSE }
                        .sortedByDescending { it.amount }
                        .take(3)
                }
                val dateFormat = remember { SimpleDateFormat("d MMM yyyy", Locale("id", "ID")) }
                SummarySectionCard {
                    if (topExpenses.isEmpty()) {
                        Text("Belum ada transaksi pengeluaran bulan ini.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    } else {
                        topExpenses.forEachIndexed { index, tx ->
                            val color = categoryColor(tx.categoryName, isWalleyDark)
                            val dateLabel = if (tx.timestamp > 0L) dateFormat.format(java.util.Date(tx.timestamp)) else tx.dayGroup
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(color.copy(alpha = 0.12f))
                                ) {
                                    Icon(
                                        painter = painterResource(categoryIconRes(tx.categoryName, customCategories)),
                                        contentDescription = tx.categoryName,
                                        tint = color,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        tx.merchant.ifBlank { tx.categoryName },
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(tx.categoryName, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                                    Text(dateLabel, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f), fontSize = 11.sp)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("-${shownRupiah(tx.amount)}", color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                            if (index < topExpenses.size - 1) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }

            // Section "Status anggaran" (detail lengkap ada di tab Anggaran)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Status anggaran", color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    // Tombol kapsul lembut: latar & garis cyan tipis, ikon dalam lingkaran aksen, panah penanda.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(WalleyCyan.copy(alpha = 0.08f))
                            .border(1.dp, WalleyCyan.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button) { showBudgetDialog = true }
                            .padding(start = 6.dp, end = 10.dp, top = 6.dp, bottom = 6.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(WalleyCyan.copy(alpha = 0.18f))
                        ) {
                            Icon(painter = painterResource(R.drawable.ic_settings), contentDescription = "Settings", modifier = Modifier.size(14.dp), tint = WalleyCyan)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Atur batas anggaran", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = WalleyIcons.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(role = Role.Button) {
                            if (catLimits.isEmpty()) showBudgetDialog = true else onNavigateToBudget()
                        }
                ) {
                    if (catLimits.isEmpty()) {
                        // Belum ada batas kategori yang disimpan: tampil netral, ketuk untuk mengatur.
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Belum ada batas per kategori",
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    "Atur batas supaya Walley bisa memantau pengeluaranmu.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp
                                )
                            }
                            Icon(
                                imageVector = WalleyIcons.ChevronRight,
                                contentDescription = "Atur batas anggaran",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${catLimits.size} kategori dengan batas anggaran",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text("Lihat detail", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Icon(
                                imageVector = WalleyIcons.ChevronRight,
                                contentDescription = "Buka halaman Anggaran",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BudgetCountTile("Aman", safeBudgetCount, Color(0xFF16A34A), Modifier.weight(1f))
                            BudgetCountTile("Hampir habis", nearBudgetNames.size, BadgeReviewText, Modifier.weight(1f))
                            BudgetCountTile("Melebihi", overBudgetNames.size, ExpenseRed, Modifier.weight(1f))
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(80.dp))
            }
        }
    }
}

/** Warna tiap kategori, dipakai bersama oleh grafik donat dan daftar kategori. */
private val CustomCategoryColors = listOf(
    Color(0xFF14B8A6),
    Color(0xFFEC4899),
    Color(0xFFF97316),
    Color(0xFF6366F1),
    Color(0xFF84CC16)
)

/**
 * Di mode gelap warna kategori diredam (dicampur sedikit ke abu) supaya grafik tidak terlalu
 * mencolok di latar hitam; tiap kategori tetap bisa dibedakan.
 */
private fun categoryColor(name: String, dark: Boolean = false): Color {
    val base = categoryBaseColor(name)
    return if (dark) androidx.compose.ui.graphics.lerp(base, Color(0xFF8A8A92), 0.30f) else base
}

private fun categoryBaseColor(name: String): Color = when {
    name.contains("Makan", ignoreCase = true) || name.contains("Minum", ignoreCase = true) -> WalleyCyan
    name.contains("Hiburan", ignoreCase = true) -> Color(0xFFF59E0B)
    name.contains("Belanja", ignoreCase = true) -> Color(0xFF8B5CF6)
    name.contains("Transport", ignoreCase = true) -> Color(0xFF3B82F6)
    name.trim().equals("Lainnya", ignoreCase = true) -> Color(0xFF94A3B8)
    // Kategori kustom: warna tetap dari namanya supaya tidak berubah-ubah antar layar.
    else -> CustomCategoryColors[Math.floorMod(name.trim().lowercase().hashCode(), CustomCategoryColors.size)]
}

/**
 * Grafik donat dari porsi asli tiap kategori ([CategoryShare.fraction]).
 * Segmen terpilih berwarna penuh, segmen lain dibuat pudar.
 */
/** Satu potongan donat Ringkasan. */
private data class DonutSegment(
    val share: CategoryShare,
    val color: Color,
    val iconRes: Int
)

/** Warna sumber pemasukan: cyan untuk sumber terbesar, lalu warna lain yang tetap mudah dibedakan. */
private fun incomeSourceColor(index: Int, name: String): Color = when {
    name == SummaryDonutData.OTHER -> Color(0xFF94A3B8)
    else -> listOf(IncomeCyan, Color(0xFF14B8A6), Color(0xFF6366F1), Color(0xFF84CC16))[index % 4]
}

private const val DONUT_DRAW_MS = 750
/** Sudut (derajat) yang dibutuhkan ikon untuk muncul penuh setelah garis donat melewatinya. */
private const val ICON_POP_DEGREES = 50f

/**
 * Donat tebal dengan ujung rata, celah tipis antar potongan, dan ikon di tengah tiap potongan.
 *
 * - Saat muncul (ganti tampilan atau bulan) donat digambar memutar searah jarum jam dari atas,
 *   ikon muncul satu per satu saat garisnya lewat, dan angka di tengah naik dari 0.
 * - Potongan atau ikonnya bisa ditekan untuk menyorotnya (yang lain memudar pelan); menekan
 *   potongan yang sama atau bagian tengah kembali ke total.
 */
@Composable
private fun SummaryDonut(
    segments: List<DonutSegment>,
    selectedIndex: Int?,
    onSelect: (Int?) -> Unit,
    totalTitle: String,
    totalAmount: Double,
    totalPrefix: String,
    totalColor: Color,
    totalCaption: String,
    animationKey: Any
) {
    val total = segments.sumOf { it.share.fraction.toDouble() }.toFloat().takeIf { it > 0f } ?: 1f
    val sweeps = segments.map { it.share.fraction / total * 360f }
    // Sudut awal tiap potongan, dihitung dari atas (0 = jam 12) searah jarum jam.
    val starts = sweeps.runningFold(0f) { acc, s -> acc + s }.dropLast(1)
    val dark = isWalleyDark
    val badgeColor = if (dark) Color(0xFF26262B) else Color.White
    val ringBackground = MaterialTheme.colorScheme.surface
    val currentOnSelect by rememberUpdatedState(onSelect)

    val progress = remember { Animatable(0f) }
    LaunchedEffect(animationKey) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(DONUT_DRAW_MS, easing = FastOutSlowInEasing))
    }
    // Pudar halus per potongan saat ada yang disorot.
    val alphas = segments.indices.map { index ->
        animateFloatAsState(
            targetValue = if (selectedIndex != null && index != selectedIndex) 0.25f else 1f,
            animationSpec = tween(220),
            label = "donutAlpha$index"
        )
    }

    val chartSize = 232.dp
    val stroke = 24.dp
    val badge = 32.dp
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(chartSize)
                .pointerInput(segments) {
                    detectTapGestures { tap ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dx = tap.x - cx
                        val dy = tap.y - cy
                        val distance = kotlin.math.sqrt(dx * dx + dy * dy)
                        val ringRadius = (size.width - badge.toPx()) / 2f
                        val halfBand = stroke.toPx() / 2f + 10.dp.toPx()
                        when {
                            distance < ringRadius - halfBand -> currentOnSelect(null)
                            distance <= ringRadius + halfBand -> {
                                // Sudut dari atas searah jarum jam (0..360).
                                var angle = Math.toDegrees(kotlin.math.atan2(dy, dx).toDouble()).toFloat() + 90f
                                if (angle < 0f) angle += 360f
                                val hit = starts.indices.lastOrNull { starts[it] <= angle } ?: 0
                                currentOnSelect(hit)
                            }
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val inset = badge.toPx() / 2
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                val gap = if (segments.size > 1) 1.2f else 0f
                val drawn = progress.value * 360f
                segments.forEachIndexed { index, seg ->
                    val visible = (drawn - starts[index]).coerceIn(0f, sweeps[index])
                    val sweep = if (visible >= sweeps[index]) sweeps[index] - gap else visible - gap / 2
                    if (sweep <= 0f) return@forEachIndexed
                    drawArc(
                        color = seg.color.copy(alpha = alphas[index].value),
                        startAngle = -90f + starts[index] + gap / 2,
                        sweepAngle = sweep.coerceAtLeast(0.6f),
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke.toPx())
                    )
                }
            }

            // Ikon di tengah tiap potongan (potongan di bawah 4% tidak diberi ikon supaya tidak bertumpuk).
            val radius = (chartSize - badge) / 2
            segments.forEachIndexed { index, seg ->
                if (sweeps[index] / 360f < 0.04f) return@forEachIndexed
                val midDegrees = starts[index] + sweeps[index] / 2
                val mid = Math.toRadians((midDegrees - 90f).toDouble())
                Surface(
                    onClick = { currentOnSelect(index) },
                    shape = CircleShape,
                    color = badgeColor,
                    border = androidx.compose.foundation.BorderStroke(2.dp, ringBackground),
                    shadowElevation = if (dark) 0.dp else 3.dp,
                    modifier = Modifier
                        .offset(
                            x = radius * kotlin.math.cos(mid).toFloat(),
                            y = radius * kotlin.math.sin(mid).toFloat()
                        )
                        .size(badge)
                        .graphicsLayer {
                            // Ikon membesar dari 0 saat garis donat melewati tengah potongannya.
                            val pop = ((progress.value * 360f - midDegrees) / ICON_POP_DEGREES).coerceIn(0f, 1f)
                            val eased = FastOutSlowInEasing.transform(pop)
                            scaleX = eased
                            scaleY = eased
                            alpha = eased
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(seg.iconRes),
                            contentDescription = seg.share.name,
                            tint = seg.color.copy(alpha = (alphas[index].value * 1.2f).coerceAtMost(1f)),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            val selected = selectedIndex?.let { segments.getOrNull(it) }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 52.dp)
            ) {
                Text(
                    selected?.share?.name ?: totalTitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                // Angka total naik dari 0 bersamaan dengan donat digambar.
                val shownAmount = selected?.share?.amount ?: (totalAmount * progress.value)
                Text(
                    (if (selected == null) totalPrefix else "") + shownRupiah(kotlin.math.round(shownAmount)),
                    color = selected?.color ?: totalColor,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    selected?.let { "${it.share.percentLabel} dari total" } ?: totalCaption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}

/** Baris keterangan donat Pemasukan dan Selisih: titik warna, nama, nominal, dan persen. Bisa ditekan. */
@Composable
private fun DonutLegendRow(segment: DonutSegment, isSelected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(segment.color, CircleShape)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            segment.share.name,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(shownRupiah(segment.share.amount), color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            segment.share.percentLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.width(36.dp)
        )
    }
}

@Composable
private fun DonutEmptyText(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 6.dp)
    )
}

@Composable
fun CategoryProgressRow(
    iconResId: Int?,
    title: String,
    amountStr: String,
    pctStr: String,
    progress: Float,
    isSelected: Boolean = false,
    onClick: () -> Unit = {}
) {
    val color = categoryColor(title, isWalleyDark)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f) else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    painter = painterResource(iconResId ?: R.drawable.ic_more_horizontal),
                    contentDescription = title,
                    modifier = Modifier.size(16.dp),
                    tint = color
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(amountStr, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    pctStr,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(min = 30.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = color,
            trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            gapSize = 0.dp,
            drawStopIndicator = {}
        )
    }
}
/** Kotak kecil jumlah kategori per status di kartu Status anggaran. */
@Composable
private fun BudgetCountTile(label: String, count: Int, color: Color, modifier: Modifier = Modifier) {
    val active = count > 0
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) color.copy(alpha = 0.10f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f))
            .padding(vertical = 10.dp)
    ) {
        Text(
            count.toString(),
            color = if (active) color else MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
    }
}

private fun summarySourceLogoRes(sourceName: String): Int? {
    val name = sourceName.lowercase()
    return when {
        name.contains("gopay") -> R.drawable.logo_gopay
        name.contains("dana") -> R.drawable.logo_dana
        name.contains("shopeepay") || name.contains("shopee") -> R.drawable.logo_shopeepay
        name.contains("ovo") -> R.drawable.logo_ovo
        name.contains("linkaja") -> R.drawable.logo_linkaja
        name.contains("bca") -> R.drawable.logo_bca
        name.contains("mandiri") || name.contains("livin") -> R.drawable.logo_mandiri
        name.contains("bni") || name.contains("wondr") -> R.drawable.logo_bni
        name.contains("seabank") -> R.drawable.logo_seabank
        name.contains("bri") || name.contains("brimo") -> R.drawable.logo_bri
        name.contains("jago") -> R.drawable.logo_jago
        name.contains("bsi") || name.contains("byond") -> R.drawable.logo_bsi
        name.contains("octo") || name.contains("cimb") -> R.drawable.logo_cimb
        name.contains("permata") -> R.drawable.logo_permata
        name.contains("jenius") -> R.drawable.logo_jenius
        name.contains("neobank") -> R.drawable.logo_neobank
        name.contains("allo") -> R.drawable.logo_allo
        name.contains("superbank") -> R.drawable.logo_superbank
        name.contains("krom") -> R.drawable.logo_krom
        name.contains("gmail") -> R.drawable.logo_gmail
        else -> null
    }
}

@Composable
private fun SourceBreakdownRow(
    share: SourceShare,
    isIncome: Boolean
) {
    val logoRes = summarySourceLogoRes(share.sourceName)
    val accentColor = if (isIncome) IncomeCyan else WalleyCyan
    val amountText = if (isIncome) "+${shownRupiah(share.amount)}" else "-${shownRupiah(share.amount)}"

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (logoRes != null) {
                Image(
                    painter = painterResource(id = logoRes),
                    contentDescription = share.sourceName,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.12f))
                ) {
                    Icon(
                        painter = painterResource(
                            id = if (share.channel == SourceChannel.EMAIL_BANK) R.drawable.ic_mail else R.drawable.ic_wallet
                        ),
                        contentDescription = share.sourceName,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = share.sourceName,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${share.channel.label} • ${share.transactionCount} transaksi",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = amountText,
                    color = if (isIncome) IncomeCyan else MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = share.percentLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(share.fraction.coerceIn(0.03f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(accentColor)
            )
        }
    }
}

/** Kartu standar halaman Ringkasan, gayanya sama dengan kartu "Per kategori". */
@Composable
private fun SummarySectionCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content
        )
    }
}

@Preview(showBackground = true)
@Composable
fun SummaryScreenPreview() {
    WalleyTheme {
        SummaryScreen()
    }
}
