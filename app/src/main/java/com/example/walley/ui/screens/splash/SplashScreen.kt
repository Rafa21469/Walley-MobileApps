package com.example.walley.ui.screens.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.walley.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val WordmarkSlot = 46.dp

@Composable
fun SplashScreen(
    modifier: Modifier = Modifier,
    onFinished: () -> Unit = {}
) {
    val fade = remember { Animatable(0f) }
    val rise = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { fade.animateTo(1f, tween(durationMillis = 300)) }
        delay(200)
        rise.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 520,
                easing = CubicBezierEasing(0.2f, 0.8f, 0.3f, 1f)
            )
        )
        delay(420)
        fade.animateTo(0f, tween(durationMillis = 320))
        onFinished()
    }

    Box(
        modifier = modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.graphicsLayer { alpha = fade.value }
        ) {
            Image(
                painter = painterResource(R.drawable.ic_walley_mark),
                contentDescription = "Logo Walley",
                modifier = Modifier.size(160.dp)
            )
            // Tulisan naik dari balik logo: slot dipotong agar teks tidak terlihat sebelum terbit.
            Box(
                modifier = Modifier.height(WordmarkSlot).clipToBounds(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "walley",
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    modifier = Modifier.graphicsLayer {
                        translationY = WordmarkSlot.toPx() * (1f - rise.value)
                    }
                )
            }
        }
    }
}
