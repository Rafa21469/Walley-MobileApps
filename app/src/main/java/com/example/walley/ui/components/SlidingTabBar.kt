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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class SlidingTab(val title: String, @DrawableRes val iconRes: Int)

/** Tinggi default isi kapsul tab; bersama padding 5dp di luar, total 64dp (sama dengan tombol tambah). */
private val DefaultBarHeight = 54.dp

/** Pegas meluncurnya kapsul: responsif dan berhenti halus tanpa pantulan berlebih. */
private val SlideSpring = spring<Float>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)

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
    modifier: Modifier = Modifier,
    barHeight: Dp = DefaultBarHeight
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
        targetValue = if (dragging) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "tabIndicatorScale"
    )

    /** Luncurkan kapsul ke [target] dan langsung pindah halaman supaya dua animasi berjalan serempak tanpa tersendat di tengah. */
    fun slideTo(target: Int, initialVelocity: Float = 0f) {
        if (target != currentSelected) {
            currentOnSelect(target)
        }
        slideJob?.cancel()
        slideJob = scope.launch {
            position.animateTo(target.toFloat(), SlideSpring, initialVelocity)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
    ) {
        val tabWidthPx = constraints.maxWidth / count.toFloat()
        val tabWidthDp = with(density) { tabWidthPx.toDp() }
        // Layar sempit (tab kurang dari 60dp): label sedikit dikecilkan supaya tidak terpotong.
        val isNarrow = tabWidthDp < 60.dp
        val labelSize = if (isNarrow) 10.sp else 11.sp
        val labelLineHeight = if (isNarrow) 12.sp else 13.sp
        val iconSize = if (barHeight < 52.dp) 20.dp else 21.dp
        val iconLabelGap = if (barHeight < 52.dp) 3.dp else 4.dp

        val dragState = rememberDraggableState { deltaPx ->
            dragPosition = (dragPosition + deltaPx / tabWidthPx).coerceIn(0f, lastIndex)
        }

        // Kapsul penanda: hanya bagian ini yang bergerak.
        Box(
            modifier = Modifier
                .offset {
                    IntOffset((tabWidthPx * shownPosition()).roundToInt(), 0)
                }
                .width(tabWidthDp)
                .fillMaxHeight()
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
                    iconSize = iconSize,
                    iconLabelGap = iconLabelGap,
                    labelSize = labelSize,
                    labelLineHeight = labelLineHeight,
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
    iconSize: Dp,
    iconLabelGap: Dp,
    labelSize: TextUnit,
    labelLineHeight: TextUnit,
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
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxHeight()
            .semantics { this.selected = selected }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
    ) {
        Icon(
            painter = painterResource(tab.iconRes),
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(iconSize)
        )
        Spacer(modifier = Modifier.height(iconLabelGap))
        Text(
            text = tab.title,
            style = TextStyle(
                fontSize = labelSize,
                lineHeight = labelLineHeight,
                letterSpacing = 0.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = textColor,
            maxLines = 1,
            softWrap = false,
        )
    }
}
