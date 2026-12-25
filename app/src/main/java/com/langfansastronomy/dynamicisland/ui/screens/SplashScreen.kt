package com.langfansastronomy.dynamicisland.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.sp
import com.langfansastronomy.dynamicisland.ui.components.DynamicIslandLogo
import com.langfansastronomy.dynamicisland.ui.theme.LocalPalette
import kotlinx.coroutines.delay

/**
 * Splash Screen hanya menampilkan logo Dynamic Island tanpa nama pembuat atau banner.
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val palette = LocalPalette.current
    var visible by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.84f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 320f),
        label = "splashScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        label = "splashAlpha"
    )

    LaunchedEffect(Unit) {
        visible = true
        delay(850L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentAlignment = Alignment.Center
    ) {
        DynamicIslandLogo(
            modifier = Modifier
                .scale(scale)
                .alpha(alpha),
            fontSize = 26.sp,
            iconFirst = true
        )
    }
}
