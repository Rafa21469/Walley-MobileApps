package com.example.walley.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.example.walley.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Offset bulan terbesar yang boleh dibuka: 0 = bulan berjalan menurut tanggal HP.
 * Bulan yang belum datang tidak bisa dipilih.
 */
const val MAX_MONTH_OFFSET = 0

fun canGoToNextMonth(monthOffset: Int): Boolean = monthOffset < MAX_MONTH_OFFSET

/**
 * Pemilih bulan (panah kiri, nama bulan, panah kanan) untuk header Transaksi dan Ringkasan.
 * Panah kanan tetap tampil di tempatnya tetapi redup dan tidak bisa ditekan saat sudah di bulan berjalan.
 * Jika [onLabelClick] diisi, nama bulan bisa diketuk (misalnya untuk membuka kalender).
 */
@Composable
fun MonthSwitcher(
    label: String,
    monthOffset: Int,
    onMonthOffsetChange: (Int) -> Unit,
    iconSize: Dp,
    fontSize: TextUnit,
    iconPadding: Dp = 0.dp,
    contentColor: Color = Color.White,
    onLabelClick: (() -> Unit)? = null
) {
    val canGoNext = canGoToNextMonth(monthOffset)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = WalleyIcons.ChevronLeft,
            contentDescription = "Bulan sebelumnya",
            tint = contentColor,
            modifier = Modifier
                .size(iconSize)
                .clickable(role = Role.Button) { onMonthOffsetChange(monthOffset - 1) }
                .padding(iconPadding)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = if (onLabelClick != null) {
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClickLabel = "Buka kalender", onClick = onLabelClick)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            } else {
                Modifier
            }
        ) {
            Text(
                text = label,
                color = contentColor,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold
            )
            if (onLabelClick != null) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_down),
                    contentDescription = "Buka kalender",
                    tint = contentColor.copy(alpha = 0.8f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = WalleyIcons.ChevronRight,
            contentDescription = if (canGoNext) "Bulan berikutnya" else "Bulan berikutnya belum tersedia",
            tint = if (canGoNext) contentColor else contentColor.copy(alpha = 0.3f),
            modifier = Modifier
                .size(iconSize)
                .clickable(enabled = canGoNext, role = Role.Button) {
                    if (canGoToNextMonth(monthOffset)) onMonthOffsetChange(monthOffset + 1)
                }
                .padding(iconPadding)
        )
    }
}

private val MonthSwipeSpring = spring<Float>(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)

/**
 * Menambahkan gesture geser horizontal pada kartu header bulan:
 * - geser ke kanan = bulan sebelumnya;
 * - geser ke kiri = bulan berikutnya (tertahan halus jika sudah di bulan berjalan).
 *
 * Hanya menangkap geser horizontal sehingga scroll vertikal di bawahnya tetap lancar.
 */
@Composable
fun Modifier.monthSwipe(
    monthOffset: Int,
    onMonthOffsetChange: (Int) -> Unit,
    enabled: Boolean = true
): Modifier {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val currentOffset by rememberUpdatedState(monthOffset)
    val currentOnChange by rememberUpdatedState(onMonthOffsetChange)

    val visualOffset = remember { Animatable(0f) }
    var rawDragPx by remember { mutableFloatStateOf(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }

    val triggerDistancePx = with(density) { 48.dp.toPx() }
    val flingMinDragPx = with(density) { 16.dp.toPx() }
    val flingVelocityPx = with(density) { 600.dp.toPx() }
    val maxNormalShiftPx = with(density) { 32.dp.toPx() }
    val maxBlockedShiftPx = with(density) { 14.dp.toPx() }
    val incomingShiftPx = with(density) { 22.dp.toPx() }

    val dragState = rememberDraggableState { delta ->
        rawDragPx += delta
        val blocked = rawDragPx < 0f && !canGoToNextMonth(currentOffset)
        val damped = if (blocked) {
            (rawDragPx * 0.12f).coerceIn(-maxBlockedShiftPx, 0f)
        } else {
            (rawDragPx * 0.28f).coerceIn(-maxNormalShiftPx, maxNormalShiftPx)
        }
        settleJob?.cancel()
        scope.launch { visualOffset.snapTo(damped) }
    }

    return this
        .draggable(
            state = dragState,
            orientation = Orientation.Horizontal,
            enabled = enabled,
            onDragStarted = {
                settleJob?.cancel()
                rawDragPx = 0f
            },
            onDragStopped = { velocity ->
                val draggedRight = rawDragPx > triggerDistancePx ||
                    (velocity > flingVelocityPx && rawDragPx > flingMinDragPx)
                val draggedLeft = rawDragPx < -triggerDistancePx ||
                    (velocity < -flingVelocityPx && rawDragPx < -flingMinDragPx)

                settleJob?.cancel()
                settleJob = scope.launch {
                    when {
                        draggedRight -> {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnChange(currentOffset - 1)
                            visualOffset.snapTo(-incomingShiftPx)
                            visualOffset.animateTo(0f, MonthSwipeSpring)
                        }
                        draggedLeft && canGoToNextMonth(currentOffset) -> {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnChange(currentOffset + 1)
                            visualOffset.snapTo(incomingShiftPx)
                            visualOffset.animateTo(0f, MonthSwipeSpring)
                        }
                        else -> {
                            visualOffset.animateTo(0f, MonthSwipeSpring)
                        }
                    }
                }
                rawDragPx = 0f
            }
        )
        .graphicsLayer { translationX = visualOffset.value }
}
