package com.example.walley.ui.screens.export

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.walley.R
import com.example.walley.data.export.ExportFileWriter
import com.example.walley.model.BudgetHistoryRules
import com.example.walley.model.TransactionType
import com.example.walley.ui.components.SlidingSegmentedControl
import com.example.walley.ui.components.MAX_MONTH_OFFSET
import com.example.walley.ui.components.MonthSwitcher
import com.example.walley.ui.components.monthSwipe
import com.example.walley.ui.components.TransactionCalendarSheet
import com.example.walley.ui.components.WalleyIcons
import com.example.walley.ui.screens.transactions.TransactionsViewModel
import com.example.walley.ui.screens.transactions.formatRupiah
import com.example.walley.ui.theme.IconTileCyan
import com.example.walley.ui.theme.IconTileTint
import com.example.walley.ui.theme.OnSelectedFill
import com.example.walley.ui.theme.SelectedFill
import com.example.walley.ui.theme.TextDarkMuted
import com.example.walley.ui.theme.TextDarkPrimary
import com.example.walley.ui.theme.TextDarkSecondary
import com.example.walley.ui.theme.WalleyCardBorder
import com.example.walley.ui.theme.WalleyCardWhite
import com.example.walley.ui.theme.WalleyHeroBorder
import com.example.walley.ui.theme.WalleyHeroBrush
import com.example.walley.util.ExportPeriod
import com.example.walley.util.ExportRow
import com.example.walley.util.TransactionExport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

private enum class ExportFormat { CSV, PDF }

/**
 * Ekspor transaksi ke CSV (untuk Excel/Google Sheets) atau PDF (laporan siap bagi/cetak).
 * File disimpan lewat jendela "Simpan ke..." Android, jadi tidak perlu izin penyimpanan.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(
    viewModel: TransactionsViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    val transactions by viewModel.transactionsState.collectAsState()
    val budgetLimits by viewModel.budgetLimits.collectAsState()

    var allData by rememberSaveable { mutableStateOf(false) }
    var monthOffset by rememberSaveable { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var showCalendar by remember { mutableStateOf(false) }

    if (showCalendar) {
        TransactionCalendarSheet(
            transactions = transactions,
            monthOffset = monthOffset,
            onPickMonth = { offset ->
                monthOffset = offset
                showCalendar = false
            },
            onDismiss = { showCalendar = false }
        )
    }

    val period: ExportPeriod = remember(allData, monthOffset) {
        if (allData) {
            ExportPeriod.All
        } else {
            val cal = Calendar.getInstance().apply { add(Calendar.MONTH, monthOffset) }
            ExportPeriod.Month(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
        }
    }

    val allRows = remember(transactions) {
        transactions.map {
            ExportRow(
                timestamp = it.timestamp,
                isIncome = it.type == TransactionType.INCOME,
                categoryName = it.categoryName,
                merchant = it.merchant,
                amount = it.amount,
                isAutoParsed = it.isAutoParsed,
                sourceAppName = it.sourceAppName,
                note = it.note
            )
        }
    }
    val rows = remember(allRows, period) { TransactionExport.filter(allRows, period) }
    val summary = remember(rows) { TransactionExport.summarize(rows) }

    fun runExport(uri: Uri?, format: ExportFormat) {
        if (uri == null) return
        busy = true
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    when (format) {
                        ExportFormat.CSV -> ExportFileWriter.writeCsv(context, uri, TransactionExport.toCsv(rows))
                        ExportFormat.PDF -> {
                            val limit = (period as? ExportPeriod.Month)?.let {
                                BudgetHistoryRules.limitForMonth(
                                    TransactionExport.monthKey(it),
                                    budgetLimits.monthlyHistory,
                                    budgetLimits.monthlyLimit
                                )
                            }
                            ExportFileWriter.writePdf(context, uri, period, rows, summary, limit, System.currentTimeMillis())
                        }
                    }
                }
            }
            busy = false
            snackbar.showSnackbar(
                if (result.isSuccess) "File ${format.name} berhasil disimpan"
                else "Gagal menyimpan file. Coba pilih lokasi lain."
            )
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) {
        runExport(it, ExportFormat.CSV)
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) {
        runExport(it, ExportFormat.PDF)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Ekspor Data", color = MaterialTheme.colorScheme.onBackground, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("Simpan transaksi ke CSV atau PDF", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp)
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
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Pilih periode
            SectionLabel("Periode")
            SlidingSegmentedControl(
                options = listOf("Per bulan", "Semua data"),
                selectedIndex = if (allData) 1 else 0,
                onSelect = { allData = it == 1 },
                itemHeight = 40.dp,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                unselectedTextColor = TextDarkSecondary,
                innerRadius = 9.dp
            )

            // Kartu ringkasan periode
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(WalleyHeroBrush)
                    .border(1.dp, WalleyHeroBorder, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .monthSwipe(
                            monthOffset = monthOffset,
                            onMonthOffsetChange = { monthOffset = it.coerceAtMost(MAX_MONTH_OFFSET) },
                            enabled = !allData
                        )
                        .padding(20.dp)
                ) {
                    if (allData) {
                        Text("Semua data", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    } else {
                        MonthSwitcher(
                            label = TransactionExport.periodLabel(period),
                            monthOffset = monthOffset,
                            onMonthOffsetChange = { monthOffset = it.coerceAtMost(MAX_MONTH_OFFSET) },
                            iconSize = 28.dp,
                            fontSize = 15.sp,
                            iconPadding = 4.dp,
                            onLabelClick = { showCalendar = true }
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("${summary.transactionCount} transaksi akan diekspor", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        SummaryStat("Pengeluaran", formatRupiah(summary.totalExpense), Color.White, Modifier.weight(1f))
                        SummaryStat("Pemasukan", formatRupiah(summary.totalIncome), Color(0xFF22D3EE), Modifier.weight(1f))
                    }
                }
            }

            // Pilih format
            SectionLabel("Format")
            val enabled = rows.isNotEmpty() && !busy
            FormatCard(
                icon = R.drawable.ic_file_spreadsheet,
                title = "CSV",
                description = "Tabel transaksi untuk dibuka di Excel atau Google Sheets.",
                enabled = enabled
            ) { csvLauncher.launch(TransactionExport.fileName(period, "csv")) }
            FormatCard(
                icon = R.drawable.ic_file_text,
                title = "PDF",
                description = "Laporan rapi berisi ringkasan, pengeluaran per kategori, dan daftar transaksi.",
                enabled = enabled
            ) { pdfLauncher.launch(TransactionExport.fileName(period, "pdf")) }

            if (busy) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Menyimpan file...", color = TextDarkSecondary, fontSize = 13.sp)
                }
            } else if (rows.isEmpty()) {
                Text(
                    "Belum ada transaksi pada periode ini, jadi belum ada yang bisa diekspor.",
                    color = TextDarkMuted,
                    fontSize = 12.sp
                )
            } else {
                Text(
                    "Setelah memilih format, pilih folder penyimpanan (misalnya Download atau Google Drive).",
                    color = TextDarkMuted,
                    fontSize = 12.sp
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = TextDarkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun SummaryStat(label: String, value: String, valueColor: Color, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(label, color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
        Spacer(modifier = Modifier.height(2.dp))
        Text(value, color = valueColor, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun FormatCard(
    @DrawableRes icon: Int,
    title: String,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(WalleyCardWhite)
            .border(1.dp, WalleyCardBorder, RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = "Ekspor ke $title", onClick = onClick)
            .padding(16.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(IconTileCyan)
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = IconTileTint,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "Ekspor ke $title",
                color = if (enabled) TextDarkPrimary else TextDarkMuted,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(description, color = TextDarkSecondary, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            painter = painterResource(R.drawable.ic_download),
            contentDescription = null,
            tint = if (enabled) TextDarkSecondary else TextDarkMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}
