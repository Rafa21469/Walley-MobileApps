package com.example.walley.ui.screens.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walley.R
import com.example.walley.model.Transaction
import com.example.walley.model.TransactionType
import com.example.walley.ui.components.MAX_MONTH_OFFSET
import com.example.walley.ui.components.MonthSwitcher
import com.example.walley.ui.components.ActiveFilterChips
import com.example.walley.ui.components.NotificationPermissionDialog
import com.example.walley.ui.components.TransactionFilterSheet
import com.example.walley.ui.components.customCategoryIconRes
import com.example.walley.model.CustomCategory
import com.example.walley.model.CustomCategoryRules
import com.example.walley.ui.components.TransactionSearchBar
import com.example.walley.ui.components.WalleyIcons
import com.example.walley.ui.theme.*
import com.example.walley.util.NotificationPermissionHelper
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

fun formatRupiah(amount: Double): String {
    val formatter = NumberFormat.getCurrencyInstance(Locale("id", "ID"))
    return formatter.format(amount).replace(",00", "").replace("Rp", "Rp ")
}

@Composable
fun TransactionsScreen(
    viewModel: TransactionsViewModel = viewModel(),
    skipInitialPermissionDialog: Boolean = false,
    onNavigateToAddTransaction: () -> Unit,
    onNavigateToReviewTransaction: (String) -> Unit,
    onNavigateToAppSources: () -> Unit,
    onOpenDrawer: () -> Unit = {}
) {
    val context = LocalContext.current
    var showPermissionDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!skipInitialPermissionDialog && !NotificationPermissionHelper.isNotificationAccessGranted(context)) {
            showPermissionDialog = true
        }
    }

    if (showPermissionDialog) {
        NotificationPermissionDialog(onDismiss = { showPermissionDialog = false })
    }

    val transactions by viewModel.transactionsState.collectAsState()
    val savedCategoryBudgets by viewModel.categoryBudgetsState.collectAsState()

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

    val totalExpense = remember(filteredTransactions) {
        filteredTransactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
    }
    val totalIncome = remember(filteredTransactions) {
        filteredTransactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
    }
    // Batas anggaran bulanan yang disimpan pengguna; 0 berarti belum diatur (baris sisa disembunyikan).
    val budgetLimits by viewModel.budgetLimits.collectAsState()
    val monthlyBudget = budgetLimits.monthlyLimit ?: 0.0
    val remainingBudget = (monthlyBudget - totalExpense).coerceAtLeast(0.0)

    val needsReviewCount = remember(filteredTransactions) {
        filteredTransactions.count { it.needsReview }
    }

    // Pencarian & filter: hanya memengaruhi daftar; header tetap menghitung seluruh bulan.
    val transactionFilter by viewModel.transactionFilter.collectAsState()
    val customCategories by viewModel.customCategories.collectAsState()
    var showFilterSheet by remember { mutableStateOf(false) }
    val visibleTransactions = remember(filteredTransactions, transactionFilter) {
        transactionFilter.apply(filteredTransactions)
    }

    val groupedTransactions = remember(visibleTransactions) { visibleTransactions.groupBy { it.dayGroup } }

    if (showFilterSheet) {
        TransactionFilterSheet(
            filter = transactionFilter,
            onFilterChange = viewModel::updateTransactionFilter,
            onReset = viewModel::resetTransactionFilter,
            onDismiss = { showFilterSheet = false },
            categories = CustomCategoryRules.allCategories(customCategories)
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNavigateToAddTransaction,
                containerColor = WalleyLimeYellow,
                contentColor = Color.Black,
                shape = CircleShape,
                modifier = Modifier.size(56.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_plus),
                    contentDescription = "Tambah Transaksi",
                    tint = InkFixed,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Header Section Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onOpenDrawer) {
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
                            iconSize = 22.dp,
                            fontSize = 16.sp,
                            iconPadding = 2.dp
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Total pengeluaran",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 13.sp
                    )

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
                        Text(
                            text = "Total pemasukan",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 13.sp
                        )
                        Text(
                            text = "+${formatRupiah(totalIncome)}",
                            color = IncomeCyan,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (monthlyBudget <= 0.0) {
                        // Belum ada batas bulanan yang disimpan: jangan tampilkan sisa atau progress bar.
                        Text(
                            text = "Batas anggaran belum diatur",
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 13.sp
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "dari anggaran ${formatRupiah(monthlyBudget)}",
                                color = Color.White.copy(alpha = 0.88f),
                                fontSize = 13.sp
                            )
                            Text(
                                text = "Sisa ${formatRupiah(remainingBudget)}",
                                color = Color.White.copy(alpha = 0.88f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        LinearProgressIndicator(
                            progress = { if (monthlyBudget > 0) (totalExpense / monthlyBudget).toFloat().coerceIn(0f, 1f) else 0f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = WalleyCyan,
                            trackColor = Color(0xFF1E2D42),
                            gapSize = 0.dp,
                            drawStopIndicator = {}
                        )
                    }
                }
            }

            // Banner "transaksi perlu ditinjau"
            if (needsReviewCount > 0) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        .clickable {
                            val reviewTx = filteredTransactions.firstOrNull { it.needsReview }
                            reviewTx?.let { onNavigateToReviewTransaction(it.id) }
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(Color(0xFFD4E157), CircleShape)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "$needsReviewCount transaksi perlu ditinjau",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Icon(
                            imageVector = WalleyIcons.ChevronRight,
                            contentDescription = "Tinjau transaksi",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Pencarian & filter
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                TransactionSearchBar(
                    query = transactionFilter.query,
                    onQueryChange = { viewModel.updateTransactionFilter(transactionFilter.copy(query = it)) },
                    activeFilterCount = transactionFilter.activeFilterCount,
                    onOpenFilter = { showFilterSheet = true }
                )
                ActiveFilterChips(
                    filter = transactionFilter,
                    onFilterChange = viewModel::updateTransactionFilter,
                    onClearAll = viewModel::resetTransactionFilter,
                    modifier = Modifier.padding(top = 8.dp)
                )
                if (transactionFilter.isActive) {
                    val matchNet = visibleTransactions.sumOf {
                        if (it.type == TransactionType.INCOME) it.amount else -it.amount
                    }
                    val matchTotalText = when {
                        matchNet > 0 -> "+${formatRupiah(matchNet)}"
                        matchNet < 0 -> "-${formatRupiah(-matchNet)}"
                        else -> formatRupiah(0.0)
                    }
                    Text(
                        text = "${visibleTransactions.size} transaksi cocok, total $matchTotalText",
                        color = TextDarkSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            // Grouped Transaction List
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (groupedTransactions.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (filteredTransactions.isNotEmpty() && transactionFilter.isActive) {
                                    Text(
                                        text = "Tidak ada transaksi yang cocok",
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Coba kata kunci lain atau ubah filter.",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 13.sp
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    OutlinedButton(
                                        onClick = viewModel::resetTransactionFilter,
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Reset filter", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    Text(
                                        text = "Belum ada transaksi",
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Catat transaksi manual dengan tombol + atau tunggu notifikasi e-wallet/m-banking masuk.",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }

                groupedTransactions.forEach { (dayGroup, txList) ->
                    item {
                        val daySubtotal = txList.sumOf {
                            if (it.type == TransactionType.INCOME) it.amount else -it.amount
                        }
                        val subtotalText = when {
                            daySubtotal > 0 -> "+${formatRupiah(daySubtotal)}"
                            daySubtotal < 0 -> "-${formatRupiah(-daySubtotal)}"
                            else -> formatRupiah(0.0)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = dayGroup,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = subtotalText,
                                color = if (daySubtotal > 0) IncomeCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp,
                                fontWeight = if (daySubtotal > 0) FontWeight.SemiBold else FontWeight.Normal
                            )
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
                            Column(modifier = Modifier.fillMaxWidth()) {
                                txList.forEachIndexed { index, tx ->
                                    TransactionItemRow(
                                        transaction = tx,
                                        customCategories = customCategories,
                                        onClick = {
                                            onNavigateToReviewTransaction(tx.id)
                                        }
                                    )
                                    if (index < txList.size - 1) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
                                    }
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
}

@Composable
fun TransactionItemRow(
    transaction: Transaction,
    customCategories: List<CustomCategory> = emptyList(),
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            // Icon Container
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = IconTileCyan,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val customCategory = customCategories.firstOrNull { it.name.equals(transaction.categoryName, ignoreCase = true) }
                    if (customCategory != null) {
                        Icon(
                            painter = painterResource(customCategoryIconRes(customCategory.iconKey)),
                            contentDescription = null,
                            tint = WalleyCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        val iconVector = when {
                            transaction.merchant.contains("QRIS", ignoreCase = true) -> WalleyIcons.QrCode
                            transaction.categoryName.contains("Makan", ignoreCase = true) -> WalleyIcons.Food
                            transaction.categoryName.contains("Transport", ignoreCase = true) -> WalleyIcons.Transport
                            else -> WalleyIcons.Shopping
                        }
                        Icon(iconVector, contentDescription = null, tint = WalleyCyan, modifier = Modifier.size(20.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Text(
                    text = transaction.merchant,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (transaction.needsReview) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(Color(0xFFD4E157), CircleShape)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Perlu ditinjau", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    } else {
                        Text(transaction.categoryName, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        Spacer(modifier = Modifier.width(8.dp))
                        if (transaction.isAutoParsed) {
                            Box(
                                modifier = Modifier
                                    .background(BadgeAutoBg, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("otomatis", color = BadgeAutoText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("manual", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            val amountColor = if (transaction.type == TransactionType.INCOME) IncomeCyan else MaterialTheme.colorScheme.onSurface
            val amountPrefix = if (transaction.type == TransactionType.INCOME) "+Rp " else "-Rp "
            Text(
                text = "$amountPrefix${formatRupiah(transaction.amount).replace("Rp ", "")}",
                color = amountColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = transaction.dateFormatted,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun TransactionsScreenPreview() {
    WalleyTheme {
        TransactionsScreen(
            onNavigateToAddTransaction = {},
            onNavigateToReviewTransaction = {},
            onNavigateToAppSources = {}
        )
    }
}
