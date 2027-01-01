package com.example.walley.ui.screens.budget

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.walley.R
import com.example.walley.model.TransactionType
import com.example.walley.ui.components.BudgetLimitDialog
import com.example.walley.ui.screens.transactions.TransactionsViewModel
import com.example.walley.ui.components.AmountVisibilityButton
import com.example.walley.ui.components.shownRupiah
import com.example.walley.ui.theme.*
import com.example.walley.util.BudgetForecast
import com.example.walley.util.BudgetLevel
import com.example.walley.util.BudgetState
import com.example.walley.util.BudgetStatus
import com.example.walley.util.ExpenseEntry
import com.example.walley.util.ForecastOutlook
import com.example.walley.util.ForecastResult
import com.example.walley.util.NotificationPermissionHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class CategoryBudget(
    val categoryName: String,
    val spent: Double,
    val limit: Double,
    val state: BudgetState,
    val forecast: ForecastResult
)

fun formatPercentage(pct: Float): String {
    if (pct <= 0f) return "0%"
    val pctVal = pct * 100
    return if (pctVal > 0f && pctVal < 1f) "< 1%" else "${pctVal.toInt()}%"
}

private fun normalizeBudgetCategory(categoryName: String): String {
    val trimmed = categoryName.trim()
    return if (trimmed.equals("Makan & Minum", ignoreCase = true)) "Belanja" else trimmed
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetScreen(
    viewModel: TransactionsViewModel = viewModel(),
    onOpenHistory: () -> Unit = {}
) {
    val allTransactions by viewModel.transactionsState.collectAsState()

    // Waktu acuan proyeksi; dihitung ulang setiap kali data transaksi berubah.
    val nowMillis = remember(allTransactions) { System.currentTimeMillis() }

    // Anggaran bulanan: hanya transaksi bulan berjalan (pola filter sama dengan halaman Transaksi).
    val transactions = remember(allTransactions, nowMillis) {
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val targetYear = now.get(Calendar.YEAR)
        val targetMonth = now.get(Calendar.MONTH)
        allTransactions.filter { tx ->
            !tx.needsReview && if (tx.timestamp <= 0L) {
                true
            } else {
                val cal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
                cal.get(Calendar.YEAR) == targetYear && cal.get(Calendar.MONTH) == targetMonth
            }
        }
    }

    val expenses = remember(transactions) { transactions.filter { it.type == TransactionType.EXPENSE } }

    val expenseByCategory = remember(expenses) {
        expenses
            .groupBy { normalizeBudgetCategory(it.categoryName) }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
    }

    // Transaksi pertama pengguna (semua jenis): untuk pengguna baru, pola dihitung sejak tanggal itu.
    val firstDataMillis = remember(allTransactions) {
        allTransactions.filter { !it.needsReview }.map { it.timestamp }.filter { it > 0L }.minOrNull()
    }

    // Batas anggaran yang disimpan pengguna (sumber sama dengan Ringkasan, Transaksi, dan notifikasi).
    // Jika belum diatur, halaman menampilkan keadaan kosong; nilai bawaan hanya isian awal dialog.
    val budgetLimits by viewModel.budgetLimits.collectAsState()
    val hasMonthlyLimit = budgetLimits.isMonthlySet
    val totalLimit = budgetLimits.monthlyLimit ?: 0.0
    val totalSpent = remember(expenseByCategory) { expenseByCategory.values.sum() }
    val totalState = BudgetStatus.of(totalSpent, totalLimit)

    val totalForecast = remember(expenses, totalLimit, nowMillis, firstDataMillis) {
        BudgetForecast.compute(
            entries = expenses.map { ExpenseEntry(it.amount, it.timestamp) },
            limit = totalLimit,
            nowMillis = nowMillis,
            firstDataMillis = firstDataMillis
        )
    }

    val categoryBudgets = remember(expenses, budgetLimits, nowMillis, firstDataMillis) {
        val byCategory = expenses.groupBy { normalizeBudgetCategory(it.categoryName) }
        budgetLimits.configuredCategories().map { (name, limit) ->
            val list = byCategory[name].orEmpty()
            val spent = list.sumOf { it.amount }
            CategoryBudget(
                categoryName = name,
                spent = spent,
                limit = limit,
                state = BudgetStatus.of(spent, limit),
                // Proyeksi kategori memakai batas kategori itu sendiri sebagai acuan.
                forecast = BudgetForecast.compute(
                    entries = list.map { ExpenseEntry(it.amount, it.timestamp) },
                    limit = limit,
                    nowMillis = nowMillis,
                    firstDataMillis = firstDataMillis
                )
            )
        }
    }

    val monthLabel = remember(nowMillis) {
        SimpleDateFormat("MMMM yyyy", Locale("id", "ID")).format(nowMillis)
    }

    // Dialog Atur Batas Anggaran (komponen yang sama dengan halaman Ringkasan).
    var showBudgetDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Ditolak atau diizinkan: batas tetap tersimpan, notifikasi hanya dikirim jika diizinkan. */ }

    val listState = rememberLazyListState()
    val isScrolled by remember { derivedStateOf { listState.canScrollBackward } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text("Anggaran Bulanan", color = MaterialTheme.colorScheme.onBackground, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text(monthLabel, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp)
                        }
                    },
                    actions = {
                        // Setelah ada batas, kartu kosong hilang; tombol ini tetap memberi jalan untuk mengubahnya.
                        if (budgetLimits.hasAnyLimit) {
                            EditBudgetButton(onClick = { showBudgetDialog = true })
                            Spacer(modifier = Modifier.width(12.dp))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
                if (isScrolled) {
                    HorizontalDivider(color = WalleyCardBorder, thickness = 1.dp)
                }
            }
        }
    ) { paddingValues ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (hasMonthlyLimit) {
                // Sorotan utama: sisa anggaran bulan ini dan jatah aman hari ini.
                item { BudgetHeroCard(totalState, totalForecast) }

                // Insight perkiraan akhir bulan. Tidak ditampilkan jika anggaran sudah terlampaui (kartu utama
                // sudah menyampaikannya) atau data belum cukup (minimal 5 hari dan 3 transaksi): kartu
                // "Belum cukup data" tidak memberi informasi, jadi baru muncul setelah perkiraan bisa dihitung.
                if (totalForecast.outlook != ForecastOutlook.NO_LIMIT &&
                    totalForecast.outlook != ForecastOutlook.ALREADY_OVER &&
                    totalForecast.outlook != ForecastOutlook.INSUFFICIENT_DATA
                ) {
                    item { ForecastCard(totalForecast, nowMillis) }
                }
            } else {
                // Pengguna baru: belum ada batas bulanan, jadi tidak ada sisa atau jatah yang ditampilkan.
                item {
                    BudgetEmptyCard(
                        title = "Belum ada batas anggaran",
                        message = "Atur batas bulanan dan per kategori sekaligus supaya Walley bisa menghitung sisa anggaran dan jatah harianmu.",
                        onSetup = { showBudgetDialog = true }
                    )
                }
            }

            // Pintu masuk Riwayat Anggaran (grafik 6 bulan terakhir).
            item { HistoryEntryCard(onClick = onOpenHistory) }

            item {
                Text(
                    text = "Anggaran per kategori",
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (categoryBudgets.isEmpty()) {
                item {
                    BudgetEmptyCard(
                        title = "Belum ada batas per kategori",
                        // Batas bulanan juga belum ada: kartu di atas sudah punya tombol yang membuka dialog
                        // yang sama, jadi di sini cukup keterangan tanpa tombol kedua.
                        message = if (hasMonthlyLimit) {
                            "Atur batas untuk Transport, Belanja, dan Hiburan supaya pengeluaran tiap kategori terpantau."
                        } else {
                            "Batas Transport, Belanja, dan Hiburan diatur bersamaan lewat tombol Atur batas anggaran di atas."
                        },
                        onSetup = if (hasMonthlyLimit) ({ showBudgetDialog = true }) else null
                    )
                }
            } else {
                item { CategoryBudgetList(categoryBudgets) }
            }
        }
    }

    if (showBudgetDialog) {
        BudgetLimitDialog(
            monthlyLimit = budgetLimits.monthlyLimit,
            categoryLimits = budgetLimits.dialogCategories(),
            onDismiss = { showBudgetDialog = false },
            onSave = { monthly, categories ->
                viewModel.saveBudgetLimits(monthly, categories)
                showBudgetDialog = false
                if (NotificationPermissionHelper.needsPostNotificationPermission(context)) {
                    runCatching {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            },
            isFirstSetup = !budgetLimits.hasAnyLimit
        )
    }
}

/**
 * Kartu navy utama (gaya kartu header halaman Transaksi): sisa anggaran sebagai angka utama,
 * progress bar, ringkasan terpakai, dan jatah aman hari ini.
 */
@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun BudgetHeroCard(state: BudgetState, forecast: ForecastResult) {
    val isOver = state.level == BudgetLevel.OVER_LIMIT
    val onNavyMuted = Color.White.copy(alpha = 0.7f)
    val onNavyFaint = Color.White.copy(alpha = 0.55f)
    val navyLine = WalleyHeroTrack

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
            .background(WalleyHeroBrush, RoundedCornerShape(20.dp))
            .border(1.dp, WalleyHeroBorder, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            // Tombol mata di pojok kanan atas, sama seperti kartu Transaksi dan Ringkasan.
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isOver) "Kelebihan pengeluaran" else "Sisa anggaran",
                        color = onNavyMuted,
                        fontSize = 13.sp,
                        lineHeight = 17.sp
                    )
                    when (state.level) {
                        BudgetLevel.SAFE -> StatusPill("Aman", Color.White.copy(alpha = 0.08f), WalleyCyan)
                        BudgetLevel.NEAR_LIMIT -> StatusPill("Hampir habis", BadgeReviewBg, BadgeReviewText)
                        BudgetLevel.OVER_LIMIT -> StatusPill("Melebihi batas", BadgeReviewBg, ExpenseRed)
                    }
                }
                AmountVisibilityButton()
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Angka utama: ukuran sama dengan angka utama halaman Transaksi (34sp), mengecil otomatis
            // hanya jika tidak muat (layar sempit / font besar / nominal besar) agar tidak terpotong.
            BasicText(
                text = shownRupiah(if (isOver) state.overBy else state.remaining),
                style = LocalTextStyle.current.merge(
                    TextStyle(color = Color.White, fontWeight = FontWeight.Bold)
                ),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 34.sp, stepSize = 1.sp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            LinearProgressIndicator(
                progress = { state.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = levelColor(state.level),
                trackColor = navyLine,
                gapSize = 0.dp,
                drawStopIndicator = {}
            )

            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "${rupiahKept(state.spent)} terpakai dari ${rupiahKept(state.limit)}",
                    color = onNavyMuted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text(
                    text = "${state.usedPercent}%",
                    color = onNavyMuted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    softWrap = false
                )
            }

            // Jatah aman hari ini: pola baris "Total pemasukan" di kartu header Transaksi.
            if (forecast.outlook != ForecastOutlook.NO_LIMIT) {
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = navyLine)
                Spacer(modifier = Modifier.height(14.dp))

                val allowance = forecast.dailyAllowance
                if (allowance == null) {
                    Text(
                        "Tidak ada jatah harian tersisa bulan ini",
                        color = onNavyMuted,
                        fontSize = 13.sp,
                        lineHeight = 17.sp
                    )
                } else {
                    // Jatah hari ini sudah terlewati: angka utama pindah ke jatah mulai besok
                    // (sisa sekarang dibagi sisa hari setelah hari ini), supaya tidak menyesatkan.
                    val tomorrow = forecast.tomorrowAllowance
                    val title = if (tomorrow != null) "Jatah aman mulai besok" else "Jatah aman hari ini"
                    val subtitle = when {
                        tomorrow != null -> "per hari • ${forecast.daysLeft - 1} hari lagi"
                        forecast.daysLeft == 1 -> "hari terakhir bulan ini"
                        else -> "per hari • ${forecast.daysLeft} hari lagi"
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.padding(end = 12.dp)) {
                            Text(title, color = onNavyMuted, fontSize = 13.sp, lineHeight = 17.sp)
                            Text(
                                subtitle,
                                color = onNavyFaint,
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                        }
                        Text(
                            text = rupiahKept(tomorrow ?: allowance),
                            color = IncomeCyan,
                            fontSize = 18.sp,
                            lineHeight = 24.sp,
                            fontWeight = FontWeight.Bold,
                            softWrap = false
                        )
                    }

                    // Hanya setelah ada belanja hari ini, supaya tidak ada angka kembar dengan jatah.
                    val remainingToday = forecast.remainingToday
                    if (forecast.spentToday > 0.0 && remainingToday != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = buildAnnotatedString {
                                if (remainingToday >= 0.0) {
                                    append("Terpakai hari ini ${rupiahKept(forecast.spentToday)} • ")
                                    withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold)) {
                                        append("sisa$NBSP${rupiahKept(remainingToday)}")
                                    }
                                } else {
                                    // Jatah terlewati: pola "X dari Y" seperti baris "terpakai dari" di atas,
                                    // supaya angka jatah tidak terbaca sebagai besar kelebihannya.
                                    append("Terpakai hari ini ")
                                    withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold)) {
                                        append(rupiahKept(forecast.spentToday))
                                    }
                                    append(" dari jatah ")
                                    withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold)) {
                                        append(rupiahKept(allowance))
                                    }
                                }
                            },
                            color = onNavyMuted,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
        }
    }
}

/**
 * Insight "Perkiraan akhir bulan" bergaya item daftar Walley: tile ikon, label, nominal, satu kalimat
 * berwarna sesuai kondisi. Hanya tampilan; semua angka berasal dari [ForecastResult].
 */
@Composable
internal fun ForecastCard(forecast: ForecastResult, nowMillis: Long) {
    if (forecast.outlook == ForecastOutlook.NO_LIMIT || forecast.outlook == ForecastOutlook.ALREADY_OVER) return

    val (tileBg, tileFg) = when (forecast.outlook) {
        ForecastOutlook.PROJECTED_OVER, ForecastOutlook.TIGHT -> BadgeReviewBg to BadgeReviewText
        ForecastOutlook.ON_TRACK -> IconTileCyan to WalleyCyan
        else -> BadgeManualBg to TextDarkMuted
    }
    val projected = forecast.projected

    WalleyBorderCard {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(R.drawable.ic_calendar, "Perkiraan akhir bulan", tileBg, tileFg)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Perkiraan akhir bulan", color = TextDarkMuted, fontSize = 12.sp, lineHeight = 16.sp)
                Spacer(modifier = Modifier.height(2.dp))
                if (projected == null) {
                    Text("Belum cukup data", color = TextDarkSecondary, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        "Muncul setelah ${BudgetForecast.MIN_TRACKED_DAYS} hari pencatatan",
                        color = TextDarkMuted,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                } else {
                    Text(
                        text = "±$NBSP${rupiahKept(BudgetForecast.roundForDisplay(projected))}",
                        color = TextDarkPrimary,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    val (message, color) = when (forecast.outlook) {
                        ForecastOutlook.PROJECTED_OVER ->
                            "Lebih ${rupiahKept(BudgetForecast.roundForDisplay(projected - forecast.limit))} dari batas" to BadgeReviewText
                        ForecastOutlook.TIGHT -> "Mendekati batas ${rupiahKept(forecast.limit)}" to BadgeReviewText
                        else -> "Masih dalam batas ${rupiahKept(forecast.limit)}" to TextDarkSecondary
                    }
                    Text(message, color = color, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)

                    Spacer(modifier = Modifier.height(6.dp))
                    val note = buildString {
                        append("Dari rata-rata pengeluaran sejak ${startDateLabel(nowMillis, forecast.startDay)}.")
                        if (forecast.oneOffCount > 0) {
                            append(" Transaksi besar ${rupiahKept(forecast.oneOffTotal)} dihitung sekali.")
                        }
                    }
                    Text(note, color = TextDarkMuted, fontSize = 11.sp, lineHeight = 15.sp)
                }
            }
        }
    }
}

/** Semua kategori dalam satu kartu, dipisah garis tipis (gaya daftar Ringkasan/Transaksi). */
@Composable
internal fun CategoryBudgetList(items: List<CategoryBudget>) {
    WalleyBorderCard {
        Column {
            items.forEachIndexed { index, item ->
                if (index > 0) {
                    HorizontalDivider(color = WalleyCardBorder, modifier = Modifier.padding(horizontal = 16.dp))
                }
                CategoryBudgetRow(item)
            }
        }
    }
}

/** Satu baris kategori: ikon, nama + sisa/lebih, "Rp X dari Rp Y" + status, progress bar. */
@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun CategoryBudgetRow(item: CategoryBudget) {
    val state = item.state
    val isOver = state.level == BudgetLevel.OVER_LIMIT

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconTile(categoryIconFor(item.categoryName), item.categoryName, IconTileCyan, IconTileTint)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            // Nama dan nominal utama sejajar; jika tidak muat, nominal turun utuh (sudah berlabel).
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    item.categoryName,
                    color = TextDarkPrimary,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = if (isOver) ExpenseRed else TextDarkMuted, fontSize = 12.sp)) {
                            append(if (isOver) "Lebih " else "Sisa ")
                        }
                        withStyle(
                            SpanStyle(
                                color = if (isOver) ExpenseRed else TextDarkPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        ) {
                            append(rupiahKept(if (isOver) state.overBy else state.remaining))
                        }
                    },
                    lineHeight = 20.sp,
                    softWrap = false
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${rupiahKept(item.spent)} dari ${rupiahKept(item.limit)}",
                    color = TextDarkMuted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(end = 8.dp)
                )
                // Sisi kanan: peringatan (jika hampir habis) lalu persentase terpakai, sama seperti kartu atas.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (state.level == BudgetLevel.NEAR_LIMIT) {
                        // Pola peringatan halaman Ringkasan: ikon segitiga amber + teks.
                        Icon(
                            painter = painterResource(R.drawable.ic_alert_triangle),
                            contentDescription = "Peringatan batas anggaran",
                            tint = BadgeReviewText,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            "Hampir habis",
                            color = BadgeReviewText,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            softWrap = false
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        "${state.usedPercent}%",
                        color = if (isOver) ExpenseRed else TextDarkMuted,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        softWrap = false
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LinearProgressIndicator(
                progress = { state.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = levelColor(state.level),
                trackColor = WalleyCardBorder,
                gapSize = 0.dp,
                drawStopIndicator = {}
            )

            // Hanya muncul jika kategori belum melebihi tetapi diperkirakan akan melebihi batasnya.
            if (item.forecast.outlook == ForecastOutlook.PROJECTED_OVER) {
                Spacer(modifier = Modifier.height(8.dp))
                val allowance = item.forecast.dailyAllowance
                Text(
                    text = if (allowance != null) {
                        "Diperkirakan lewat batas • jatah ${rupiahKept(allowance)}/hari"
                    } else {
                        "Diperkirakan lewat batas"
                    },
                    color = BadgeReviewText,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

/** Kartu putih bergaris tepi, sama dengan kartu daftar di Ringkasan/Transaksi. */
@Composable
private fun WalleyBorderCard(content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = WalleyCardWhite),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, WalleyCardBorder, RoundedCornerShape(16.dp))
    ) {
        content()
    }
}

/** Keadaan kosong saat batas anggaran belum diatur, dengan tombol yang membuka dialog. */
@Composable
private fun BudgetEmptyCard(title: String, message: String, onSetup: (() -> Unit)?) {
    WalleyBorderCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile(R.drawable.ic_settings, title, IconTileCyan, IconTileTint)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, color = TextDarkPrimary, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(message, color = TextDarkSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
            // Tanpa onSetup: kartu hanya keterangan (tombolnya ada di kartu lain).
            if (onSetup == null) return@Column
            Spacer(modifier = Modifier.height(14.dp))
            // Tombol kapsul cyan lembut, sama dengan tombol "Atur batas anggaran" di Ringkasan.
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SoftButtonBg)
                    .border(1.dp, SoftButtonBorder, RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button, onClick = onSetup)
                    .padding(vertical = 12.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_settings),
                    contentDescription = null,
                    tint = SoftButtonIcon,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Atur batas anggaran", color = TextDarkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Tombol kapsul cyan lembut di kanan atas untuk mengubah batas yang sudah diatur. */
@Composable
private fun EditBudgetButton(onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(SoftButtonBg)
            .border(1.dp, SoftButtonBorder, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClickLabel = "Ubah batas anggaran", onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_settings),
            contentDescription = null,
            tint = SoftButtonIcon,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text("Ubah batas", color = TextDarkPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

/** Tile ikon 40dp (gaya ikon transaksi di halaman Transaksi). */
@Composable
private fun IconTile(@DrawableRes icon: Int, description: String, background: Color, tint: Color) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .background(background, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun StatusPill(label: String, background: Color, foreground: Color) {
    Box(
        modifier = Modifier
            .background(background, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(label, color = foreground, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}

/** Cyan = aman, amber = hampir habis, merah = sudah melebihi. */
@Composable
@androidx.compose.runtime.ReadOnlyComposable
private fun levelColor(level: BudgetLevel): Color = when (level) {
    BudgetLevel.SAFE -> WalleyCyan
    BudgetLevel.NEAR_LIMIT -> BadgeReviewText
    BudgetLevel.OVER_LIMIT -> ExpenseRed
}

/** Ikon kategori yang sama dengan halaman Ringkasan. */
@DrawableRes
private fun categoryIconFor(categoryName: String): Int = when (categoryName) {
    "Makan & Minum" -> R.drawable.ic_soup
    "Transport" -> R.drawable.ic_car_front
    "Belanja" -> R.drawable.ic_handbag
    "Hiburan" -> R.drawable.ic_gamepad
    else -> R.drawable.ic_more_horizontal
}


/** Contoh: "1 Des". */
private fun startDateLabel(nowMillis: Long, day: Int): String {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMillis; set(Calendar.DAY_OF_MONTH, day) }
    return SimpleDateFormat("d MMM", Locale("id", "ID")).format(cal.time).replace(" ", NBSP)
}

@Preview(showBackground = true)
@Composable
fun BudgetScreenPreview() {
    WalleyTheme {
        BudgetScreen()
    }
}

/** "Rp" tidak boleh terpisah dari angkanya saat teks turun baris. */
private fun String.keepRupiahTogether(): String = replace("Rp ", "Rp$NBSP")

@Composable
private fun rupiahKept(value: Double): String = shownRupiah(value).keepRupiahTogether()

/** Spasi tak-terputus: menjaga "Rp" dan angkanya tetap satu baris. */
private val NBSP: String = Char(160).toString()

/** Kartu pintu masuk halaman Riwayat Anggaran. */
@Composable
private fun HistoryEntryCard(onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(WalleyCardWhite)
            .border(1.dp, WalleyCardBorder, RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClickLabel = "Buka riwayat anggaran", onClick = onClick)
            .padding(16.dp)
    ) {
        IconTile(R.drawable.ic_chart_column, "Riwayat anggaran", IconTileCyan, IconTileTint)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("Riwayat anggaran", color = TextDarkPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text("Bandingkan pengeluaran 6 bulan terakhir", color = TextDarkSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = TextDarkMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}
