package com.example.walley.ui.screens.summary

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.example.walley.util.NotificationPermissionHelper

import androidx.compose.foundation.Canvas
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
import com.example.walley.ui.components.MAX_MONTH_OFFSET
import com.example.walley.ui.components.MonthSwitcher
import com.example.walley.ui.components.BudgetLimitDialog
import com.example.walley.util.CategoryBreakdown
import com.example.walley.ui.components.categoryIconRes
import com.example.walley.util.CategoryShare
import com.example.walley.ui.components.WalleyIcons
import com.example.walley.ui.screens.budget.formatPercentage
import com.example.walley.ui.screens.transactions.TransactionsViewModel
import com.example.walley.ui.screens.transactions.formatRupiah
import com.example.walley.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
@Composable
fun SummaryScreen(
    viewModel: TransactionsViewModel = viewModel(),
    onNavigateToBudget: () -> Unit = {},
    onOpenDrawer: () -> Unit = {}
) {
    val transactions by viewModel.transactionsState.collectAsState()

    var monthOffset by remember { mutableIntStateOf(0) }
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
        transactions.filter { tx ->
            if (tx.timestamp <= 0L) {
                monthOffset == 0
            } else {
                val cal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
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
    val netBalance = totalIncome - totalExpense

    // Batas anggaran yang disimpan pengguna. Jika belum diatur, kartu Status dan Insight tampil netral;
    // nilai bawaan (BudgetDefaults) hanya menjadi isian awal dialog.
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
            monthlyLimit = budgetLimits.effectiveMonthly(),
            categoryLimits = budgetLimits.effectiveCategories(),
            saveAll = !budgetLimits.isFullyConfigured,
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
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        // Header Row: Menu Sidebar di Kiri, Navigasi Bulan di Kanan
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onOpenDrawer,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_menu),
                                    contentDescription = "Menu Sidebar",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            MonthSwitcher(
                                label = selectedMonthLabel,
                                monthOffset = monthOffset,
                                onMonthOffsetChange = { monthOffset = it.coerceAtMost(MAX_MONTH_OFFSET) },
                                iconSize = 20.dp,
                                fontSize = 15.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text("Total pengeluaran", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatRupiah(totalExpense),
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
                                    text = "+${formatRupiah(totalIncome)}",
                                    color = IncomeCyan,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Selisih bersih", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                                Text(
                                    text = if (netBalance >= 0) "+${formatRupiah(netBalance)}" else "-${formatRupiah(-netBalance)}",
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

            // Section "Per kategori"
            item {
                Text("Per kategori", color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (totalExpense == 0.0) {
                            Text("Belum ada transaksi pengeluaran bulan ini.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        } else {
                            // Urut terbesar, persen Largest Remainder (total 100%), porsi kecil "<1%".
                            val iconByCategory = categoryList.toMap()
                            // Kategori yang disorot di donat; awalnya kategori terbesar (urutan pertama).
                            var selectedIndex by remember(categoryShares) { mutableIntStateOf(0) }
                            val selected = categoryShares.getOrNull(selectedIndex) ?: categoryShares.first()

                            CategoryDonutChart(
                                shares = categoryShares,
                                selectedIndex = selectedIndex,
                                centerTitle = selected.name,
                                centerAmount = formatRupiah(selected.amount),
                                centerCaption = "${selected.percentLabel} dari total",
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .padding(top = 4.dp)
                            )

                            val largest = categoryShares.first()
                            Text(
                                text = "Terbesar: ${largest.name}, ${largest.percentLabel} dari pengeluaran",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp, bottom = 6.dp)
                            )

                            categoryShares.forEachIndexed { index, share ->
                                CategoryProgressRow(
                                    iconByCategory[share.name] ?: categoryIconRes(share.name, customCategories),
                                    share.name,
                                    formatRupiah(share.amount),
                                    share.percentLabel,
                                    share.fraction,
                                    isSelected = index == selectedIndex,
                                    onClick = { selectedIndex = index }
                                )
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
                        tx.type == TransactionType.EXPENSE && if (tx.timestamp <= 0L) {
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
                            Text(formatRupiah(totalExpense), color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text(previousMonthLabel, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(formatRupiah(previousExpense), color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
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
                            (if (isUp) "Naik " else "Turun ") + "${formatRupiah(kotlin.math.abs(diff))} ($pctLabel)"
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
                            val color = categoryColor(tx.categoryName)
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
                                Text("-${formatRupiah(tx.amount)}", color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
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

private fun categoryColor(name: String): Color = when {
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
@Composable
private fun CategoryDonutChart(
    shares: List<CategoryShare>,
    selectedIndex: Int,
    centerTitle: String,
    centerAmount: String,
    centerCaption: String,
    modifier: Modifier = Modifier
) {
    val total = shares.sumOf { it.fraction.toDouble() }.toFloat().takeIf { it > 0f } ?: 1f
    Box(contentAlignment = Alignment.Center, modifier = modifier.size(168.dp)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 20.dp.toPx()
            val inset = strokeWidth / 2
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            val topLeft = Offset(inset, inset)
            val gap = if (shares.size > 1) 1.5f else 0f
            var start = -90f
            shares.forEachIndexed { index, share ->
                val sweep = share.fraction / total * 360f
                val base = categoryColor(share.name)
                drawArc(
                    color = if (index == selectedIndex) base else base.copy(alpha = 0.3f),
                    startAngle = start + gap / 2,
                    sweepAngle = (sweep - gap).coerceAtLeast(0.8f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth)
                )
                start += sweep
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            Text(
                centerTitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                centerAmount,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                centerCaption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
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
    val color = categoryColor(title)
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
