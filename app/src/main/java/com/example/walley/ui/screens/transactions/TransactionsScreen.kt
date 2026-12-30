package com.example.walley.ui.screens.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.walley.ui.components.categoryIconRes
import com.example.walley.model.CustomCategory
import com.example.walley.model.CustomCategoryRules
import com.example.walley.ui.components.TransactionSearchBar
import com.example.walley.ui.components.WalleyIcons
import com.example.walley.ui.components.rememberListenerHealth
import com.example.walley.ui.theme.*
import com.example.walley.util.ListenerHealth
import com.example.walley.util.NotificationPermissionHelper
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

fun formatRupiah(amount: Double): String {
    val formatter = NumberFormat.getCurrencyInstance(Locale("id", "ID"))
    return formatter.format(amount).replace(",00", "").replace("Rp", "Rp ")
}

/** Peringatan saat izin aktif tetapi pembaca notifikasi tidak tersambung. */
@Composable
private fun ListenerDisconnectedBanner(onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_alert_triangle),
                contentDescription = "Peringatan",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Pencatatan otomatis terputus",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Ketuk untuk menyambungkan lagi",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }
            Icon(
                imageVector = WalleyIcons.ChevronRight,
                contentDescription = "Buka pengaturan",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionsScreen(
    viewModel: TransactionsViewModel = viewModel(),
    skipInitialPermissionDialog: Boolean = false,
    onNavigateToAddTransaction: () -> Unit,
    onNavigateToReviewTransaction: (String) -> Unit,
    onNavigateToAppSources: () -> Unit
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

    val listenerHealth = rememberListenerHealth()
    val transactions by viewModel.transactionsState.collectAsState()
    val savedCategoryBudgets by viewModel.categoryBudgetsState.collectAsState()

    var monthOffset by remember { mutableIntStateOf(0) }

    val listState = rememberLazyListState()

    // Ganti bulan: daftar kembali ke paling atas.

    LaunchedEffect(monthOffset) { listState.scrollToItem(0) }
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
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Header Section Card
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                    .background(WalleyHeroBrush, RoundedCornerShape(20.dp))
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
                            trackColor = WalleyHeroTrack,
                            gapSize = 0.dp,
                            drawStopIndicator = {}
                        )
                    }
                }
            }

            if (listenerHealth == ListenerHealth.DISCONNECTED) {
                ListenerDisconnectedBanner(onClick = onNavigateToAppSources)
                Spacer(modifier = Modifier.height(8.dp))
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

            // Daftar transaksi: satu daftar menyambung, dikelompokkan per hari.
            // Judul hari menempel di atas saat di-scroll; antar transaksi dipisah garis tipis.
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                if (groupedTransactions.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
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

                groupedTransactions.entries.forEachIndexed { groupIndex, (dayGroup, txList) ->
                    stickyHeader(key = "header-$dayGroup") {
                        DayHeader(
                            dayGroup = dayGroup,
                            transactions = txList,
                            showTopLine = groupIndex > 0
                        )
                    }
                    itemsIndexed(txList, key = { _, tx -> tx.id }) { index, tx ->
                        TransactionItemRow(
                            transaction = tx,
                            customCategories = customCategories,
                            onClick = { onNavigateToReviewTransaction(tx.id) }
                        )
                        if (index < txList.size - 1) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                thickness = 1.dp,
                                modifier = Modifier.padding(start = 70.dp, end = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Judul hari ("Hari ini", "Kemarin", "Rab, 16 Des 2026") beserta total bersih hari itu. */
@Composable
private fun DayHeader(dayGroup: String, transactions: List<Transaction>, showTopLine: Boolean) {
    val daySubtotal = transactions.sumOf {
        if (it.type == TransactionType.INCOME) it.amount else -it.amount
    }
    val subtotalText = when {
        daySubtotal > 0 -> "+${formatRupiah(daySubtotal)}"
        daySubtotal < 0 -> "-${formatRupiah(-daySubtotal)}"
        else -> formatRupiah(0.0)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (showTopLine) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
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
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            // Ikon kategori (sama dengan ikon di pemilih kategori)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(IconTileCyan)
            ) {
                Icon(
                    painter = painterResource(categoryIconRes(transaction.categoryName, customCategories)),
                    contentDescription = null,
                    tint = IconTileTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = transaction.merchant,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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
                        // Label hanya untuk transaksi otomatis; transaksi manual tidak diberi label.
                        if (transaction.isAutoParsed) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .background(BadgeAutoBg, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("otomatis", color = BadgeAutoText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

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
