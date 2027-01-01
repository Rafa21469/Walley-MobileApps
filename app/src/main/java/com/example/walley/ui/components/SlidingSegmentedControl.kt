package com.example.walley.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.walley.ui.theme.OnSelectedFill
import com.example.walley.ui.theme.SelectedFill
import com.example.walley.ui.theme.TextDarkPrimary
import com.example.walley.ui.theme.WalleyCardBorder
import com.example.walley.ui.theme.WalleyCardWhite
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val SegmentSpring = spring<Float>(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow)

/**
 * Pilihan bersegmen (misalnya Pengeluaran / Pemasukan) dengan kapsul yang meluncur seperti tab bawah.
 * Kapsul bisa diketuk atau ditahan lalu digeser ke kiri/kanan; saat dilepas kapsul menempel ke
 * pilihan terdekat dan [onSelect] dipanggil sekali.
 */
@Composable
fun SlidingSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    itemHeight: Dp = 44.dp,
    fontSize: TextUnit = 14.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    unselectedTextColor: Color = TextDarkPrimary,
    outerRadius: Dp = 12.dp,
    innerRadius: Dp = 8.dp,
    containerColor: Color = WalleyCardWhite,
    borderColor: Color = WalleyCardBorder,
    selectedColor: Color = SelectedFill,
    selectedTextColor: Color = OnSelectedFill
) {
    val count = options.size
    val lastIndex = (count - 1).toFloat()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentSelected by rememberUpdatedState(selectedIndex)

    val position = remember { Animatable(selectedIndex.coerceIn(0, count - 1).toFloat()) }
    var dragPosition by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val shownPosition: () -> Float = { if (dragging) dragPosition else position.value }
    val focusedIndex by remember(count) {
        derivedStateOf { shownPosition().roundToInt().coerceIn(0, count - 1) }
    }

    LaunchedEffect(selectedIndex) {
        if (!dragging && position.targetValue != selectedIndex.toFloat()) {
            position.animateTo(selectedIndex.toFloat(), SegmentSpring)
        }
    }
    LaunchedEffect(focusedIndex) {
        if (dragging) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun select(target: Int, velocity: Float = 0f) {
        scope.launch { position.animateTo(target.toFloat(), SegmentSpring, velocity) }
        if (target != currentSelected) currentOnSelect(target)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(outerRadius))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(outerRadius))
            .padding(4.dp)
    ) {
        val segmentWidthPx = constraints.maxWidth / count.toFloat()
        val segmentWidth = with(density) { segmentWidthPx.toDp() }

        val dragState = rememberDraggableState { delta ->
            dragPosition = (dragPosition + delta / segmentWidthPx).coerceIn(0f, lastIndex)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    onDragStarted = {
                        position.stop()
                        dragPosition = position.value
                        dragging = true
                    },
                    onDragStopped = { velocityPx ->
                        val velocity = velocityPx / segmentWidthPx
                        val target = (dragPosition + velocity * 0.12f).roundToInt().coerceIn(0, count - 1)
                        position.snapTo(dragPosition)
                        dragging = false
                        select(target, velocity)
                    }
                )
        ) {
            options.forEachIndexed { index, label ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(itemHeight)
                        .semantics { selected = index == selectedIndex }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab
                        ) { select(index) }
                ) {
                    Text(text = label, color = unselectedTextColor, fontSize = fontSize, fontWeight = fontWeight)
                }
            }
        }

        // Kapsul terpilih di atas tulisan. Isinya salinan tulisan berwarna gelap yang digeser
        // berlawanan arah, jadi batas warna tulisan selalu tepat di tepi kapsul (efek mask).
        // Posisi dibaca di lambda offset, jadi hanya kapsul yang bergerak tanpa recompose.
        Box(
            modifier = Modifier
                .offset { IntOffset((segmentWidthPx * shownPosition()).roundToInt(), 0) }
                .width(segmentWidth)
                .height(itemHeight)
                .clip(RoundedCornerShape(innerRadius))
                .background(selectedColor)
                .clearAndSetSemantics { }
        ) {
            Row(
                modifier = Modifier
                    .wrapContentWidth(Alignment.Start, unbounded = true)
                    .width(segmentWidth * count)
                    .offset { IntOffset(-(segmentWidthPx * shownPosition()).roundToInt(), 0) }
            ) {
                options.forEach { label ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(itemHeight)
                    ) {
                        Text(text = label, color = selectedTextColor, fontSize = fontSize, fontWeight = fontWeight)
                    }
                }
            }
        }
    }
}
