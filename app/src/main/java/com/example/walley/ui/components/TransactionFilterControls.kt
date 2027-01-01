package com.example.walley.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.walley.R
import com.example.walley.model.Category
import com.example.walley.model.TransactionType
import com.example.walley.ui.theme.OnSelectedFill
import com.example.walley.ui.theme.SelectedFill
import com.example.walley.ui.theme.WalleyLimeYellow
import com.example.walley.ui.theme.isWalleyDark
import com.example.walley.ui.theme.TextDarkMuted
import com.example.walley.ui.theme.TextDarkPrimary
import com.example.walley.ui.theme.TextDarkSecondary
import com.example.walley.ui.theme.WalleyCardBorder
import com.example.walley.ui.theme.WalleyCardWhite
import com.example.walley.ui.theme.WalleyCyan
import com.example.walley.ui.theme.InkFixed
import com.example.walley.ui.theme.WalleyDarkNavy
import com.example.walley.util.TransactionFilter
import com.example.walley.util.TransactionSourceKind

private fun typeLabel(type: TransactionType): String =
    if (type == TransactionType.INCOME) "Pemasukan" else "Pengeluaran"

/** Kolom pencarian (merchant & catatan) beserta tombol pembuka lembar filter. */
@Composable
fun TransactionSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    activeFilterCount: Int,
    onOpenFilter: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            placeholder = { Text("Cari merchant atau catatan", color = TextDarkMuted, fontSize = 14.sp) },
            leadingIcon = {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = "Cari",
                    tint = TextDarkSecondary,
                    modifier = Modifier.size(18.dp)
                )
            },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = "Hapus pencarian",
                            tint = TextDarkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            } else null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = TextDarkPrimary,
                unfocusedTextColor = TextDarkPrimary,
                focusedContainerColor = WalleyCardWhite,
                unfocusedContainerColor = WalleyCardWhite,
                focusedBorderColor = WalleyCyan,
                unfocusedBorderColor = WalleyCardBorder
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        )

        val hasFilter = activeFilterCount > 0
        Box {
            IconButton(
                onClick = onOpenFilter,
                modifier = Modifier
                    .size(56.dp)
                    .background(if (hasFilter) SelectedFill else WalleyCardWhite, RoundedCornerShape(12.dp))
                    .border(1.dp, if (hasFilter) SelectedFill else WalleyCardBorder, RoundedCornerShape(12.dp))
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_filter),
                    contentDescription = if (hasFilter) "Filter, $activeFilterCount aktif" else "Filter",
                    tint = if (hasFilter) OnSelectedFill else TextDarkPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (hasFilter) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 6.dp)
                        .size(16.dp)
                        .background(if (isWalleyDark) WalleyLimeYellow else WalleyCyan, CircleShape)
                ) {
                    Text("$activeFilterCount", color = InkFixed, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** Chip filter aktif; tiap chip bisa dihapus satu per satu, plus "Hapus semua". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveFilterChips(
    filter: TransactionFilter,
    onFilterChange: (TransactionFilter) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (filter.activeFilterCount == 0) return

    data class ChipItem(val label: String, val remove: () -> TransactionFilter)

    val chips = buildList {
        filter.type?.let { add(ChipItem(typeLabel(it)) { filter.copy(type = null) }) }
        filter.categories.forEach { cat -> add(ChipItem(cat) { filter.copy(categories = filter.categories - cat) }) }
        TransactionSourceKind.entries.filter { it in filter.sources }.forEach { src ->
            add(ChipItem(src.label) { filter.copy(sources = filter.sources - src) })
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        chips.forEach { chip ->
            InputChip(
                selected = true,
                onClick = { onFilterChange(chip.remove()) },
                label = { Text(chip.label, fontSize = 12.sp) },
                trailingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "Hapus filter ${chip.label}",
                        modifier = Modifier.size(14.dp)
                    )
                },
                colors = InputChipDefaults.inputChipColors(
                    selectedContainerColor = SelectedFill,
                    selectedLabelColor = OnSelectedFill,
                    selectedTrailingIconColor = OnSelectedFill
                ),
                border = null,
                shape = RoundedCornerShape(8.dp)
            )
        }
        TextButton(onClick = onClearAll) {
            Text("Hapus semua", color = TextDarkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Lembar bawah berisi filter jenis, kategori, dan sumber. Perubahan langsung berlaku. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionFilterSheet(
    filter: TransactionFilter,
    onFilterChange: (TransactionFilter) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
    categories: List<Category> = Category.DEFAULT_CATEGORIES
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = WalleyCardWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            Text("Filter transaksi", color = TextDarkPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)

            SectionLabel("Jenis")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf<TransactionType?>(null, TransactionType.EXPENSE, TransactionType.INCOME).forEach { t ->
                    WalleyFilterChip(
                        label = t?.let(::typeLabel) ?: "Semua",
                        selected = filter.type == t,
                        onClick = { onFilterChange(filter.copy(type = t)) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            SectionLabel("Kategori")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        row.forEach { cat ->
                            val selected = cat.name in filter.categories
                            WalleyFilterChip(
                                label = cat.name,
                                selected = selected,
                                onClick = {
                                    onFilterChange(
                                        filter.copy(
                                            categories = if (selected) filter.categories - cat.name
                                            else filter.categories + cat.name
                                        )
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(3 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                    }
                }
            }

            SectionLabel("Sumber")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                TransactionSourceKind.entries.forEach { src ->
                    val selected = src in filter.sources
                    WalleyFilterChip(
                        label = src.label,
                        selected = selected,
                        onClick = {
                            onFilterChange(
                                filter.copy(sources = if (selected) filter.sources - src else filter.sources + src)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onReset,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Reset", color = TextDarkPrimary, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = WalleyDarkNavy, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Selesai", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Spacer(modifier = Modifier.height(16.dp))
    Text(text, color = TextDarkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    Spacer(modifier = Modifier.height(8.dp))
}

@Composable
private fun WalleyFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 12.sp) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = SelectedFill,
            selectedLabelColor = OnSelectedFill,
            containerColor = WalleyCardWhite,
            labelColor = TextDarkPrimary
        ),
        modifier = modifier
    )
}
