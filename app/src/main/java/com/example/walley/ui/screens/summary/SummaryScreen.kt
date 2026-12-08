package com.example.walley.ui.screens.summary

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.example.walley.util.NotificationPermissionHelper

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walley.R
import com.example.walley.model.TransactionType
import com.example.walley.ui.components.BudgetLimitDialog
import com.example.walley.util.CategoryBreakdown
import com.example.walley.ui.components.WalleyIcons
import com.example.walley.ui.screens.budget.formatPercentage
import com.example.walley.ui.screens.transactions.TransactionsViewModel
import com.example.walley.ui.screens.transactions.formatRupiah
import com.example.walley.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
private fun getCategoryIconRes(categoryName: String): Int {
    return when {
        categoryName.contains("Makan", ignoreCase = true) || categoryName.contains("Minum", ignoreCase = true) -> R.drawable.ic_soup
        categoryName.contains("Transport", ignoreCase = true) -> R.drawable.ic_car_front
        categoryName.contains("Belanja", ignoreCase = true) -> R.drawable.ic_handbag
        categoryName.contains("Hiburan", ignoreCase = true) -> R.drawable.ic_gamepad
        else -> R.drawable.ic_more_horizontal
    }
}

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
    val categoryShares = remember(expenseByCategory) { CategoryBreakdown.build(expenseByCategory) }
    val totalIncome = remember(filteredTransactions) {
        filteredTransactions
            .filter { it.type == TransactionType.INCOME }
            .sumOf { it.amount }
    }
    val netBalance = totalIncome - totalExpense

    // Batas anggaran: nilai yang diatur pengguna, atau nilai bawaan bersama (BudgetDefaults) jika belum diatur.
    val budgetLimits by viewModel.budgetLimits.collectAsState()
    var showBudgetDialog by remember { mutableStateOf(false) }
    val monthlyBudget = budgetLimits.effectiveMonthly()
    val catLimits = remember(budgetLimits) { budgetLimits.effectiveCategories() }
    val totalBudgetPct = if (monthlyBudget > 0) (totalExpense / monthlyBudget).toFloat() else 0f

    // Izin notifikasi (Android 13+) diminta saat batas disimpan. Hasilnya tidak memengaruhi penyimpanan.
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Ditolak atau diizinkan: batas tetap tersimpan, notifikasi hanya dikirim jika diizinkan. */ }

    if (showBudgetDialog) {
        BudgetLimitDialog(
            monthlyLimit = monthlyBudget,
            categoryLimits = catLimits,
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

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = WalleyIcons.ChevronLeft,
                                    contentDescription = "Bulan sebelumnya",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable { monthOffset -= 1 }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = selectedMonthLabel,
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = WalleyIcons.ChevronRight,
                                    contentDescription = "Bulan berikutnya",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clickable { monthOffset += 1 }
                                )
                            }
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
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (totalExpense == 0.0) {
                            Text("Belum ada transaksi pengeluaran bulan ini.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        } else {
                            // Urut terbesar, persen Largest Remainder (total 100%), porsi kecil "<1%".
                            val iconByCategory = categoryList.toMap()
                            categoryShares.forEach { share ->
                                CategoryProgressRow(
                                    iconByCategory[share.name] ?: getCategoryIconRes(share.name),
                                    share.name,
                                    formatRupiah(share.amount),
                                    share.percentLabel,
                                    share.fraction
                                )
                            }
                        }
                    }
                }
            }

            // Section "Batas anggaran"
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Batas anggaran", color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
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
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        val budgetExpenseByCategory = remember(expenseByCategory) {
                            expenseByCategory.entries
                                .groupBy { (cat, _) ->
                                    if (cat.trim().equals("Makan & Minum", ignoreCase = true)) "Belanja" else cat.trim()
                                }
                                .mapValues { (_, entries) -> entries.sumOf { it.value } }
                        }
                        catLimits.forEachIndexed { index, (catName, limit) ->
                            val spent = budgetExpenseByCategory[catName] ?: 0.0
                            val pct = if (limit > 0) (spent / limit).toFloat() else 0f
                            val isWarning = pct >= 0.8f
                            val statusStr = when {
                                pct >= 1f -> "${(pct * 100).toInt()}% • Melebihi batas"
                                isWarning -> "${(pct * 100).toInt()}% • Hampir habis"
                                else -> "Sisa ${formatRupiah(limit - spent)}"
                            }

                            BudgetLimitRow(catName, formatRupiah(spent), formatRupiah(limit), statusStr, isWarning, pct.coerceIn(0f, 1f))
                            if (index < catLimits.size - 1) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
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

@Composable
fun CategoryProgressRow(
    iconResId: Int?,
    title: String,
    amountStr: String,
    pctStr: String,
    progress: Float
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(iconResId ?: R.drawable.ic_more_horizontal),
                    contentDescription = title,
                    modifier = Modifier.size(16.dp),
                    tint = WalleyCyan
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(amountStr, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(12.dp))
                Text(pctStr, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = WalleyCyan,
            trackColor = Color(0xFFE2E8F0)
        )
    }
}

@Composable
fun BudgetLimitRow(
    title: String,
    spentStr: String,
    limitStr: String,
    statusStr: String,
    isWarning: Boolean,
    progress: Float
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isWarning) {
                    Icon(
                        painter = painterResource(R.drawable.ic_alert_triangle),
                        contentDescription = "Peringatan batas anggaran",
                        tint = BadgeReviewText,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    statusStr,
                    color = if (isWarning) ExpenseRed else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = if (isWarning) FontWeight.Bold else FontWeight.Normal
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "$spentStr dari $limitStr",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = if (isWarning) ExpenseRed else WalleyCyan,
            trackColor = Color(0xFFE2E8F0)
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
