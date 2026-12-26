package com.langfansastronomy.dynamicisland.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.view.Choreographer
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import com.langfansastronomy.dynamicisland.data.CacheManager
import com.langfansastronomy.dynamicisland.data.CachedLyricInfo
import com.langfansastronomy.dynamicisland.data.PerformanceManager
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.langfansastronomy.dynamicisland.data.IslandUiConfig
import com.langfansastronomy.dynamicisland.data.Prefs
import com.langfansastronomy.dynamicisland.media.MediaDetector
import com.langfansastronomy.dynamicisland.media.MusicService
import com.langfansastronomy.dynamicisland.ui.components.SectionLabel
import com.langfansastronomy.dynamicisland.ui.components.SegmentedChoiceRow
import com.langfansastronomy.dynamicisland.ui.components.SettingActionRow
import com.langfansastronomy.dynamicisland.ui.components.SettingToggleRow
import com.langfansastronomy.dynamicisland.ui.components.SettingsCardGroup
import com.langfansastronomy.dynamicisland.ui.theme.IslandTypography
import com.langfansastronomy.dynamicisland.ui.theme.LocalPalette

private const val PAGE_MAIN = 0
private const val PAGE_DYNAMIC_ISLAND = 1
private const val PAGE_LYRICS = 2
private const val PAGE_DATA = 3
private const val PAGE_PERFORMANCE = 4
private const val PAGE_ABOUT = 5

@Composable
fun SettingsScreen(
    config: IslandUiConfig,
    musicServiceRunning: Boolean,
    hasOverlayPermission: Boolean,
    hasNotificationAccess: Boolean,
    onRequestOverlayPermission: () -> Unit,
    onToggleOverlay: (Boolean) -> Unit
) {
    var subPage by remember { mutableIntStateOf(PAGE_MAIN) }

    when (subPage) {
        PAGE_DYNAMIC_ISLAND -> DynamicIslandAndWidgetPage(
            config = config,
            hasOverlayPermission = hasOverlayPermission,
            onRequestOverlayPermission = onRequestOverlayPermission,
            onToggleOverlay = onToggleOverlay,
            onBack = { subPage = PAGE_MAIN }
        )
        PAGE_LYRICS -> LyricsSettingsPage(
            onBack = { subPage = PAGE_MAIN }
        )
        PAGE_DATA -> DataStoragePage(
            onBack = { subPage = PAGE_MAIN }
        )
        PAGE_PERFORMANCE -> PerformancePage(
            onBack = { subPage = PAGE_MAIN }
        )
        PAGE_ABOUT -> Column(Modifier.fillMaxSize().background(LocalPalette.current.background)) {
            Box(Modifier.padding(start = 16.dp, top = 16.dp)) { SubPageHeader(title = "Tentang", onBack = { subPage = PAGE_MAIN }) }
            AboutScreen()
        }
        else -> MainSettingsPage(
            config = config,
            musicServiceRunning = musicServiceRunning,
            hasOverlayPermission = hasOverlayPermission,
            hasNotificationAccess = hasNotificationAccess,
            onOpenDynamicIsland = { subPage = PAGE_DYNAMIC_ISLAND },
            onOpenLyrics = { subPage = PAGE_LYRICS },
            onOpenData = { subPage = PAGE_DATA },
            onOpenPerformance = { subPage = PAGE_PERFORMANCE },
            onOpenAbout = { subPage = PAGE_ABOUT },
            onRequestOverlayPermission = onRequestOverlayPermission,
            onToggleOverlay = onToggleOverlay
        )
    }
}

@Composable
private fun MainSettingsPage(
    config: IslandUiConfig,
    musicServiceRunning: Boolean,
    hasOverlayPermission: Boolean,
    hasNotificationAccess: Boolean,
    onOpenDynamicIsland: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenData: () -> Unit,
    onOpenPerformance: () -> Unit,
    onOpenAbout: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onToggleOverlay: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalPalette.current

    var searchQuery by remember { mutableStateOf("") }
    var showAppPicker by remember { mutableStateOf(false) }
    var detectionResult by remember { mutableStateOf<String?>(null) }

    val matches: (String) -> Boolean = { label ->
        searchQuery.isBlank() || label.contains(searchQuery, ignoreCase = true)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Pengaturan",
                    style = IslandTypography.Title,
                    color = palette.textPrimary,
                    modifier = Modifier.padding(top = 6.dp, bottom = 14.dp)
                )
                // Search bar pil abu-abu "Cari di pengaturan"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.card)
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Cari di pengaturan",
                                color = palette.textSecondary,
                                fontSize = 15.sp
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(color = palette.textPrimary, fontSize = 15.sp),
                            cursorBrush = SolidColor(palette.textPrimary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Grup utama ala iPhone / Auvalys
        item {
            SettingsCardGroup {
                if (matches("Dynamic Island dan widget Gaya Polos Kaca Warna")) {
                    SettingActionRow(
                        icon = Icons.Outlined.Home,
                        title = "Dynamic Island dan widget",
                        trailingText = if (config.mode == Prefs.MODE_LIQUID_GLASS) "Liquid Glass" else "Biasa",
                        onClick = onOpenDynamicIsland
                    )
                }
                if (matches("Lirik Susunan baris Duet Bahasa lain")) {
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingActionRow(
                        icon = Icons.Outlined.Info,
                        title = "Lirik",
                        onClick = onOpenLyrics
                    )
                }
                if (matches("Tampilan Tema Gelap Terang")) {
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingToggleRow(
                        icon = Icons.Outlined.Star,
                        title = "Tema Gelap",
                        subtitle = "Gaya iPhone gelap #1C1C1E",
                        checked = config.darkTheme,
                        onCheckedChange = { Prefs.setDarkTheme(context, it) }
                    )
                }
                if (matches("Data Penyimpanan Cache Lirik Gambar")) {
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingActionRow(
                        icon = Icons.Outlined.Info,
                        title = "Data",
                        trailingText = CacheManager.formatBytes(CacheManager.getStorageStats(context).totalUsedBytes),
                        onClick = onOpenData
                    )
                }
                if (matches("Performa Spek Hemat Seimbang Penuh Kustom Blur Tes ponsel")) {
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingActionRow(
                        icon = Icons.Outlined.Refresh,
                        title = "Performa",
                        trailingText = PerformanceManager.modeDisplayLabel(context),
                        onClick = onOpenPerformance
                    )
                }
                if (matches("Tentang Pembaruan Lapor Bug Admin warerdrop")) {
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingActionRow(
                        icon = Icons.Outlined.Info,
                        title = "Tentang & Lapor Bug",
                        trailingText = "v1.0.0",
                        onClick = onOpenAbout
                    )
                }
            }
        }

        // Notifikasi
        if (matches("Notifikasi Sembunyikan Isi Pesan Pilih Aplikasi")) {
            item {
                Column {
                    SectionLabel("Notifikasi")
                    SettingsCardGroup {
                        SegmentedChoiceRow(
                            title = "Mode Notifikasi",
                            options = listOf("Dynamic Island Saja", "Sistem Saja"),
                            selectedIndex = config.notifMode,
                            onSelect = { Prefs.setNotifMode(context, it) }
                        )
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        SettingToggleRow(
                            icon = Icons.Outlined.Lock,
                            title = "Sembunyikan Isi Pesan",
                            subtitle = "Tampilkan pengirim saja tanpa isi pesan",
                            checked = config.hideNotifContent,
                            onCheckedChange = { Prefs.setHideNotifContent(context, it) }
                        )
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        SettingActionRow(
                            icon = Icons.Outlined.Notifications,
                            title = "Pilih Aplikasi yang Boleh Tampil di Dynamic Island",
                            subtitle = if (Prefs.isAllowAllApps(context)) "Semua aplikasi aktif" else "${Prefs.getAllowedPackages(context).size} aplikasi dipilih",
                            onClick = { showAppPicker = true }
                        )
                    }
                }
            }
        }

        // Material Cair
        if (matches("Material Cair Pembiasan Tegangan Permukaan Opasitas Garis Tepi")) {
            item {
                var refract by remember { mutableIntStateOf(Prefs.getRefraction(context)) }
                var tension by remember { mutableIntStateOf(Prefs.getSurfaceTension(context)) }
                var opacity by remember { mutableIntStateOf(Prefs.getGlassOpacity(context)) }
                var borderT by remember { mutableIntStateOf(Prefs.getBorderWidthTenths(context)) }
                Column {
                    SectionLabel("Material Cair")
                    SettingsCardGroup {
                        SliderMetricRow("Pembiasan", "$refract%", refract.toFloat(), 0f..100f) {
                            refract = it.toInt(); Prefs.setRefraction(context, refract)
                        }
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        SliderMetricRow("Tegangan Permukaan", "$tension%", tension.toFloat(), 0f..100f) {
                            tension = it.toInt(); Prefs.setSurfaceTension(context, tension)
                        }
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        SliderMetricRow("Opasitas", "$opacity%", opacity.toFloat(), 20f..100f) {
                            opacity = it.toInt(); Prefs.setGlassOpacity(context, opacity)
                        }
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        SliderMetricRow("Garis Tepi Dynamic Island", "${borderT / 10f} dp", borderT.toFloat(), 0f..20f) {
                            borderT = it.toInt(); Prefs.setBorderWidthTenths(context, borderT)
                        }
                    }
                }
            }
        }

        // Geometri & Bentuk Kamera Depan
        if (matches("Geometri Geser Vertikal Horizontal Lebar Tinggi Kamera Punchhole Teardrop")) {
            item {
                var offY by remember { mutableIntStateOf(Prefs.getOffsetYDp(context)) }
                var offX by remember { mutableIntStateOf(Prefs.getOffsetXDp(context)) }
                var geoW by remember { mutableIntStateOf(Prefs.getExtraWidthDp(context)) }
                var geoH by remember { mutableIntStateOf(Prefs.getExtraHeightDp(context)) }
                var camShape by remember { mutableIntStateOf(Prefs.getCamShape(context)) }
                Column {
                    SectionLabel("Geometri")
                    SettingsCardGroup {
                        SliderMetricRow("Geser Vertikal", "$offY dp", offY.toFloat(), -40f..60f) {
                            offY = it.toInt(); Prefs.setOffsetYDp(context, offY)
                        }
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        SliderMetricRow("Geser Horizontal", "$offX dp", offX.toFloat(), -60f..60f) {
                            offX = it.toInt(); Prefs.setOffsetXDp(context, offX)
                        }
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        SliderMetricRow("Lebar", "$geoW dp", geoW.toFloat(), -40f..80f) {
                            geoW = it.toInt(); Prefs.setExtraWidthDp(context, geoW)
                        }
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        SliderMetricRow("Tinggi", "$geoH dp", geoH.toFloat(), -10f..40f) {
                            geoH = it.toInt(); Prefs.setExtraHeightDp(context, geoH)
                        }
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        SegmentedChoiceRow(
                            title = "Bentuk kamera depan",
                            options = listOf("Otomatis", "Punchhole", "Teardrop"),
                            selectedIndex = camShape,
                            onSelect = { camShape = it; Prefs.setCamShape(context, it) }
                        )
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        SettingActionRow(
                            icon = Icons.Outlined.Refresh,
                            title = "Reset ukuran & posisi",
                            onClick = {
                                Prefs.resetGeometry(context)
                                offY = 0; offX = 0; geoW = 0; geoH = 0; camShape = 0
                            }
                        )
                    }
                }
            }
        }

        // Pengaturan Animasi
        if (matches("Pengaturan Animasi Redaman Kekakuan Kecepatan Jeda iOS Bawaan Membal Lambat")) {
            item {
                var animPreset by remember { mutableIntStateOf(Prefs.getAnimPreset(context)) }
                var dampW by remember { mutableIntStateOf(Prefs.getDampW(context)) }
                var dampH by remember { mutableIntStateOf(Prefs.getDampH(context)) }
                var stiffW by remember { mutableIntStateOf(Prefs.getStiffW(context)) }
                var stiffH by remember { mutableIntStateOf(Prefs.getStiffH(context)) }
                var initVel by remember { mutableIntStateOf(Prefs.getInitVel(context)) }
                var hDelay by remember { mutableIntStateOf(Prefs.getHeightDelayMs(context)) }
                Column {
                    SectionLabel("Pengaturan Animasi")
                    SettingsCardGroup {
                        SegmentedChoiceRow(
                            title = "Atur gerak pil Dynamic Island",
                            options = listOf("iOS", "Bawaan", "Membal", "Lambat"),
                            selectedIndex = animPreset,
                            onSelect = {
                                animPreset = it
                                Prefs.setAnimPreset(context, it)
                                dampW = Prefs.getDampW(context); dampH = Prefs.getDampH(context)
                                stiffW = Prefs.getStiffW(context); stiffH = Prefs.getStiffH(context)
                            }
                        )
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        SliderMetricRow("Redaman Lebar", String.format("%.2f", dampW / 100f), dampW.toFloat(), 25f..100f) {
                            dampW = it.toInt(); Prefs.setDampW(context, dampW)
                        }
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        SliderMetricRow("Redaman Tinggi", String.format("%.2f", dampH / 100f), dampH.toFloat(), 25f..100f) {
                            dampH = it.toInt(); Prefs.setDampH(context, dampH)
                        }
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        SliderMetricRow("Kekakuan Lebar", "$stiffW", stiffW.toFloat(), 100f..800f) {
                            stiffW = it.toInt(); Prefs.setStiffW(context, stiffW)
                        }
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        SliderMetricRow("Kekakuan Tinggi", "$stiffH", stiffH.toFloat(), 100f..800f) {
                            stiffH = it.toInt(); Prefs.setStiffH(context, stiffH)
                        }
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        SliderMetricRow("Kecepatan Awal", "$initVel", initVel.toFloat(), 0f..100f) {
                            initVel = it.toInt(); Prefs.setInitVel(context, initVel)
                        }
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        SliderMetricRow("Jeda Tinggi", "$hDelay ms", hDelay.toFloat(), 0f..200f) {
                            hDelay = it.toInt(); Prefs.setHeightDelayMs(context, hDelay)
                        }
                    }
                }
            }
        }

        // Manajer Konfigurasi
        if (matches("Manajer Konfigurasi Ekspor Impor papan klip")) {
            item {
                Column {
                    SectionLabel("Manajer Konfigurasi")
                    SettingsCardGroup {
                        SettingActionRow(
                            icon = Icons.Outlined.Info,
                            title = "Ekspor ke papan klip",
                            subtitle = "Simpan semua pengaturan ke clipboard",
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("DynamicIslandConfig", Prefs.exportConfigJson(context)))
                                Toast.makeText(context, "Konfigurasi disalin ke papan klip", Toast.LENGTH_SHORT).show()
                            }
                        )
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        SettingActionRow(
                            icon = Icons.Outlined.Refresh,
                            title = "Impor dari papan klip",
                            subtitle = "Pulihkan pengaturan dari clipboard",
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = cm.primaryClip?.getItemAt(0)?.text?.toString() ?: ""
                                val ok = Prefs.importConfigJson(context, clip)
                                Toast.makeText(context, if (ok) "Konfigurasi berhasil dipulihkan" else "Clipboard tidak berisi konfigurasi valid", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }
        }

        // Layanan Musik
        if (matches("Layanan Musik Tampilkan Lirik Tes Deteksi Mulai Ulang")) {
            item {
                Column {
                    SectionLabel("Layanan Musik")
                    SettingsCardGroup {
                        SettingToggleRow(
                            icon = Icons.Outlined.PlayArrow,
                            title = "Layanan Musik",
                            subtitle = "Deteksi lagu dari Auvalys, Spotify, YouTube Music & lainnya",
                            checked = config.musicServiceEnabled,
                            onCheckedChange = { enabled ->
                                Prefs.setMusicServiceEnabled(context, enabled)
                                if (enabled) {
                                    MediaDetector.ensureMusicServiceRunning(context)
                                } else {
                                    context.stopService(Intent(context, MusicService::class.java))
                                }
                            }
                        )
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(if (musicServiceRunning) palette.accentGreen else Color(0xFFFF453A))
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = if (musicServiceRunning) "Layanan Berjalan" else "Layanan Berhenti",
                                    color = palette.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Normal
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.cardElevated)
                                    .clickable {
                                        context.stopService(Intent(context, MusicService::class.java))
                                        Prefs.setMusicServiceEnabled(context, true)
                                        MediaDetector.ensureMusicServiceRunning(context)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "Mulai Ulang Layanan",
                                    color = palette.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        SettingToggleRow(
                            icon = Icons.Outlined.CheckCircle,
                            title = "Tampilkan Lirik",
                            subtitle = "Menampilkan lirik dari platform yang memutar lagu",
                            checked = config.lyricsEnabled,
                            onCheckedChange = { Prefs.setLyricsEnabled(context, it) }
                        )
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        SettingActionRow(
                            icon = Icons.Outlined.Search,
                            title = "Tes Deteksi",
                            subtitle = "Periksa lagu yang sedang diputar sekarang",
                            onClick = { detectionResult = MediaDetector.testDetection(context) }
                        )
                    }
                }
            }
        }

        // Izin Sistem
        if (matches("Izin Overlay Akses Notifikasi")) {
            item {
                Column {
                    SectionLabel("Izin & Overlay")
                    SettingsCardGroup {
                        SettingToggleRow(
                            icon = Icons.Outlined.Settings,
                            title = "Tampilkan Dynamic Island di Aplikasi Lain",
                            subtitle = if (hasOverlayPermission) "Izin overlay aktif" else "Izin diperlukan",
                            checked = config.overlayEnabled && hasOverlayPermission,
                            onCheckedChange = onToggleOverlay
                        )
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        SettingActionRow(
                            icon = Icons.Outlined.Settings,
                            title = "Izin Tampil di Atas Aplikasi Lain",
                            trailingText = if (hasOverlayPermission) "Aktif" else "Berikan",
                            onClick = onRequestOverlayPermission
                        )
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        SettingActionRow(
                            icon = Icons.Outlined.Notifications,
                            title = "Akses Notifikasi",
                            trailingText = if (hasNotificationAccess) "Aktif" else "Berikan",
                            onClick = {
                                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAppPicker) {
        AppFilterDialog(onDismiss = { showAppPicker = false })
    }

    if (detectionResult != null) {
        AlertDialog(
            onDismissRequest = { detectionResult = null },
            title = { Text("Hasil Tes Deteksi") },
            text = { Text(detectionResult ?: "") },
            confirmButton = {
                TextButton(onClick = { detectionResult = null }) { Text("Tutup") }
            }
        )
    }
}

@Composable
private fun DynamicIslandAndWidgetPage(
    config: IslandUiConfig,
    hasOverlayPermission: Boolean,
    onRequestOverlayPermission: () -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalPalette.current

    var stylePreset by remember { mutableIntStateOf(Prefs.getIslandStylePreset(context)) }
    var readyTheme by remember { mutableIntStateOf(Prefs.getReadyTheme(context)) }
    var coverShape by remember { mutableStateOf(Prefs.getCoverShape(context)) }
    var touchAction by remember { mutableStateOf(Prefs.getTouchAction(context)) }
    var infoMsg by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BackCircleButton(onClick = onBack)
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "Dynamic Island dan widget",
                    color = palette.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Preview kapsul atas ala screenshot 3
        item {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF151E26)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(146.dp)
                            .height(34.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (stylePreset in listOf(Prefs.STYLE_BLACK, Prefs.STYLE_WHITE, Prefs.STYLE_AUTO))
                                    Color.Black else Color(0xCC161A20)
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF3A7BD5))
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Ketuk kapsul untuk membuka kartu",
                    color = palette.textSecondary,
                    fontSize = 13.sp
                )
            }
        }

        // Dynamic Island ON/OFF + Izin Android Berikan
        item {
            SettingsCardGroup {
                SettingToggleRow(
                    icon = Icons.Outlined.Home,
                    title = "Dynamic Island",
                    subtitle = "Lagu tampil di atas aplikasi lain",
                    checked = config.overlayEnabled && hasOverlayPermission,
                    onCheckedChange = onToggleOverlay
                )
                HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                SettingActionRow(
                    icon = Icons.Outlined.CheckCircle,
                    title = "Izin Android",
                    trailingText = if (hasOverlayPermission) "Aktif" else "Berikan",
                    onClick = onRequestOverlayPermission
                )
            }
        }

        // Gaya: Polos / Kaca / Warna
        item {
            Column {
                SectionLabel("Gaya")
                SettingsCardGroup {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("Polos", color = palette.textSecondary, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            StyleChipOption("Hitam", stylePreset == Prefs.STYLE_BLACK, Color.Black, Modifier.weight(1f)) {
                                stylePreset = Prefs.STYLE_BLACK
                                Prefs.setIslandStylePreset(context, Prefs.STYLE_BLACK)
                            }
                            StyleChipOption("Putih", stylePreset == Prefs.STYLE_WHITE, Color.White, Modifier.weight(1f)) {
                                stylePreset = Prefs.STYLE_WHITE
                                Prefs.setIslandStylePreset(context, Prefs.STYLE_WHITE)
                            }
                            StyleChipOption("Otomatis", stylePreset == Prefs.STYLE_AUTO, Color(0xFF2C2C2E), Modifier.weight(1f)) {
                                stylePreset = Prefs.STYLE_AUTO
                                Prefs.setIslandStylePreset(context, Prefs.STYLE_AUTO)
                            }
                        }

                        Text("Kaca", color = palette.textSecondary, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            StyleChipOption("Buram", stylePreset == Prefs.STYLE_GLASS_BLUR, Color(0xFF242930), Modifier.weight(1f)) {
                                stylePreset = Prefs.STYLE_GLASS_BLUR
                                Prefs.setIslandStylePreset(context, Prefs.STYLE_GLASS_BLUR)
                            }
                            StyleChipOption("Bening", stylePreset == Prefs.STYLE_GLASS_CLEAR, Color(0xFF1A222B), Modifier.weight(1f)) {
                                stylePreset = Prefs.STYLE_GLASS_CLEAR
                                Prefs.setIslandStylePreset(context, Prefs.STYLE_GLASS_CLEAR)
                            }
                        }

                        Text("Warna", color = palette.textSecondary, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            StyleChipOption("Sampul", stylePreset == Prefs.STYLE_COLOR_COVER, Color(0xFF1F303D), Modifier.weight(1f)) {
                                stylePreset = Prefs.STYLE_COLOR_COVER
                                Prefs.setIslandStylePreset(context, Prefs.STYLE_COLOR_COVER)
                            }
                            StyleChipOption("Gradasi", stylePreset == Prefs.STYLE_COLOR_GRADIENT, Color(0xFF26333F), Modifier.weight(1f)) {
                                stylePreset = Prefs.STYLE_COLOR_GRADIENT
                                Prefs.setIslandStylePreset(context, Prefs.STYLE_COLOR_GRADIENT)
                            }
                        }
                    }
                }
            }
        }

        // Siap pakai: Malam, Siang, Embun, Kristal, Senja
        item {
            Column {
                SectionLabel("Siap pakai")
                SettingsCardGroup {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val presets = listOf("Malam", "Siang", "Embun", "Kristal", "Senja")
                        presets.forEachIndexed { idx, label ->
                            val selected = readyTheme == idx
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) Color(0xFF2C2C2E) else Color.Transparent)
                                    .clickable {
                                        readyTheme = idx
                                        Prefs.setReadyTheme(context, idx)
                                        stylePreset = Prefs.getIslandStylePreset(context)
                                    }
                                    .padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when (idx) {
                                                0 -> Color.Black
                                                1 -> Color.White
                                                2 -> Color(0xFF2B343B)
                                                3 -> Color(0xFF394B59)
                                                else -> Color(0xFF4A3D31)
                                            }
                                        )
                                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(label, color = palette.textPrimary, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Atur
        item {
            Column {
                SectionLabel("Atur")
                SettingsCardGroup {
                    SettingActionRow(Icons.Outlined.Star, "Warna dan cahaya") {
                        Prefs.setIslandMode(
                            context,
                            if (config.mode == Prefs.MODE_LIQUID_GLASS) Prefs.MODE_CLASSIC else Prefs.MODE_LIQUID_GLASS
                        )
                        infoMsg = "Mode cahaya Dynamic Island diubah"
                    }
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingActionRow(Icons.Outlined.Home, "Kapsul") {
                        val nextPos = (config.position + 1) % 3
                        Prefs.setIslandPosition(context, nextPos)
                    }
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingActionRow(Icons.Outlined.Info, "Kartu", trailingText = "Kartu") {
                        infoMsg = "Menampilkan kartu saat kapsul diketuk"
                    }
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingActionRow(Icons.Outlined.Star, "Sampul", trailingText = coverShape) {
                        coverShape = if (coverShape == "Kotak") "Bulat" else "Kotak"
                        Prefs.setCoverShape(context, coverShape)
                    }
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingActionRow(
                        Icons.Outlined.Settings,
                        "Letak dan ukuran",
                        trailingText = when (config.size) {
                            Prefs.SIZE_SMALL -> "Kecil"
                            Prefs.SIZE_LARGE -> "Besar"
                            else -> "Sedang"
                        }
                    ) {
                        Prefs.setIslandSize(context, (config.size + 1) % 3)
                    }
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingActionRow(Icons.Outlined.PlayArrow, "Sentuhan", trailingText = touchAction) {
                        touchAction = if (touchAction == "Buka kartu") "Putar / Jeda" else "Buka kartu"
                        Prefs.setTouchAction(context, touchAction)
                    }
                }
                Spacer(Modifier.height(12.dp))
                SettingsCardGroup {
                    SettingActionRow(Icons.Outlined.Refresh, "Atur ulang Dynamic Island") {
                        Prefs.resetDynamicIsland(context)
                        stylePreset = Prefs.getIslandStylePreset(context)
                        readyTheme = Prefs.getReadyTheme(context)
                        coverShape = Prefs.getCoverShape(context)
                        touchAction = Prefs.getTouchAction(context)
                        infoMsg = "Pengaturan Dynamic Island dikembalikan ke bawaan"
                    }
                }
            }
        }

        // Widget
        item {
            Column {
                SectionLabel("Widget")
                SettingsCardGroup {
                    SettingActionRow(Icons.Outlined.Settings, "Tambah widget") {
                        infoMsg = "Tekan lama layar utama HP untuk menambahkan widget Dynamic Island"
                    }
                }
            }
        }
    }

    if (infoMsg != null) {
        AlertDialog(
            onDismissRequest = { infoMsg = null },
            title = { Text("Dynamic Island") },
            text = { Text(infoMsg ?: "") },
            confirmButton = {
                TextButton(onClick = { infoMsg = null }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun LyricsSettingsPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalPalette.current

    var lyricSource by remember { mutableStateOf(Prefs.getLyricSource(context)) }
    var lyricOffsetSec by remember { mutableFloatStateOf(Prefs.getLyricOffsetMs(context) / 1000f) }
    var align by remember { mutableIntStateOf(Prefs.getLyricAlign(context)) }
    var duetSplit by remember { mutableStateOf(Prefs.isLyricDuetSplit(context)) }
    var fontScale by remember { mutableFloatStateOf(Prefs.getLyricFontScale(context)) }
    var spacing by remember { mutableIntStateOf(Prefs.getLyricSpacing(context)) }
    var followLine by remember { mutableStateOf(Prefs.isLyricFollowLine(context)) }
    var dimOthers by remember { mutableStateOf(Prefs.isLyricDimOthers(context)) }
    var dotsOnPause by remember { mutableStateOf(Prefs.isLyricDotsOnPause(context)) }
    var tapToSeek by remember { mutableStateOf(Prefs.isLyricTapToSeek(context)) }
    var fullScreen by remember { mutableStateOf(Prefs.isLyricFullScreen(context)) }
    var coverMode by remember { mutableStateOf(Prefs.getLyricOnCoverMode(context)) }
    var lockScreen by remember { mutableStateOf(Prefs.isLyricLockScreen(context)) }
    var showLangDialog by remember { mutableStateOf(false) }

    val textAlign = when (align) {
        1 -> TextAlign.Center
        2 -> TextAlign.End
        else -> TextAlign.Start
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BackCircleButton(onClick = onBack)
                Spacer(Modifier.width(12.dp))
                Text("Lirik", color = palette.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Preview 3 baris ala screenshot 5
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.card)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(
                    when (spacing) {
                        0 -> 4.dp
                        2 -> 12.dp
                        else -> 8.dp
                    }
                )
            ) {
                Text(
                    text = "Lampu turun pelan-pelan",
                    color = Color.White,
                    fontSize = (20f * fontScale).sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = textAlign,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Suara kamu tiba di baris ini",
                    color = if (dimOthers) palette.textSecondary else Color.White.copy(alpha = 0.75f),
                    fontSize = (18f * fontScale).sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = textAlign,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Aku jawab dari seberang",
                    color = if (dimOthers) palette.textSecondary.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.75f),
                    fontSize = (18f * fontScale).sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = if (duetSplit) TextAlign.End else textAlign,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Sumber platform lirik (bisa ganti kalau lirik dari platform A kurang pas)
        item {
            Column {
                SectionLabel("Sumber lirik")
                SettingsCardGroup {
                    val sources = listOf(
                        Prefs.LYRIC_SRC_AUTO to "Otomatis (Semua Platform)",
                        Prefs.LYRIC_SRC_PLAYER to "Pemutar (Auvalys / Spotify / YT)",
                        Prefs.LYRIC_SRC_LRCLIB to "LRCLIB (Disarankan · Default)",
                        Prefs.LYRIC_SRC_NETEASE to "Netease (Sinkron + Asia)",
                        Prefs.LYRIC_SRC_LYRICSOVH to "Lyrics.ovh (Teks)"
                    )
                    sources.forEachIndexed { idx, (code, label) ->
                        if (idx > 0) HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        val selected = lyricSource == code
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    lyricSource = code
                                    Prefs.setLyricSource(context, code)
                                    MediaDetector.reloadLyrics(context)
                                }
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(label, color = palette.textPrimary, fontSize = 14.sp)
                            Text(
                                text = if (selected) "✓" else "",
                                color = palette.accentGreen,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Sinkronisasi Waktu Lirik (geser cepat/lambat untuk LRCLIB)
        item {
            Column {
                SectionLabel("Sinkronisasi waktu lirik")
                SettingsCardGroup {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Geser waktu lirik",
                                color = palette.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = String.format("%+.1f dtk", lyricOffsetSec),
                                color = Color(0xFF34C759),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Geser ke kanan (+) kalau lirik terlambat, ke kiri (-) kalau kecepatan.",
                            color = palette.textSecondary,
                            fontSize = 12.sp
                        )
                        Slider(
                            value = lyricOffsetSec,
                            onValueChange = {
                                val snapped = kotlin.math.round(it * 10f) / 10f
                                lyricOffsetSec = snapped
                                Prefs.setLyricOffsetMs(context, (snapped * 1000f).toLong())
                            },
                            valueRange = -5f..5f
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(-0.5f to "-0.5d", 0f to "Reset", 0.5f to "+0.5d").forEach { (delta, lbl) ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.cardElevated)
                                        .clickable {
                                            val next = if (delta == 0f) 0f else (lyricOffsetSec + delta).coerceIn(-5f, 5f)
                                            val snapped = kotlin.math.round(next * 10f) / 10f
                                            lyricOffsetSec = snapped
                                            Prefs.setLyricOffsetMs(context, (snapped * 1000f).toLong())
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(lbl, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Susunan baris + Duet + Slider + Rapat/Sedang/Lega
        item {
            SettingsCardGroup {
                SegmentedChoiceRow(
                    title = "Susunan baris",
                    options = listOf("Rata kiri", "Di tengah", "Rata kanan"),
                    selectedIndex = align,
                    onSelect = {
                        align = it
                        Prefs.setLyricAlign(context, it)
                    }
                )
                HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                SettingToggleRow(
                    icon = Icons.Outlined.Info,
                    title = "Duet di dua sisi",
                    subtitle = "Penyanyi kedua pindah ke kanan",
                    checked = duetSplit,
                    onCheckedChange = {
                        duetSplit = it
                        Prefs.setLyricDuetSplit(context, it)
                    }
                )
                HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("A", color = palette.textSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Slider(
                        value = fontScale,
                        onValueChange = {
                            fontScale = it
                            Prefs.setLyricFontScale(context, it)
                        },
                        valueRange = 0.8f..1.3f,
                        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White),
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
                    )
                    Text("A", color = palette.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                SegmentedChoiceRow(
                    title = "Jarak baris",
                    options = listOf("Rapat", "Sedang", "Lega"),
                    selectedIndex = spacing,
                    onSelect = {
                        spacing = it
                        Prefs.setLyricSpacing(context, it)
                    }
                )
            }
        }

        // Saat lagu berjalan
        item {
            Column {
                SectionLabel("Saat lagu berjalan")
                SettingsCardGroup {
                    SettingToggleRow(
                        icon = Icons.Outlined.PlayArrow,
                        title = "Ikuti baris yang dinyanyikan",
                        subtitle = "Mati: lirik diam di tempat kamu menggulirnya",
                        checked = followLine,
                        onCheckedChange = {
                            followLine = it
                            Prefs.setLyricFollowLine(context, it)
                        }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingToggleRow(
                        icon = Icons.Outlined.Star,
                        title = "Baris lain dibuat samar",
                        subtitle = "Baris yang tidak aktif dibuat lebih redup",
                        checked = dimOthers,
                        onCheckedChange = {
                            dimOthers = it
                            Prefs.setLyricDimOthers(context, it)
                        }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingToggleRow(
                        icon = Icons.Outlined.Info,
                        title = "Titik saat jeda",
                        subtitle = "Tanda lagu masih jalan saat tidak ada yang dinyanyikan",
                        checked = dotsOnPause,
                        onCheckedChange = {
                            dotsOnPause = it
                            Prefs.setLyricDotsOnPause(context, it)
                        }
                    )
                }
            }
        }

        // Sentuhan dan layar
        item {
            Column {
                SectionLabel("Sentuhan dan layar")
                SettingsCardGroup {
                    SettingToggleRow(
                        icon = Icons.Outlined.CheckCircle,
                        title = "Ketuk baris untuk putar dari situ",
                        subtitle = "Hanya baris yang punya waktu",
                        checked = tapToSeek,
                        onCheckedChange = {
                            tapToSeek = it
                            Prefs.setLyricTapToSeek(context, it)
                        }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingToggleRow(
                        icon = Icons.Outlined.Settings,
                        title = "Layar penuh tanpa bilah status",
                        subtitle = "Jam dan ikon di atas ikut disembunyikan",
                        checked = fullScreen,
                        onCheckedChange = {
                            fullScreen = it
                            Prefs.setLyricFullScreen(context, it)
                        }
                    )
                }
            }
        }

        // Bahasa lain
        item {
            SettingsCardGroup {
                SettingActionRow(
                    icon = Icons.Outlined.Info,
                    title = "Bahasa lain",
                    subtitle = "Aksara untuk huruf Latin dan layanan terjemahan",
                    onClick = { showLangDialog = true }
                )
            }
        }

        // Di luar layar lirik
        item {
            Column {
                SectionLabel("Di luar layar lirik")
                SettingsCardGroup {
                    SettingActionRow(
                        icon = Icons.Outlined.Info,
                        title = "Kata di sampul",
                        subtitle = "Lirik yang sedang dinyanyikan, di kaki sampul.",
                        trailingText = coverMode,
                        onClick = {
                            coverMode = if (coverMode == "Baris sekarang") "Mati" else "Baris sekarang"
                            Prefs.setLyricOnCoverMode(context, coverMode)
                        }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingToggleRow(
                        icon = Icons.Outlined.Lock,
                        title = "Lirik saat ponsel terkunci",
                        subtitle = "Tampil di atas layar kunci selama musik diputar",
                        checked = lockScreen,
                        onCheckedChange = {
                            lockScreen = it
                            Prefs.setLyricLockScreen(context, it)
                        }
                    )
                }
            }
        }
    }

    if (showLangDialog) {
        LyricLanguageDialog(onDismiss = { showLangDialog = false })
    }
}

@Composable
private fun LyricLanguageDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var lang by remember { mutableStateOf(Prefs.getLyricLanguage(context)) }
    var romanize by remember { mutableStateOf(Prefs.isLyricRomanize(context)) }
    var translate by remember { mutableStateOf(Prefs.isLyricTranslate(context)) }
    val langs = listOf("Indonesia", "English", "Jepang", "Korea")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bahasa lain", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pilih bahasa tampilan lirik:", fontSize = 13.sp, color = Color.Gray)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    langs.forEach { item ->
                        val sel = lang == item
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (sel) Color(0xFF34C759) else Color(0xFF2C2C2E))
                                .clickable {
                                    lang = item
                                    Prefs.setLyricLanguage(context, item)
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(item, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            romanize = !romanize
                            Prefs.setLyricRomanize(context, romanize)
                        }
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = romanize, onCheckedChange = {
                        romanize = it
                        Prefs.setLyricRomanize(context, it)
                    })
                    Text("Ubah aksara Jepang/Korea ke Latin (Romaji)", fontSize = 13.sp)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            translate = !translate
                            Prefs.setLyricTranslate(context, translate)
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = translate, onCheckedChange = {
                        translate = it
                        Prefs.setLyricTranslate(context, it)
                    })
                    Text("Aktifkan layanan terjemahan platform", fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Selesai") }
        }
    )
}

@Composable
private fun StyleChipOption(
    label: String,
    selected: Boolean,
    swatch: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF141619))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) Color.White else palette.border,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(54.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(swatch)
                .border(0.8.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
        )
        Spacer(Modifier.height(6.dp))
        Text(label, color = palette.textPrimary, fontSize = 12.sp)
    }
}

@Composable
private fun BackCircleButton(onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(palette.card)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text("‹", color = palette.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun AppFilterDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val pm = context.packageManager

    val installedApps = remember {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .map { info ->
                val pkg = info.activityInfo.packageName
                val label = info.loadLabel(pm).toString()
                pkg to label
            }
            .distinctBy { it.first }
            .filter { it.first != context.packageName }
            .sortedBy { it.second.lowercase() }
    }

    var allowAll by remember { mutableStateOf(Prefs.isAllowAllApps(context)) }
    var selected by remember { mutableStateOf(Prefs.getAllowedPackages(context)) }
    var query by remember { mutableStateOf("") }

    val filtered = remember(query, installedApps) {
        if (query.isBlank()) installedApps
        else installedApps.filter { it.second.contains(query, true) || it.first.contains(query, true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Aplikasi", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            allowAll = !allowAll
                            Prefs.setAllowAllApps(context, allowAll)
                        }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = allowAll,
                        onCheckedChange = {
                            allowAll = it
                            Prefs.setAllowAllApps(context, it)
                        }
                    )
                    Text("Izinkan semua aplikasi", fontWeight = FontWeight.Medium)
                }

                if (!allowAll) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Cari aplikasi...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        items(filtered, key = { it.first }) { (pkg, label) ->
                            val isChecked = selected.contains(pkg)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val next = selected.toMutableSet()
                                        if (isChecked) next.remove(pkg) else next.add(pkg)
                                        selected = next
                                        Prefs.setAllowedPackages(context, next)
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        val next = selected.toMutableSet()
                                        if (checked) next.add(pkg) else next.remove(pkg)
                                        selected = next
                                        Prefs.setAllowedPackages(context, next)
                                    }
                                )
                                Column {
                                    Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                    Text(pkg, fontSize = 11.sp, color = Color.Gray)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Selesai") }
        }
    )
}


@Composable
private fun DataStoragePage(onBack: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalPalette.current

    var stats by remember { mutableStateOf(CacheManager.getStorageStats(context)) }
    var savePlayedLyrics by remember { mutableStateOf(Prefs.isCacheLyricsEnabled(context)) }
    var lyricsLimitMb by remember { mutableFloatStateOf(Prefs.getLyricsCacheLimitMb(context).toFloat()) }
    var artLimitMb by remember { mutableFloatStateOf(Prefs.getArtCacheLimitMb(context).toFloat()) }
    var showSavedLyricsDialog by remember { mutableStateOf(false) }
    var cachedList by remember { mutableStateOf<List<CachedLyricInfo>>(emptyList()) }

    val totalLimitBytes = ((lyricsLimitMb + artLimitMb) * 1024f * 1024f).coerceAtLeast(1f)
    val lyricsFrac = (stats.lyricsBytes / totalLimitBytes).coerceIn(0f, 1f)
    val artFrac = (stats.artBytes / totalLimitBytes).coerceIn(0f, 1f - lyricsFrac)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            SubPageHeader(title = "Data", onBack = onBack)
        }

        // Card Penyimpanan ala Auvalys
        item {
            SettingsCardGroup {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Penyimpanan", color = palette.textSecondary, fontSize = 13.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${CacheManager.formatBytes(stats.totalUsedBytes)} dipakai Dynamic Island",
                        color = palette.textPrimary,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))
                    // Progress bar tersegmentasi
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFF2C2C2E))
                    ) {
                        if (lyricsFrac > 0.01f) {
                            Box(
                                modifier = Modifier
                                    .weight(lyricsFrac)
                                    .height(8.dp)
                                    .background(Color(0xFF0A84FF))
                            )
                        }
                        if (artFrac > 0.01f) {
                            Box(
                                modifier = Modifier
                                    .weight(artFrac)
                                    .height(8.dp)
                                    .background(Color(0xFF8E8E93))
                            )
                        }
                        val rem = (1f - lyricsFrac - artFrac).coerceAtLeast(0.01f)
                        Box(modifier = Modifier.weight(rem).height(8.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    StorageLegendRow(dotColor = Color(0xFF0A84FF), label = "Lirik tersimpan", value = CacheManager.formatBytes(stats.lyricsBytes))
                    Spacer(Modifier.height(6.dp))
                    StorageLegendRow(dotColor = Color(0xFF8E8E93), label = "Gambar sampul", value = CacheManager.formatBytes(stats.artBytes))
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "${CacheManager.formatBytes(stats.freePhoneBytes)} kosong di ponsel",
                        color = palette.textSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Simpanan sementara
        item {
            Column {
                SectionLabel("Simpanan sementara")
                SettingsCardGroup {
                    SettingActionRow(
                        icon = Icons.Outlined.Info,
                        title = "Lihat lirik tersimpan",
                        trailingText = "${stats.cachedLyricsCount} lagu",
                        onClick = {
                            cachedList = CacheManager.listCachedLyrics(context)
                            showSavedLyricsDialog = true
                        }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingToggleRow(
                        icon = Icons.Outlined.CheckCircle,
                        title = "Simpan lirik yang diputar",
                        subtitle = "Tampil cepat saat offline tanpa muat ulang",
                        checked = savePlayedLyrics,
                        onCheckedChange = {
                            savePlayedLyrics = it
                            Prefs.setCacheLyricsEnabled(context, it)
                        }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Batas lirik", color = palette.textPrimary, fontSize = 15.sp)
                            Text("${lyricsLimitMb.toInt()} MB", color = palette.textSecondary, fontSize = 14.sp)
                        }
                        Slider(
                            value = lyricsLimitMb,
                            onValueChange = { lyricsLimitMb = it },
                            onValueChangeFinished = { Prefs.setLyricsCacheLimitMb(context, lyricsLimitMb.toInt()) },
                            valueRange = 10f..200f,
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White)
                        )
                        Text(
                            text = "${CacheManager.formatBytes(stats.lyricsBytes)} / ${lyricsLimitMb.toInt()} MB",
                            color = palette.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Batas gambar", color = palette.textPrimary, fontSize = 15.sp)
                            Text("${artLimitMb.toInt()} MB", color = palette.textSecondary, fontSize = 14.sp)
                        }
                        Slider(
                            value = artLimitMb,
                            onValueChange = { artLimitMb = it },
                            onValueChangeFinished = { Prefs.setArtCacheLimitMb(context, artLimitMb.toInt()) },
                            valueRange = 10f..300f,
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White)
                        )
                        Text(
                            text = "${CacheManager.formatBytes(stats.artBytes)} / ${artLimitMb.toInt()} MB",
                            color = palette.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // Kosongkan
        item {
            Column {
                SectionLabel("Kosongkan")
                SettingsCardGroup {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                CacheManager.clearLyricsCache(context)
                                stats = CacheManager.getStorageStats(context)
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.iconSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Text("Kosongkan simpanan lirik", color = Color(0xFFFF453A), fontSize = 15.sp)
                    }
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                CacheManager.clearArtCache(context)
                                stats = CacheManager.getStorageStats(context)
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.iconSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Text("Kosongkan gambar", color = Color(0xFFFF453A), fontSize = 15.sp)
                    }
                }
            }
        }
    }

    if (showSavedLyricsDialog) {
        AlertDialog(
            onDismissRequest = { showSavedLyricsDialog = false },
            title = { Text("Lirik tersimpan (${cachedList.size})") },
            text = {
                if (cachedList.isEmpty()) {
                    Text("Belum ada lirik di simpanan sementara. Putar lagu agar lirik otomatis tersimpan.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(cachedList, key = { it.fileName }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text(
                                        "${item.artist.ifBlank { "-" }} · ${item.source} · ${CacheManager.formatBytes(item.sizeBytes)}",
                                        color = Color.Gray,
                                        fontSize = 11.sp
                                    )
                                }
                                TextButton(onClick = {
                                    CacheManager.deleteCachedLyric(context, item.fileName)
                                    cachedList = CacheManager.listCachedLyrics(context)
                                    stats = CacheManager.getStorageStats(context)
                                }) {
                                    Text("Hapus", color = Color(0xFFFF453A), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSavedLyricsDialog = false }) { Text("Tutup") }
            }
        )
    }
}

@Composable
private fun StorageLegendRow(dotColor: Color, label: String, value: String) {
    val palette = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(Modifier.width(10.dp))
        Text(label, color = palette.textPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, color = palette.textSecondary, fontSize = 14.sp)
    }
}

@Composable
private fun PerformancePage(onBack: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalPalette.current

    val specs = remember { PerformanceManager.detectSpecs(context) }
    var perfMode by remember { mutableIntStateOf(Prefs.getPerfMode(context)) }
    var effects by remember { mutableStateOf(PerformanceManager.resolveEffectiveEffects(context)) }
    var showModeDialog by remember { mutableStateOf(false) }
    var showImageQualityDialog by remember { mutableStateOf(false) }

    // State Tes Ponsel 3 detik
    var isTesting by remember { mutableStateOf(false) }
    var testProgress by remember { mutableFloatStateOf(0f) }
    var testResultText by remember { mutableStateOf<String?>(null) }
    var testRecommendedTier by remember { mutableIntStateOf(specs.recommendedTier) }

    if (isTesting) {
        DisposableEffect(Unit) {
            var running = true
            var frameCount = 0
            var slowFrames = 0
            var lastNs = 0L
            val cb = object : Choreographer.FrameCallback {
                override fun doFrame(frameTimeNanos: Long) {
                    if (!running) return
                    if (lastNs != 0L) {
                        val dtMs = (frameTimeNanos - lastNs) / 1_000_000.0
                        frameCount++
                        if (dtMs > 20.0) slowFrames++
                    }
                    lastNs = frameTimeNanos
                    Choreographer.getInstance().postFrameCallback(this)
                }
            }
            Choreographer.getInstance().postFrameCallback(cb)
            onDispose {
                running = false
                Choreographer.getInstance().removeFrameCallback(cb)
            }
        }
        LaunchedEffect(Unit) {
            val steps = 30
            for (i in 1..steps) {
                delay(100)
                testProgress = i / steps.toFloat()
            }
            isTesting = false
            val rec = specs.recommendedTier
            testRecommendedTier = rec
            val ramGb = String.format("%.1f GB", specs.totalRamMb / 1024.0)
            testResultText = "Spek terdeteksi: RAM $ramGb · ${specs.cpuCores} Core · ${specs.maxRefreshHz} Hz · ${specs.androidVersionLabel}. Mode paling pas untuk HP ini: ${PerformanceManager.tierLabel(rec)}."
        }
    }

    val refreshEffects: () -> Unit = {
        perfMode = Prefs.getPerfMode(context)
        effects = PerformanceManager.resolveEffectiveEffects(context)
    }

    val canBlur = specs.sdkInt >= Build.VERSION_CODES.S
    val canLens = specs.sdkInt >= Build.VERSION_CODES.TIRAMISU
    val canHighHz = specs.maxRefreshHz > 65

    val effectStates = listOf(
        effects.glassBlur,
        effects.glassLens,
        effects.lyricBlur,
        effects.movingCover,
        effects.smoothAnim,
        effects.highRefreshRate,
        effects.imageQuality > 0
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            SubPageHeader(title = "Performa", onBack = onBack)
        }

        // Visual 7 Efek Aktif ala Auvalys
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF202A28), Color(0xFF141819))
                        )
                    )
                    .padding(16.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        effectStates.forEachIndexed { idx, active ->
                            val barHeight = (38 + idx * 5).dp
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(26.dp)
                                        .height(barHeight)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (active) Color(0x5534C759) else Color(0x28FFFFFF)),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(if (active) Color(0xFF34C759) else Color(0x44FFFFFF))
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "${effects.activeCount} dari 7 efek aktif",
                        color = Color(0xB3FFFFFF),
                        fontSize = 12.sp
                    )
                    Text(
                        text = "RAM ${String.format("%.1f GB", specs.totalRamMb / 1024.0)} · ${specs.androidVersionLabel} · ${specs.maxRefreshHz} Hz",
                        color = Color(0x80FFFFFF),
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Mode
        item {
            Column {
                SectionLabel("Mode")
                SettingsCardGroup {
                    SettingActionRow(
                        icon = Icons.Outlined.Settings,
                        title = "Mode performa",
                        trailingText = PerformanceManager.modeDisplayLabel(context),
                        onClick = { showModeDialog = true }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingActionRow(
                        icon = Icons.Outlined.Refresh,
                        title = "Tes ponsel",
                        subtitle = if (isTesting) "Menguji kelancaran layar..." else "Uji kelancaran selama 3 detik",
                        onClick = { if (!isTesting) isTesting = true }
                    )
                    if (isTesting) {
                        LinearProgressIndicator(
                            progress = { testProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            color = palette.accentGreen,
                            trackColor = Color(0xFF2C2C2E)
                        )
                    }
                }
            }
        }

        // Rincian
        item {
            Column {
                SectionLabel("Rincian")
                SettingsCardGroup {
                    SettingToggleRow(
                        icon = Icons.Outlined.Star,
                        title = "Kaca buram",
                        subtitle = if (canBlur) null else "Perlu Android 12",
                        checked = effects.glassBlur,
                        enabled = canBlur,
                        onCheckedChange = {
                            PerformanceManager.copyCurrentToCustomIfNeeded(context)
                            Prefs.setPerfGlassBlur(context, it)
                            refreshEffects()
                        }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingToggleRow(
                        icon = Icons.Outlined.Info,
                        title = "Lensa kaca",
                        subtitle = if (canLens) null else "Perlu Android 13",
                        checked = effects.glassLens,
                        enabled = canLens,
                        onCheckedChange = {
                            PerformanceManager.copyCurrentToCustomIfNeeded(context)
                            Prefs.setPerfGlassLens(context, it)
                            refreshEffects()
                        }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingToggleRow(
                        icon = Icons.Outlined.Info,
                        title = "Blur baris lirik",
                        subtitle = if (canBlur) null else "Perlu Android 12",
                        checked = effects.lyricBlur,
                        enabled = canBlur,
                        onCheckedChange = {
                            PerformanceManager.copyCurrentToCustomIfNeeded(context)
                            Prefs.setPerfLyricBlur(context, it)
                            refreshEffects()
                        }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingToggleRow(
                        icon = Icons.Outlined.PlayArrow,
                        title = "Sampul bergerak",
                        checked = effects.movingCover,
                        onCheckedChange = {
                            PerformanceManager.copyCurrentToCustomIfNeeded(context)
                            Prefs.setPerfMovingCover(context, it)
                            refreshEffects()
                        }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingToggleRow(
                        icon = Icons.Outlined.Refresh,
                        title = "Animasi halus",
                        checked = effects.smoothAnim,
                        onCheckedChange = {
                            PerformanceManager.copyCurrentToCustomIfNeeded(context)
                            Prefs.setPerfSmoothAnim(context, it)
                            refreshEffects()
                        }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingToggleRow(
                        icon = Icons.Outlined.Refresh,
                        title = "Refresh rate tinggi",
                        subtitle = if (canHighHz) "Mendukung hingga ${specs.maxRefreshHz} Hz" else "Layar ini hanya 60 Hz",
                        checked = effects.highRefreshRate,
                        enabled = canHighHz,
                        onCheckedChange = {
                            PerformanceManager.copyCurrentToCustomIfNeeded(context)
                            Prefs.setPerfHighRefresh(context, it)
                            refreshEffects()
                        }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingActionRow(
                        icon = Icons.Outlined.Info,
                        title = "Kualitas gambar",
                        trailingText = when (effects.imageQuality) {
                            0 -> "Hemat"
                            1 -> "Sedang"
                            else -> "Tinggi"
                        },
                        onClick = { showImageQualityDialog = true }
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (perfMode == PerformanceManager.PERF_CUSTOM) "Mode Kustom aktif." else "Ubah lewat Kustom.",
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }
    }

    if (showModeDialog) {
        val options = listOf(
            PerformanceManager.PERF_AUTO to "Otomatis (sesuai spek HP)",
            PerformanceManager.PERF_LOW to "Hemat (ringan untuk RAM kecil)",
            PerformanceManager.PERF_BALANCED to "Seimbang",
            PerformanceManager.PERF_HIGH to "Penuh (semua efek aktif)",
            PerformanceManager.PERF_CUSTOM to "Kustom"
        )
        AlertDialog(
            onDismissRequest = { showModeDialog = false },
            title = { Text("Mode performa") },
            text = {
                Column {
                    options.forEach { (id, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    Prefs.setPerfMode(context, id)
                                    refreshEffects()
                                    showModeDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                fontWeight = if (perfMode == id) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            if (perfMode == id) {
                                Text("✓", color = palette.accentGreen, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showModeDialog = false }) { Text("Tutup") }
            }
        )
    }

    if (showImageQualityDialog) {
        val qOpts = listOf(0 to "Hemat (96 px)", 1 to "Sedang (192 px)", 2 to "Tinggi (320 px)")
        AlertDialog(
            onDismissRequest = { showImageQualityDialog = false },
            title = { Text("Kualitas gambar") },
            text = {
                Column {
                    qOpts.forEach { (qVal, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    PerformanceManager.copyCurrentToCustomIfNeeded(context)
                                    Prefs.setPerfImageQuality(context, qVal)
                                    refreshEffects()
                                    showImageQualityDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, modifier = Modifier.weight(1f))
                            if (effects.imageQuality == qVal) {
                                Text("✓", color = palette.accentGreen, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showImageQualityDialog = false }) { Text("Tutup") }
            }
        )
    }

    testResultText?.let { msg ->
        AlertDialog(
            onDismissRequest = { testResultText = null },
            title = { Text("Hasil Tes Ponsel") },
            text = { Text(msg) },
            confirmButton = {
                TextButton(onClick = {
                    Prefs.setPerfMode(context, testRecommendedTier)
                    refreshEffects()
                    testResultText = null
                }) {
                    Text("Terapkan ${PerformanceManager.tierLabel(testRecommendedTier)}")
                }
            },
            dismissButton = {
                TextButton(onClick = { testResultText = null }) { Text("Tutup") }
            }
        )
    }
}

@Composable
private fun SubPageHeader(
    title: String,
    onBack: () -> Unit
) {
    val palette = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BackCircleButton(onClick = onBack)
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
