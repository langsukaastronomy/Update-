package com.langfansastronomy.dynamicisland.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.langfansastronomy.dynamicisland.ui.theme.LocalPalette

@Composable
fun DynamicIslandIcon(
    modifier: Modifier = Modifier,
    width: Dp = 44.dp,
    height: Dp = 20.dp
) {
    Canvas(modifier = modifier.size(width = width, height = height)) {
        val r = size.height / 2f
        drawRoundRect(
            color = Color.Black,
            cornerRadius = CornerRadius(r, r)
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.45f),
                    Color.White.copy(alpha = 0.12f),
                    Color.White.copy(alpha = 0.25f)
                )
            ),
            cornerRadius = CornerRadius(r, r),
            style = Stroke(width = 1.3.dp.toPx())
        )
        drawLine(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.35f), Color.Transparent)
            ),
            start = Offset(r * 0.6f, 2.dp.toPx()),
            end = Offset(size.width - r * 0.6f, 2.dp.toPx()),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round
        )
        // Left dot + right equalizer bars
        drawCircle(
            color = Color.White,
            radius = size.height * 0.22f,
            center = Offset(size.height * 0.52f, size.height * 0.5f)
        )
        val bx = size.width - size.height * 0.55f
        val cy = size.height * 0.5f
        val barH = listOf(0.24f, 0.36f, 0.22f)
        barH.forEachIndexed { i, f ->
            val x = bx + (i - 1) * 3.5.dp.toPx()
            val half = size.height * f
            drawLine(
                color = Color(0xFF30D158),
                start = Offset(x, cy - half),
                end = Offset(x, cy + half),
                strokeWidth = 1.8.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun DynamicIslandLogo(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 22.sp,
    iconFirst: Boolean = true
) {
    val palette = LocalPalette.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (iconFirst) {
            DynamicIslandIcon()
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = "Dynamic Island",
            color = palette.textPrimary,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = fontSize,
            letterSpacing = (-0.5).sp
        )
        if (!iconFirst) {
            Spacer(Modifier.width(10.dp))
            DynamicIslandIcon()
        }
    }
}
