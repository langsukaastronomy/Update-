package com.langfansastronomy.dynamicisland.ui.screens

import android.content.ComponentName
import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.ActivityCompat
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.langfansastronomy.dynamicisland.data.IslandUiConfig
import com.langfansastronomy.dynamicisland.data.MusicState
import com.langfansastronomy.dynamicisland.data.IslandEventBus
import com.langfansastronomy.dynamicisland.data.Prefs
import com.langfansastronomy.dynamicisland.data.TimerState
import com.langfansastronomy.dynamicisland.recorder.RecordActivity
import com.langfansastronomy.dynamicisland.recorder.RecorderService
import com.langfansastronomy.dynamicisland.ui.components.InteractiveHeroIsland
import com.langfansastronomy.dynamicisland.ui.components.ModePreviewCard
import com.langfansastronomy.dynamicisland.ui.components.SectionLabel
import com.langfansastronomy.dynamicisland.ui.components.SegmentedChoiceRow
import com.langfansastronomy.dynamicisland.ui.components.SettingToggleRow
import com.langfansastronomy.dynamicisland.ui.components.SettingsCardGroup
import com.langfansastronomy.dynamicisland.ui.theme.IslandTypography
import com.langfansastronomy.dynamicisland.ui.theme.LocalPalette
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    config: IslandUiConfig,
    music: MusicState,
    onToggleOverlay: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyListState()

    var heroExpanded by remember { mutableStateOf(false) }

    // Animasi muncul dari atas (0.8 detik, easeOutBack)
    val easeOutBack = remember { CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f) }
    val heroOffsetY = remember { Animatable(-80f) }
    val heroAlpha = remember { Animatable(0f) }

    var showFeatures by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        heroAlpha.animateTo(1f, animationSpec = tween(420))
    }
    LaunchedEffect(Unit) {
        heroOffsetY.animateTo(0f, animationSpec = tween(800, easing = easeOutBack))
        delay(80L)
        showFeatures = true
    }

    // Haptic halus saat scroll mentok atas/bawah
    var wasScrolling by remember { mutableStateOf(false) }
    LaunchedEffect(listState.isScrollInProgress) {
        if (wasScrolling && !listState.isScrollInProgress) {
            if (!listState.canScrollBackward || !listState.canScrollForward) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
        wasScrolling = listState.isScrollInProgress
    }

    val parallaxOffset = remember(listState.firstVisibleItemScrollOffset, listState.firstVisibleItemIndex) {
        if (listState.firstVisibleItemIndex == 0) {
            (listState.firstVisibleItemScrollOffset * 0.18f).coerceAtMost(48f)
        } else 48f
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // 1. Hero Dynamic Island
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 8.dp)
                    .graphicsLayer {
                        translationY = heroOffsetY.value + parallaxOffset
                        alpha = heroAlpha.value
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                InteractiveHeroIsland(
                    mode = config.mode,
                    sizeSetting = config.size,
                    lyricsEnabled = config.lyricsEnabled,
                    music = music,
                    expanded = heroExpanded,
                    onToggleExpand = { heroExpanded = !heroExpanded },
                    onToggleLyrics = { Prefs.setLyricsEnabled(context, !config.lyricsEnabled) }
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Dynamic Island",
                    style = IslandTypography.Title,
                    color = palette.textPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Dynamic Island for Android",
                    style = IslandTypography.Body,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }

        // 2. Section Mode Dynamic Island
        item {
            Column {
                SectionLabel("Mode Dynamic Island")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ModePreviewCard(
                        title = "Mode Biasa",
                        subtitle = "Hitam pekat • Hemat daya",
                        isLiquid = false,
                        selected = config.mode == Prefs.MODE_CLASSIC,
                        onClick = { Prefs.setIslandMode(context, Prefs.MODE_CLASSIC) },
                        modifier = Modifier.weight(1f)
                    )
                    ModePreviewCard(
                        title = "Mode Liquid Glass",
                        subtitle = "Kaca transparan • Elastis",
                        isLiquid = true,
                        selected = config.mode == Prefs.MODE_LIQUID_GLASS,
                        onClick = { Prefs.setIslandMode(context, Prefs.MODE_LIQUID_GLASS) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3. Section Fitur (staggered fade + slide up)
        item {
            Column {
                SectionLabel("Fitur")
                val features = listOf(
                    Triple(Icons.Outlined.Notifications, "Notifikasi Pintar", "Tampil rapi di Dynamic Island tanpa notifikasi ganda dengan sistem."),
                    Triple(Icons.Outlined.PlayArrow, "Mode Lagu & Lirik", "Deteksi universal dengan 1 baris lirik aktif yang berjalan sinkron per kata."),
                    Triple(Icons.Outlined.Star, "Overlay Bersih", "Hanya kapsul Dynamic Island di atas layar tanpa menutup aplikasi lain."),
                    Triple(Icons.Outlined.Info, "Timer & Pengisian Daya", "Menampilkan hitung mundur dan status pengisian daya secara ringkas.")
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    features.forEachIndexed { idx, (icon, title, desc) ->
                        StaggeredFeatureCard(
                            visible = showFeatures,
                            delayMs = idx * 75,
                            icon = icon,
                            title = title,
                            description = desc
                        )
                    }
                }
            }
        }

        // 4. Izin Wajib (grid 2 kolom persis seperti file zip asli)
        item {
            val hasOverlay = Settings.canDrawOverlays(context)
            val enabledListeners = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: ""
            val hasNotif = enabledListeners.contains(context.packageName)
            val hasDnd = try {
                (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).isNotificationPolicyAccessGranted
            } catch (_: Throwable) { false }
            val hasLoc = context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val hasBattery = try {
                (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(context.packageName)
            } catch (_: Throwable) { true }
            val hasBt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.checkSelfPermission("android.permission.BLUETOOTH_CONNECT") == PackageManager.PERMISSION_GRANTED
            } else true

            Column {
                SectionLabel("Izin Wajib")
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatusTileCard(
                            title = "Overlay",
                            ok = hasOverlay,
                            statusText = if (hasOverlay) "Aktif" else "Perlu izin",
                            modifier = Modifier.weight(1f)
                        ) {
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                        StatusTileCard(
                            title = "Notifikasi",
                            ok = hasNotif,
                            statusText = if (hasNotif) "Diizinkan" else "Perlu izin",
                            modifier = Modifier.weight(1f)
                        ) {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatusTileCard(
                            title = "Jangan Ganggu",
                            ok = hasDnd,
                            statusText = if (hasDnd) "Diizinkan" else "Perlu izin",
                            modifier = Modifier.weight(1f)
                        ) {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                        StatusTileCard(
                            title = "Lokasi (Wi-Fi)",
                            ok = hasLoc,
                            statusText = if (hasLoc) "Diizinkan" else "Perlu izin",
                            modifier = Modifier.weight(1f)
                        ) {
                            (context as? Activity)?.let {
                                ActivityCompat.requestPermissions(it, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 7)
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatusTileCard(
                            title = "Batas Baterai",
                            ok = hasBattery,
                            statusText = if (hasBattery) "Tanpa batas" else "Perlu izin",
                            modifier = Modifier.weight(1f)
                        ) {
                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                        StatusTileCard(
                            title = "Bluetooth",
                            ok = hasBt,
                            statusText = if (hasBt) "Diizinkan" else "Perlu izin",
                            modifier = Modifier.weight(1f)
                        ) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                (context as? Activity)?.let {
                                    ActivityCompat.requestPermissions(it, arrayOf("android.permission.BLUETOOTH_CONNECT"), 8)
                                }
                            }
                        }
                    }
                    StatusTileCard(
                        title = "Dynamic Island",
                        ok = config.overlayEnabled,
                        statusText = if (config.overlayEnabled) "Aktif" else "Mati",
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        onToggleOverlay(!config.overlayEnabled)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "* Di beberapa HP, izin ini dibutuhkan agar layanan latar belakang berjalan benar.",
                    color = palette.textSecondary,
                    fontSize = 11.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                )
            }
        }

        // 4b. Alat Cepat (Rekam Video, Timer, Charging)
        item {
            Column {
                SectionLabel("Alat Cepat")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.card)
                            .border(1.dp, palette.border, RoundedCornerShape(18.dp))
                            .clickable {
                                context.startActivity(
                                    Intent(context, RecordActivity::class.java)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                            .padding(16.dp)
                    ) {
                        Column {
                            Text(
                                text = if (RecorderService.running) "Stop Rekam" else "Rekam Video",
                                color = if (RecorderService.running) androidx.compose.ui.graphics.Color(0xFFFF453A) else palette.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Simpan ke Movies/DynamicIsland",
                                color = palette.textSecondary,
                                fontSize = 11.5.sp
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(palette.card)
                            .border(1.dp, palette.border, RoundedCornerShape(18.dp))
                            .clickable {
                                val endAt = System.currentTimeMillis() + 60_000L
                                IslandEventBus.updateTimer(
                                    TimerState(active = true, label = "Timer 1 Menit", endTimeMs = endAt, remainingMs = 60_000L)
                                )
                            }
                            .padding(16.dp)
                    ) {
                        Column {
                            Text(
                                text = "Timer 1 Menit",
                                color = palette.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Hitung mundur di kapsul",
                                color = palette.textSecondary,
                                fontSize = 11.5.sp
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickSystemTile(
                        title = "Wi-Fi",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val act = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                                Settings.Panel.ACTION_WIFI
                            } else {
                                Settings.ACTION_WIFI_SETTINGS
                            }
                            try { context.startActivity(Intent(act).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Throwable) {}
                        }
                    )
                    QuickSystemTile(
                        title = "Hotspot",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            try {
                                context.startActivity(Intent("android.settings.TETHER_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            } catch (_: Throwable) {
                                try { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Throwable) {}
                            }
                        }
                    )
                    QuickSystemTile(
                        title = "Bluetooth",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            try { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Throwable) {}
                        }
                    )
                }
            }
        }

        // 5. Section Pengaturan Cepat
        item {
            Column {
                SectionLabel("Pengaturan Cepat")
                SettingsCardGroup {
                    SegmentedChoiceRow(
                        title = "Ukuran Dynamic Island",
                        options = listOf("Kecil", "Sedang", "Besar"),
                        selectedIndex = config.size,
                        onSelect = { Prefs.setIslandSize(context, it) }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.7.dp)
                    SegmentedChoiceRow(
                        title = "Posisi Dynamic Island",
                        options = listOf("Kiri", "Tengah", "Kanan"),
                        selectedIndex = config.position,
                        onSelect = { Prefs.setIslandPosition(context, it) }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.7.dp)
                    SegmentedChoiceRow(
                        title = "Tema Aplikasi",
                        options = listOf("Gelap", "Terang"),
                        selectedIndex = if (config.darkTheme) 0 else 1,
                        onSelect = { Prefs.setDarkTheme(context, it == 0) }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.7.dp)
                    SettingToggleRow(
                        icon = Icons.Outlined.Settings,
                        title = "Tampilkan Dynamic Island di Aplikasi Lain",
                        subtitle = if (config.overlayEnabled) "Aktif di atas aplikasi lain" else "Hanya tampil di dalam aplikasi",
                        checked = config.overlayEnabled,
                        onCheckedChange = onToggleOverlay
                    )
                }
            }
        }
    }
}

@Composable
private fun StaggeredFeatureCard(
    visible: Boolean,
    delayMs: Int,
    icon: ImageVector,
    title: String,
    description: String
) {
    val palette = LocalPalette.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(380, delayMillis = delayMs)) +
            slideInVertically(tween(380, delayMillis = delayMs)) { it / 3 }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(palette.card)
                .border(1.dp, palette.border, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.iconSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(description, color = palette.textSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
    }
}

@Composable
private fun HowToStepRow(step: String, title: String, desc: String) {
    val palette = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(palette.iconSurface),
            contentAlignment = Alignment.Center
        ) {
            Text(step, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(desc, color = palette.textSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun PermissionActionRow(
    step: String,
    title: String,
    granted: Boolean,
    buttonLabel: String,
    onClick: () -> Unit
) {
    val palette = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (granted) palette.accentGreen.copy(alpha = 0.18f) else palette.cardElevated),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = step,
                color = if (granted) palette.accentGreen else palette.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(
                text = if (granted) "Sudah aktif" else "Ketuk tombol untuk mengaktifkan",
                color = if (granted) palette.accentGreen else palette.textSecondary,
                fontSize = 12.sp
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(if (granted) palette.accentGreen.copy(alpha = 0.18f) else palette.accentGreen)
                .clickable { onClick() }
                .padding(horizontal = 14.dp, vertical = 7.dp)
        ) {
            Text(
                text = buttonLabel,
                color = if (granted) palette.accentGreen else androidx.compose.ui.graphics.Color.Black,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun QuickSystemTile(
    title: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.card)
            .border(1.dp, palette.border, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun StatusTileCard(
    title: String,
    ok: Boolean,
    statusText: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(palette.card)
            .border(1.dp, palette.border, RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 13.dp)
    ) {
        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Spacer(Modifier.height(5.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (ok) palette.accentGreen else androidx.compose.ui.graphics.Color(0xFFFF453A))
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = statusText,
                color = if (ok) palette.accentGreen else androidx.compose.ui.graphics.Color(0xFFFF453A),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
