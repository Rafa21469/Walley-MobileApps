package com.example.walley.ui.components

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.walley.R
import com.example.walley.model.Transaction
import com.example.walley.model.TransactionType
import com.example.walley.ui.screens.transactions.formatRupiah
import com.example.walley.ui.theme.ExpenseRed
import com.example.walley.ui.theme.IncomeCyan
import com.example.walley.ui.theme.OnSelectedFill
import com.example.walley.ui.theme.SelectedFill
import com.example.walley.ui.theme.TextDarkMuted
import com.example.walley.ui.theme.TextDarkPrimary
import com.example.walley.ui.theme.TextDarkSecondary
import com.example.walley.ui.theme.WalleyCardBorder
import com.example.walley.ui.theme.WalleyCardWhite
import com.example.walley.ui.theme.WalleyCyan
import com.example.walley.ui.theme.WalleyDarkNavy
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val IdLocale = Locale("id", "ID")
private val WeekdayLabels = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
private val MonthShortLabels = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")

/** Satu tanggal di kalender. [month] memakai indeks Calendar.MONTH (0 = Januari). */
data class CalendarDay(val year: Int, val month: Int, val day: Int) {
    private val sortKey: Int get() = year * 10_000 + month * 100 + day

    fun isAfter(other: CalendarDay): Boolean = sortKey > other.sortKey

    fun toCalendar(): Calendar = Calendar.getInstance().apply {
        clear()
        set(year, month, day)
    }

    /** Apakah [timestamp] jatuh pada tanggal ini. Transaksi tanpa waktu (0) tidak pernah cocok. */
    fun matches(timestamp: Long): Boolean = timestamp > 0L && of(timestamp) == this

    /** Contoh: "Rab, 16 Des 2026". */
    fun label(): String = SimpleDateFormat("EEE, d MMM yyyy", IdLocale).format(toCalendar().time)

    companion object {
        fun of(timestamp: Long): CalendarDay {
            val c = Calendar.getInstance().apply { timeInMillis = timestamp }
            return CalendarDay(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
        }

        fun today(): CalendarDay = of(System.currentTimeMillis())
    }
}

/** Offset bulan (0 = bulan berjalan) untuk tahun dan bulan tertentu. */
fun monthOffsetOf(year: Int, month: Int): Int {
    val now = Calendar.getInstance()
    return (year - now.get(Calendar.YEAR)) * 12 + (month - now.get(Calendar.MONTH))
}

private data class PeriodTotals(val income: Double = 0.0, val expense: Double = 0.0, val count: Int = 0) {
    operator fun plus(other: PeriodTotals) =
        PeriodTotals(income + other.income, expense + other.expense, count + other.count)
}

private fun List<PeriodTotals>.sumTotals(): PeriodTotals = fold(PeriodTotals()) { acc, t -> acc + t }

/**
 * Lembar bawah berisi kalender bulanan. Tiap tanggal diberi titik penanda:
 * cyan untuk pemasukan, merah untuk pengeluaran. Ketuk judul bulan untuk lompat
 * ke bulan atau tahun lain. Hanya transaksi yang sudah dikonfirmasi yang dihitung.
 *
 * @param onPickDay jika diisi, pengguna bisa memilih satu tanggal untuk menyaring daftar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionCalendarSheet(
    transactions: List<Transaction>,
    monthOffset: Int,
    onPickMonth: (Int) -> Unit,
    onDismiss: () -> Unit,
    selectedDay: CalendarDay? = null,
    onPickDay: ((CalendarDay) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { CalendarDay.today() }

    var shownOffset by remember { mutableIntStateOf(monthOffset.coerceAtMost(MAX_MONTH_OFFSET)) }
    var focusedDay by remember { mutableStateOf(selectedDay) }
    var pickingMonth by remember { mutableStateOf(false) }

    val shownCal = remember(shownOffset) {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, shownOffset)
        }
    }
    val shownYear = shownCal.get(Calendar.YEAR)
    val shownMonth = shownCal.get(Calendar.MONTH)
    var pickerYear by remember { mutableIntStateOf(shownYear) }
    val shownMonthLabel = remember(shownOffset) {
        SimpleDateFormat("MMMM yyyy", IdLocale).format(shownCal.time).replaceFirstChar { it.uppercase() }
    }

    val dayTotals: Map<CalendarDay, PeriodTotals> = remember(transactions) {
        transactions
            .filter { !it.needsReview && it.timestamp > 0L }
            .groupBy { CalendarDay.of(it.timestamp) }
            .mapValues { (_, list) ->
                PeriodTotals(
                    income = list.filter { it.type == TransactionType.INCOME }.sumOf { it.amount },
                    expense = list.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount },
                    count = list.size
                )
            }
    }
    val monthTotals: Map<Pair<Int, Int>, PeriodTotals> = remember(dayTotals) {
        dayTotals.entries
            .groupBy { it.key.year to it.key.month }
            .mapValues { (_, entries) -> entries.map { it.value }.sumTotals() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = WalleyCardWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            Text("Kalender transaksi", color = TextDarkPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(12.dp))

            // Navigasi: panah bulan/tahun dan judul yang bisa diketuk untuk ganti mode.
            val canGoNext = if (pickingMonth) pickerYear < today.year else shownOffset < MAX_MONTH_OFFSET
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    if (pickingMonth) {
                        pickerYear -= 1
                    } else {
                        shownOffset -= 1
                        focusedDay = null
                    }
                }) {
                    Icon(
                        imageVector = WalleyIcons.ChevronLeft,
                        contentDescription = if (pickingMonth) "Tahun sebelumnya" else "Bulan sebelumnya",
                        tint = TextDarkPrimary
                    )
                }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(role = Role.Button) {
                                if (!pickingMonth) pickerYear = shownYear
                                pickingMonth = !pickingMonth
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (pickingMonth) pickerYear.toString() else shownMonthLabel,
                            color = TextDarkPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_down),
                            contentDescription = if (pickingMonth) "Kembali ke tampilan tanggal" else "Pilih bulan dan tahun",
                            tint = TextDarkSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .rotate(if (pickingMonth) 180f else 0f)
                        )
                    }
                }
                IconButton(
                    enabled = canGoNext,
                    onClick = {
                        if (pickingMonth) {
                            pickerYear += 1
                        } else if (shownOffset < MAX_MONTH_OFFSET) {
                            shownOffset += 1
                            focusedDay = null
                        }
                    }
                ) {
                    Icon(
                        imageVector = WalleyIcons.ChevronRight,
                        contentDescription = if (pickingMonth) "Tahun berikutnya" else "Bulan berikutnya",
                        tint = if (canGoNext) TextDarkPrimary else TextDarkPrimary.copy(alpha = 0.3f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (pickingMonth) {
                MonthGrid(
                    year = pickerYear,
                    selectedYear = shownYear,
                    selectedMonth = shownMonth,
                    today = today,
                    monthTotals = monthTotals,
                    onMonthClick = { month ->
                        shownOffset = monthOffsetOf(pickerYear, month)
                        focusedDay = null
                        pickingMonth = false
                    }
                )
            } else {
                DayGrid(
                    calendar = shownCal,
                    today = today,
                    focusedDay = focusedDay,
                    dayTotals = dayTotals,
                    onDayClick = { day -> focusedDay = if (focusedDay == day) null else day }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Legend()
            Spacer(modifier = Modifier.height(14.dp))

            // Ringkasan periode yang sedang dilihat.
            val (summaryTitle, summaryTotals) = when {
                pickingMonth -> "Total tahun $pickerYear" to
                    monthTotals.filterKeys { it.first == pickerYear }.values.toList().sumTotals()
                focusedDay != null -> focusedDay!!.label() to (dayTotals[focusedDay!!] ?: PeriodTotals())
                else -> "Total $shownMonthLabel" to (monthTotals[shownYear to shownMonth] ?: PeriodTotals())
            }
            SummaryBox(title = summaryTitle, totals = summaryTotals)

            if (!pickingMonth) {
                Spacer(modifier = Modifier.height(16.dp))
                val day = focusedDay
                if (onPickDay != null && day != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onPickMonth(shownOffset) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Sebulan penuh", color = TextDarkPrimary, fontWeight = FontWeight.Bold)
                        }
                        PrimaryButton(
                            text = "Lihat tanggal ini",
                            onClick = { onPickDay(day) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    PrimaryButton(
                        text = "Lihat $shownMonthLabel",
                        onClick = { onPickMonth(shownOffset) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun DayGrid(
    calendar: Calendar,
    today: CalendarDay,
    focusedDay: CalendarDay?,
    dayTotals: Map<CalendarDay, PeriodTotals>,
    onDayClick: (CalendarDay) -> Unit
) {
    val year = calendar.get(Calendar.YEAR)
    val month = calendar.get(Calendar.MONTH)
    val daysInMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    // Minggu dimulai hari Senin. Calendar.DAY_OF_WEEK: Minggu = 1, Senin = 2.
    val leading = (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7
    // Selalu 6 baris supaya tinggi lembar tidak melompat saat ganti bulan.
    val cells: List<Int?> = List(leading) { null } + (1..daysInMonth).toList() + List(42 - leading - daysInMonth) { null }

    Row(modifier = Modifier.fillMaxWidth()) {
        WeekdayLabels.forEach { label ->
            Text(
                text = label,
                color = TextDarkMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
        }
    }
    Spacer(modifier = Modifier.height(6.dp))
    cells.chunked(7).forEach { week ->
        Row(modifier = Modifier.fillMaxWidth()) {
            week.forEach { dayNumber ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    if (dayNumber != null) {
                        val day = CalendarDay(year, month, dayNumber)
                        DayCell(
                            day = day,
                            totals = dayTotals[day],
                            isToday = day == today,
                            isSelected = day == focusedDay,
                            isFuture = day.isAfter(today),
                            onClick = { onDayClick(day) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    day: CalendarDay,
    totals: PeriodTotals?,
    isToday: Boolean,
    isSelected: Boolean,
    isFuture: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    val textColor = when {
        isSelected -> OnSelectedFill
        isFuture -> TextDarkMuted.copy(alpha = 0.5f)
        else -> TextDarkPrimary
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(2.dp)
            .clip(shape)
            .background(if (isSelected) SelectedFill else Color.Transparent)
            .then(if (isToday && !isSelected) Modifier.border(1.5.dp, WalleyCyan, shape) else Modifier)
            .clickable(enabled = !isFuture, role = Role.Button, onClickLabel = "Pilih ${day.label()}", onClick = onClick)
    ) {
        Text(
            text = day.day.toString(),
            color = textColor,
            fontSize = 14.sp,
            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(3.dp))
        ActivityDots(totals)
    }
}

@Composable
private fun MonthGrid(
    year: Int,
    selectedYear: Int,
    selectedMonth: Int,
    today: CalendarDay,
    monthTotals: Map<Pair<Int, Int>, PeriodTotals>,
    onMonthClick: (Int) -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        (0 until 12).chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { month ->
                    val isSelected = year == selectedYear && month == selectedMonth
                    val isFuture = year > today.year || (year == today.year && month > today.month)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .clip(shape)
                            .background(if (isSelected) SelectedFill else Color.Transparent)
                            .border(1.dp, if (isSelected) SelectedFill else WalleyCardBorder, shape)
                            .clickable(enabled = !isFuture, role = Role.Button) { onMonthClick(month) }
                    ) {
                        Text(
                            text = MonthShortLabels[month],
                            color = when {
                                isSelected -> OnSelectedFill
                                isFuture -> TextDarkMuted.copy(alpha = 0.5f)
                                else -> TextDarkPrimary
                            },
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        ActivityDots(monthTotals[year to month])
                    }
                }
            }
        }
    }
}

/** Titik penanda aktivitas: cyan = ada pemasukan, merah = ada pengeluaran. */
@Composable
private fun ActivityDots(totals: PeriodTotals?) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(5.dp)
    ) {
        if (totals != null && totals.income > 0) Dot(IncomeCyan)
        if (totals != null && totals.expense > 0) Dot(ExpenseRed)
    }
}

@Composable
private fun Dot(color: Color, size: Int = 5) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .background(color, CircleShape)
    )
}

@Composable
private fun Legend() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Dot(IncomeCyan, size = 8)
        Spacer(modifier = Modifier.width(6.dp))
        Text("Pemasukan", color = TextDarkSecondary, fontSize = 12.sp)
        Spacer(modifier = Modifier.width(16.dp))
        Dot(ExpenseRed, size = 8)
        Spacer(modifier = Modifier.width(6.dp))
        Text("Pengeluaran", color = TextDarkSecondary, fontSize = 12.sp)
    }
}

@Composable
private fun SummaryBox(title: String, totals: PeriodTotals) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, WalleyCardBorder, shape)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, color = TextDarkPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            if (totals.count > 0) {
                Text("${totals.count} transaksi", color = TextDarkSecondary, fontSize = 12.sp)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (totals.count == 0) {
            Text("Tidak ada transaksi", color = TextDarkMuted, fontSize = 13.sp)
        } else {
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Pemasukan", color = TextDarkSecondary, fontSize = 12.sp)
                    Text(
                        text = "+${formatRupiah(totals.income)}",
                        color = IncomeCyan,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Pengeluaran", color = TextDarkSecondary, fontSize = 12.sp)
                    Text(
                        text = "-${formatRupiah(totals.expense)}",
                        color = ExpenseRed,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = WalleyDarkNavy, contentColor = Color.White),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.height(48.dp)
    ) {
        Text(text, fontWeight = FontWeight.Bold)
    }
}
