package com.example.walley.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class SlidingTab(val title: String, @DrawableRes val iconRes: Int)

private val IndicatorWidth = 64.dp
private val IndicatorHeight = 32.dp
private val ItemTopPadding = 12.dp

/** Pegas meluncurnya kapsul: sedikit memantul, tidak terlalu lama. */
private val SlideSpring = spring<Float>(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow)

/** Jeda sebelum halaman pindah, supaya kapsul sempat meluncur dulu dan dua animasi tidak bertabrakan. */
private const val NAVIGATE_DELAY_MS = 140L

/**
 * Tab bawah dengan kapsul penanda yang bisa ditahan lalu digeser ke kiri/kanan untuk pindah tab.
 *
 * Supaya mulus:
 * - posisi kapsul dibaca hanya di tahap layout/gambar (lambda `offset` dan `graphicsLayer`),
 *   jadi ikon dan label tidak digambar ulang setiap jari bergerak;
 * - kapsul bergerak relatif terhadap jari dari posisinya sekarang (tidak loncat);
 * - hanya ada satu animasi luncur; kecepatan lepas jari ikut dipakai (bisa "dilempar");
 * - halaman baru dibuka sesaat setelah kapsul mulai meluncur.
 */
@Composable
fun SlidingTabBar(
    tabs: List<SlidingTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    indicatorColor: Color,
    selectedIconColor: Color,
    selectedTextColor: Color,
    unselectedColor: Color,
    modifier: Modifier = Modifier
) {
    val count = tabs.size
    val lastIndex = (count - 1).toFloat()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentSelected by rememberUpdatedState(selectedIndex)

    // Posisi kapsul dalam satuan tab (0 = tab pertama). Satu sumber untuk geser dan luncur.
    val position = remember { Animatable(selectedIndex.coerceAtLeast(0).toFloat()) }
    var dragPosition by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var slideJob by remember { mutableStateOf<Job?>(null) }

    // Posisi yang sedang tampil; dibaca lewat lambda supaya tidak memicu recompose.
    val shownPosition: () -> Float = { if (dragging) dragPosition else position.value }

    // Tab yang sedang ditunjuk kapsul. derivedStateOf: recompose hanya saat angkanya berubah.
    val focusedIndex by remember(count) {
        derivedStateOf { shownPosition().roundToInt().coerceIn(0, count - 1) }
    }

    // Tab berubah dari luar (misalnya tombol kembali): luncurkan kapsul, kecuali sudah menuju ke sana.
    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0 && !dragging && position.targetValue != selectedIndex.toFloat()) {
            position.animateTo(selectedIndex.toFloat(), SlideSpring)
        }
    }

    LaunchedEffect(focusedIndex) {
        if (dragging) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    val scale = animateFloatAsState(
        targetValue = if (dragging) 1.15f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "tabIndicatorScale"
    )

    /** Luncurkan kapsul ke [target] lalu buka halamannya sesaat kemudian. */
    fun slideTo(target: Int, initialVelocity: Float = 0f) {
        slideJob?.cancel()
        slideJob = scope.launch {
            launch { position.animateTo(target.toFloat(), SlideSpring, initialVelocity) }
            if (target != currentSelected) {
                delay(NAVIGATE_DELAY_MS)
                currentOnSelect(target)
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(72.dp)
    ) {
        val tabWidthPx = constraints.maxWidth / count.toFloat()
        val indicatorWidthPx = with(density) { IndicatorWidth.toPx() }
        val indicatorTopPx = with(density) { ItemTopPadding.toPx() }

        val dragState = rememberDraggableState { deltaPx ->
            dragPosition = (dragPosition + deltaPx / tabWidthPx).coerceIn(0f, lastIndex)
        }

        // Kapsul penanda: hanya bagian ini yang bergerak.
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (tabWidthPx * shownPosition() + (tabWidthPx - indicatorWidthPx) / 2f).roundToInt(),
                        indicatorTopPx.roundToInt()
                    )
                }
                .size(IndicatorWidth, IndicatorHeight)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
                .clip(CircleShape)
                .background(indicatorColor)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    onDragStarted = {
                        slideJob?.cancel()
                        position.stop()
                        dragPosition = position.value
                        dragging = true
                    },
                    onDragStopped = { velocityPx ->
                        val velocityTabs = velocityPx / tabWidthPx
                        // Lemparan cepat ikut diperhitungkan, lalu dibulatkan ke tab terdekat.
                        val target = (dragPosition + velocityTabs * 0.12f).roundToInt().coerceIn(0, count - 1)
                        position.snapTo(dragPosition)
                        dragging = false
                        slideTo(target, velocityTabs)
                    }
                )
        ) {
            tabs.forEachIndexed { index, tab ->
                TabItem(
                    tab = tab,
                    active = index == focusedIndex,
                    selected = index == selectedIndex,
                    selectedIconColor = selectedIconColor,
                    selectedTextColor = selectedTextColor,
                    unselectedColor = unselectedColor,
                    modifier = Modifier.weight(1f),
                    onClick = { if (index != selectedIndex) slideTo(index) }
                )
            }
        }
    }
}

@Composable
private fun TabItem(
    tab: SlidingTab,
    active: Boolean,
    selected: Boolean,
    selectedIconColor: Color,
    selectedTextColor: Color,
    unselectedColor: Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val iconColor by animateColorAsState(
        targetValue = if (active) selectedIconColor else unselectedColor,
        animationSpec = tween(180),
        label = "tabIconColor"
    )
    val textColor by animateColorAsState(
        targetValue = if (active) selectedTextColor else unselectedColor,
        animationSpec = tween(180),
        label = "tabTextColor"
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
        modifier = modifier
            .fillMaxHeight()
            .semantics { this.selected = selected }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(top = ItemTopPadding)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(IndicatorWidth, IndicatorHeight)
        ) {
            Icon(
                painter = painterResource(tab.iconRes),
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = tab.title,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            color = textColor
        )
    }
}
