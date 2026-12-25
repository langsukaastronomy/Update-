package com.langfansastronomy.dynamicisland.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.langfansastronomy.dynamicisland.data.MusicState
import com.langfansastronomy.dynamicisland.data.Prefs
import com.langfansastronomy.dynamicisland.media.MediaDetector
import com.langfansastronomy.dynamicisland.ui.theme.LocalPalette
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun InteractiveHeroIsland(
    mode: Int,
    sizeSetting: Int,
    lyricsEnabled: Boolean,
    music: MusicState,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleLyrics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val isLiquid = mode == Prefs.MODE_LIQUID_GLASS
    val scaleFactor = when (sizeSetting) {
        Prefs.SIZE_SMALL -> 0.90f
        Prefs.SIZE_LARGE -> 1.12f
        else -> 1.0f
    }

    val hasMusic = music.active
    val targetW = when {
        expanded && hasMusic -> 350.dp
        expanded -> 332.dp
        hasMusic -> (210f * scaleFactor).dp
        else -> (136f * scaleFactor).dp
    }
    val targetH = when {
        expanded && hasMusic -> 180.dp
        expanded -> 90.dp
        else -> (36f * scaleFactor).dp
    }

    val damping = if (isLiquid) 0.54f else 0.76f
    val stiffness = if (isLiquid) 280f else 420f

    val animW by animateDpAsState(
        targetValue = targetW,
        animationSpec = spring(dampingRatio = damping, stiffness = stiffness),
        label = "heroW"
    )
    val animH by animateDpAsState(
        targetValue = targetH,
        animationSpec = spring(dampingRatio = damping, stiffness = stiffness),
        label = "heroH"
    )
    val jellyScale by animateFloatAsState(
        targetValue = if (expanded && isLiquid) 1.018f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 300f),
        label = "jelly"
    )

    val corner = if (expanded) 28.dp else 999.dp
    val shape = RoundedCornerShape(corner)

    Box(
        modifier = modifier
            .width(animW * jellyScale)
            .height(animH)
            .shadow(
                elevation = if (isLiquid) 20.dp else 10.dp,
                shape = shape,
                ambientColor = if (isLiquid) Color(0xFF7CA4BA).copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.25f),
                spotColor = Color.Black.copy(alpha = 0.4f)
            )
            .clip(shape)
            .drawBehind {
                val r = if (expanded) 28.dp.toPx() else size.height / 2f
                if (!isLiquid) {
                    drawRoundRect(color = Color.Black, cornerRadius = CornerRadius(r, r))
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.12f),
                        cornerRadius = CornerRadius(r, r),
                        style = Stroke(width = 0.8.dp.toPx())
                    )
                } else {
                    // Base kaca gelap transparan ala Auvalys
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(
                                Color(0xD414181E),
                                Color(0xC20B0D10),
                                Color(0xCC111419)
                            )
                        ),
                        cornerRadius = CornerRadius(r, r)
                    )
                    // Difusi cahaya optik lembut di sisi kiri & kanan kaca
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x2E8BA6B8), Color.Transparent),
                            center = Offset(size.width * 0.22f, size.height * 0.5f),
                            radius = size.height * 1.15f
                        ),
                        cornerRadius = CornerRadius(r, r)
                    )
                    // Pantulan cahaya atas (putih tipis, opacity ~35%)
                    val hy = 1.6.dp.toPx()
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.42f), Color.Transparent)
                        ),
                        start = Offset(r * 0.45f, hy),
                        end = Offset(size.width - r * 0.45f, hy),
                        strokeWidth = 1.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    // Pantulan bibir bawah kaca
                    val by = size.height - 1.6.dp.toPx()
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.18f), Color.Transparent)
                        ),
                        start = Offset(r * 0.45f, by),
                        end = Offset(size.width - r * 0.45f, by),
                        strokeWidth = 0.9.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    // Tepi refraksi kaca melengkung
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.42f),
                                Color.White.copy(alpha = 0.12f),
                                Color.White.copy(alpha = 0.28f)
                            )
                        ),
                        cornerRadius = CornerRadius(r, r),
                        style = Stroke(width = 1.25.dp.toPx())
                    )
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onToggleExpand()
            },
        contentAlignment = Alignment.Center
    ) {
        when {
            expanded && hasMusic -> {
                ExpandedMusicContent(
                    music = music,
                    isLiquid = isLiquid,
                    lyricsEnabled = lyricsEnabled,
                    onToggleLyrics = onToggleLyrics
                )
            }
            expanded -> {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DynamicIslandIcon(width = 36.dp, height = 18.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Dynamic Island",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = if (isLiquid) "Mode Liquid Glass aktif" else "Mode Biasa aktif",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 12.sp
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (isLiquid) Color.White.copy(alpha = 0.16f) else Color(0xFF1C1C1E))
                            .border(
                                width = 1.dp,
                                color = if (isLiquid) Color.White.copy(alpha = 0.22f) else Color.Transparent,
                                shape = RoundedCornerShape(999.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Siap", color = Color(0xFF30D158), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            hasMusic -> {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (music.albumArt != null) {
                        Image(
                            bitmap = music.albumArt.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(
                            modifier = Modifier.size(20.dp).clip(CircleShape).background(Color(0xFF30D158))
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = music.title,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    MiniEqualizerCompose(phase = music.beatPhase, playing = music.isPlaying)
                }
            }
            else -> {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f))
                    )
                    MiniEqualizerCompose(phase = 0.8f, playing = false)
                }
            }
        }
    }
}

@Composable
private fun ExpandedMusicContent(
    music: MusicState,
    isLiquid: Boolean,
    lyricsEnabled: Boolean,
    onToggleLyrics: () -> Unit
) {
    val btnBg = if (isLiquid) Color.White.copy(alpha = 0.16f) else Color(0xFF1C1C1E)
    val btnBorder = if (isLiquid) Color.White.copy(alpha = 0.24f) else Color.Transparent
    val line = music.lyrics?.lines?.getOrNull(music.activeLineIndex)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (music.albumArt != null) {
                Image(
                    bitmap = music.albumArt.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF25292E)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("♪", color = Color.White, fontSize = 18.sp)
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = music.title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = music.artist.ifBlank { music.sourceAppName },
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (lyricsEnabled) Color.White.copy(alpha = 0.24f) else btnBg)
                    .border(1.dp, btnBorder, RoundedCornerShape(999.dp))
                    .clickable { onToggleLyrics() }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (lyricsEnabled) "Lirik ON" else "Lirik OFF",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // 1 baris lirik aktif sync per kata (tanpa scroll manual)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (!lyricsEnabled || line == null || line.isInstrumentalBreak) {
                BeatWaveCompose(phase = music.beatPhase, playing = music.isPlaying)
            } else {
                AnimatedContent(
                    targetState = music.activeLineIndex,
                    transitionSpec = {
                        (fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 3 })
                            .togetherWith(fadeOut(tween(220)))
                    },
                    label = "lyricLine"
                ) { _ ->
                    val annotated = buildAnnotatedString {
                        line.words.forEachIndexed { idx, w ->
                            val color = if (idx <= music.activeWordIndex) Color.White else Color.White.copy(alpha = 0.44f)
                            withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) {
                                append(w.text)
                            }
                            if (idx < line.words.lastIndex) append(" ")
                        }
                    }
                    Text(
                        text = annotated,
                        fontSize = 18.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        val dur = music.durationMs.coerceAtLeast(1L)
        val livePos = MediaDetector.computeLivePosition(music)
        val frac = (livePos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LinearProgressIndicator(
                progress = { frac },
                modifier = Modifier.weight(1f).height(4.dp).clip(CircleShape),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.22f)
            )
            Spacer(Modifier.width(12.dp))
            ControlCircle("‹", btnBg, btnBorder) { MediaDetector.skipPrevious() }
            Spacer(Modifier.width(6.dp))
            ControlCircle(if (music.isPlaying) "❚❚" else "▶", btnBg, btnBorder) { MediaDetector.togglePlayPause() }
            Spacer(Modifier.width(6.dp))
            ControlCircle("›", btnBg, btnBorder) { MediaDetector.skipNext() }
        }
    }
}

@Composable
private fun ControlCircle(label: String, bg: Color, border: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MiniEqualizerCompose(phase: Float, playing: Boolean) {
    Canvas(modifier = Modifier.size(width = 20.dp, height = 14.dp)) {
        val cy = size.height / 2f
        val step = size.width / 5f
        for (i in 0 until 4) {
            val x = step * (i + 1)
            val amp = if (playing) 0.35f + 0.65f * abs(sin(phase + i * 1.1f)) else 0.25f
            val half = size.height * 0.42f * amp
            drawLine(
                color = Color(0xFF30D158),
                start = Offset(x, cy - half),
                end = Offset(x, cy + half),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun BeatWaveCompose(phase: Float, playing: Boolean) {
    Canvas(modifier = Modifier.fillMaxWidth().height(32.dp)) {
        val cy = size.height / 2f
        val count = 18
        val step = size.width / (count + 1)
        for (i in 0 until count) {
            val x = step * (i + 1)
            val amp = if (playing) 0.25f + 0.75f * abs(sin(phase * 1.3f + i * 0.65f)) else 0.22f
            val half = size.height * 0.42f * amp
            drawLine(
                color = Color.White.copy(alpha = 0.8f),
                start = Offset(x, cy - half),
                end = Offset(x, cy + half),
                strokeWidth = 2.8.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun ModePreviewCard(
    title: String,
    subtitle: String,
    isLiquid: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPalette.current
    val haptics = LocalHapticFeedback.current
    val borderColor = if (selected) palette.textPrimary else palette.border
    val borderWidth = if (selected) 2.dp else 1.dp

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(palette.card)
            .border(borderWidth, borderColor, RoundedCornerShape(20.dp))
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Mini capsule preview identik gaya Auvalys Screenshot 3
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (palette.isDark) Color(0xFF0E1113) else Color(0xFFE7EAEE)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .drawBehind {
                        val r = size.height / 2f
                        if (!isLiquid) {
                            drawRoundRect(Color.Black, cornerRadius = CornerRadius(r, r))
                        } else {
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    listOf(Color(0xCC1E232A), Color(0xB30F1216))
                                ),
                                cornerRadius = CornerRadius(r, r)
                            )
                            drawRoundRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0x386EA8C7), Color.Transparent),
                                    center = Offset(size.width * 0.25f, size.height * 0.5f),
                                    radius = size.height * 1.2f
                                ),
                                cornerRadius = CornerRadius(r, r)
                            )
                            drawLine(
                                brush = Brush.horizontalGradient(
                                    listOf(Color.Transparent, Color.White.copy(alpha = 0.50f), Color.Transparent)
                                ),
                                start = Offset(r * 0.45f, 1.4.dp.toPx()),
                                end = Offset(size.width - r * 0.45f, 1.4.dp.toPx()),
                                strokeWidth = 1.dp.toPx()
                            )
                            drawRoundRect(
                                brush = Brush.linearGradient(
                                    listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.16f))
                                ),
                                cornerRadius = CornerRadius(r, r),
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                    }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF3A7BD5))
                    )
                    MiniEqualizerCompose(phase = 1.1f, playing = true)
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Text(
            text = subtitle,
            color = palette.textSecondary,
            fontSize = 11.sp,
            maxLines = 1
        )
        Spacer(Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (selected) palette.textPrimary else Color.Transparent)
                .border(
                    width = 1.8.dp,
                    color = if (selected) palette.textPrimary else palette.textSecondary.copy(alpha = 0.6f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Text(
                    text = "✓",
                    color = if (palette.isDark) Color.Black else Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
