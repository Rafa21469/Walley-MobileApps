package com.example.walley.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.walley.ui.theme.ErrorOnHero
import com.example.walley.ui.theme.TextDarkMuted
import com.example.walley.ui.theme.TextDarkPrimary
import com.example.walley.ui.theme.TextDarkSecondary
import com.example.walley.ui.theme.WalleyCardBorder
import com.example.walley.ui.theme.WalleyCardWhite
import com.example.walley.ui.theme.WalleyCyan
import com.example.walley.ui.theme.WalleyHeroBorder
import com.example.walley.ui.theme.WalleyHeroBrush
import com.example.walley.ui.theme.WalleyNavyFixed
import com.example.walley.util.AmountInput

/** Kartu gelap di atas form transaksi: pilihan jenis dan nominal berukuran besar. */
@Composable
fun AmountHeroCard(
    typeOptions: List<String>,
    selectedType: Int,
    onTypeSelect: (Int) -> Unit,
    amountText: String,
    onAmountChange: (String) -> Unit,
    errorText: String?,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(WalleyHeroBrush, shape)
            .border(1.dp, WalleyHeroBorder, shape)
            .padding(18.dp)
    ) {
        SlidingSegmentedControl(
            options = typeOptions,
            selectedIndex = selectedType,
            onSelect = onTypeSelect,
            itemHeight = 38.dp,
            unselectedTextColor = Color.White.copy(alpha = 0.75f),
            outerRadius = 23.dp,
            innerRadius = 19.dp,
            containerColor = Color.White.copy(alpha = 0.10f),
            borderColor = Color.Transparent,
            selectedColor = Color.White,
            selectedTextColor = WalleyNavyFixed
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text("Nominal", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
        Spacer(modifier = Modifier.height(2.dp))
        // Nominal panjang memakai huruf lebih kecil supaya tetap terlihat utuh.
        val amountStyle = TextStyle(
            color = Color.White,
            fontSize = when {
                amountText.length > 11 -> 20.sp
                amountText.length > 10 -> 24.sp
                amountText.length > 8 -> 28.sp
                else -> 36.sp
            },
            fontWeight = FontWeight.Bold
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                "Rp",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.alignByBaseline()
            )
            Spacer(modifier = Modifier.width(8.dp))
            BasicTextField(
                value = amountText,
                onValueChange = { onAmountChange(AmountInput.clean(it)) },
                singleLine = true,
                textStyle = amountStyle,
                cursorBrush = SolidColor(WalleyCyan),
                visualTransformation = ThousandsSeparatorTransformation,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .alignByBaseline()
                    .semantics { contentDescription = "Nominal dalam rupiah" },
                decorationBox = { field ->
                    Box {
                        if (amountText.isEmpty()) {
                            Text("0", style = amountStyle.copy(color = Color.White.copy(alpha = 0.35f)))
                        }
                        field()
                    }
                }
            )
        }
        if (errorText != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(errorText, color = ErrorOnHero, fontSize = 12.sp)
        }
    }
}

/** Kartu putih untuk satu bagian form. */
@Composable
fun FormCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(WalleyCardWhite, shape)
            .border(1.dp, WalleyCardBorder, shape)
            .padding(16.dp),
        content = content
    )
}

/** Isian teks tanpa garis di dalam [FormCard]: label kecil di atas, isian di bawahnya. */
@Composable
fun FormTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    val style = TextStyle(color = TextDarkPrimary, fontSize = 15.sp, lineHeight = 21.sp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        textStyle = style,
        cursorBrush = SolidColor(WalleyCyan),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = label },
        decorationBox = { field ->
            // Label ikut di dalam isian, jadi menekan label pun langsung membuka keyboard.
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(label, color = TextDarkSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(4.dp))
                Box {
                    if (value.isEmpty()) Text(placeholder, style = style.copy(color = TextDarkMuted))
                    field()
                }
            }
        }
    )
}
