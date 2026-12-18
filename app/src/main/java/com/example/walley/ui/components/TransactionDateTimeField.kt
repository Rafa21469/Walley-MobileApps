package com.example.walley.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.walley.R
import com.example.walley.ui.theme.ExpenseRed
import com.example.walley.ui.theme.TextDarkMuted
import com.example.walley.ui.theme.TextDarkPrimary
import com.example.walley.ui.theme.TextDarkSecondary
import com.example.walley.ui.theme.WalleyCardBorder
import com.example.walley.ui.theme.WalleyCardWhite
import com.example.walley.ui.theme.WalleyDarkNavy
import com.example.walley.util.TransactionDateTime
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Blok "Tanggal & jam" transaksi: dua kartu (gaya sama dengan layar Tinjau) yang membuka
 * DatePicker dan TimePicker Material3. Tanggal setelah hari ini tidak bisa dipilih.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDateTimeField(
    timestamp: Long,
    onTimestampChange: (Long) -> Unit,
    errorText: String? = null,
    modifier: Modifier = Modifier
) {
    val localeId = remember { Locale("id", "ID") }
    val dateLabel = remember(timestamp) { SimpleDateFormat("EEE, dd MMM yyyy", localeId).format(Date(timestamp)) }
    val timeLabel = remember(timestamp) { SimpleDateFormat("HH.mm", localeId).format(Date(timestamp)) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        Text("Tanggal & jam", color = TextDarkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DateTimeCard(
                iconRes = R.drawable.ic_calendar,
                iconDescription = "Pilih tanggal",
                label = dateLabel,
                isError = errorText != null,
                onClick = { showDatePicker = true },
                modifier = Modifier.weight(1f)
            )
            DateTimeCard(
                iconRes = R.drawable.ic_clock,
                iconDescription = "Pilih jam",
                label = timeLabel,
                isError = errorText != null,
                onClick = { showTimePicker = true },
                modifier = Modifier.weight(1f)
            )
        }
        if (errorText != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(errorText, color = ExpenseRed, fontSize = 12.sp)
        }
    }

    if (showDatePicker) {
        val nowMillis = remember { System.currentTimeMillis() }
        val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = TransactionDateTime.toUtcDateMillis(timestamp),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    TransactionDateTime.isSelectableDate(utcTimeMillis, nowMillis)

                override fun isSelectableYear(year: Int): Boolean = year <= currentYear
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { picked ->
                        onTimestampChange(TransactionDateTime.withDate(timestamp, picked))
                    }
                    showDatePicker = false
                }) {
                    Text("Pilih", color = TextDarkPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal", color = TextDarkMuted)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = TransactionDateTime.hourOf(timestamp),
            initialMinute = TransactionDateTime.minuteOf(timestamp),
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = WalleyCardWhite,
            title = { Text("Pilih jam", color = TextDarkPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(onClick = {
                    onTimestampChange(
                        TransactionDateTime.withTime(timestamp, timePickerState.hour, timePickerState.minute)
                    )
                    showTimePicker = false
                }) {
                    Text("Pilih", color = TextDarkPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Batal", color = TextDarkMuted)
                }
            }
        )
    }
}

@Composable
private fun DateTimeCard(
    iconRes: Int,
    iconDescription: String,
    label: String,
    isError: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = WalleyCardWhite),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .border(1.dp, if (isError) ExpenseRed else WalleyCardBorder, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = iconDescription,
                modifier = Modifier.size(16.dp),
                tint = TextDarkPrimary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(label, color = TextDarkPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}
