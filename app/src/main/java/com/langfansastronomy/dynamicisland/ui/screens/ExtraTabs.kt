package com.langfansastronomy.dynamicisland.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.langfansastronomy.dynamicisland.data.IslandUiConfig
import com.langfansastronomy.dynamicisland.data.Prefs
import com.langfansastronomy.dynamicisland.recorder.RecordActivity
import com.langfansastronomy.dynamicisland.recorder.RecorderService
import com.langfansastronomy.dynamicisland.ui.components.IconView
import com.langfansastronomy.dynamicisland.ui.components.SectionLabel
import com.langfansastronomy.dynamicisland.ui.components.SegmentedChoiceRow
import com.langfansastronomy.dynamicisland.ui.components.SettingToggleRow
import com.langfansastronomy.dynamicisland.ui.components.SettingsCardGroup
import com.langfansastronomy.dynamicisland.ui.theme.IslandTypography
import com.langfansastronomy.dynamicisland.ui.theme.LocalPalette

@Composable
fun AktivitasScreen() {
    val context = LocalContext.current
    val palette = LocalPalette.current

    var viewMode by remember { mutableIntStateOf(0) } // 0 Ringkas, 1 Diperluas
    var selectedAct by remember { mutableIntStateOf(0) } // 0 Musik, 1 Pengisian, 2 Rekam layar, 3 Senter

    var actMusic by remember { mutableStateOf(Prefs.isActMusicEnabled(context)) }
    var actCharge by remember { mutableStateOf(Prefs.isActChargingEnabled(context)) }
    var actRec by remember { mutableStateOf(Prefs.isActRecEnabled(context)) }
    var actTorch by remember { mutableStateOf(Prefs.isActTorchEnabled(context)) }

    var compactW by remember { mutableIntStateOf(Prefs.getCompactWidthDp(context)) }
    var pillW by remember { mutableIntStateOf(Prefs.getExtraWidthDp(context)) }
    var pillH by remember { mutableIntStateOf(Prefs.getExtraHeightDp(context)) }

    var ringStatus by remember { mutableStateOf(Prefs.isRingStatusEnabled(context)) }
    var btConn by remember { mutableStateOf(Prefs.isBtConnectedPill(context)) }
    var sysPill by remember { mutableStateOf(Prefs.isSysTogglePill(context)) }
    var unlockCheck by remember { mutableStateOf(Prefs.isUnlockCheckEnabled(context)) }
    var torchAuto by remember { mutableStateOf(Prefs.isTorchAutoOff(context)) }

    val activities = listOf(
        Triple("Musik", "music", "Pil musik dengan sampul lagu dan batang equalizer."),
        Triple("Pengisian", "bolt", "Status pengisian daya baterai saat kabel terpasang."),
        Triple("Rekam layar", "rec", "Titik merah berkedip + durasi saat merekam layar."),
        Triple("Senter", "torch", "Menampilkan status senter menyala dan timer mati.")
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Text(
                text = "Aktivitas",
                style = IslandTypography.Title,
                color = palette.textPrimary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        // Ringkas / Diperluas
        item {
            SettingsCardGroup {
                SegmentedChoiceRow(
                    title = "Mode Tampilan Aktivitas",
                    options = listOf("Ringkas", "Diperluas"),
                    selectedIndex = viewMode,
                    onSelect = { viewMode = it }
                )
            }
        }

        // Chip Aktivitas dengan IconView asli (tanpa Suhu, Kecepatan, FPS)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                activities.forEachIndexed { idx, (label, iconKey, _) ->
                    val selected = selectedAct == idx
                    Column(
                        modifier = Modifier
                            .width(90.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) Color(0xFF2C2C2E) else palette.card)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) palette.accentGreen else palette.border,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { selectedAct = idx }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AndroidView(
                            factory = { ctx -> IconView(ctx, iconKey, android.graphics.Color.WHITE, 20f) },
                            update = { view -> view.set(iconKey, if (selected) 0xFF34C759.toInt() else android.graphics.Color.WHITE) },
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = label,
                            color = if (selected) palette.accentGreen else palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Aktifkan Aktivitas
        item {
            val (curTitle, _, curDesc) = activities[selectedAct]
            val curChecked = when (selectedAct) {
                0 -> actMusic
                1 -> actCharge
                2 -> actRec
                else -> actTorch
            }
            Column {
                SectionLabel("Aktifkan Aktivitas")
                SettingsCardGroup {
                    SettingToggleRow(
                        icon = Icons.Outlined.PlayArrow,
                        title = "Aktifkan $curTitle",
                        subtitle = curDesc,
                        checked = curChecked,
                        onCheckedChange = { v ->
                            when (selectedAct) {
                                0 -> { actMusic = v; Prefs.setActMusicEnabled(context, v) }
                                1 -> { actCharge = v; Prefs.setActChargingEnabled(context, v) }
                                2 -> { actRec = v; Prefs.setActRecEnabled(context, v) }
                                else -> { actTorch = v; Prefs.setActTorchEnabled(context, v) }
                            }
                        }
                    )
                }
            }
        }

        // Geometri & Ukuran
        item {
            Column {
                SectionLabel("Geometri & Ukuran")
                SettingsCardGroup {
                    SliderMetricRow("Lebar pil saat compact", "$compactW dp", compactW.toFloat(), -20f..60f) {
                        compactW = it.toInt(); Prefs.setCompactWidthDp(context, compactW)
                    }
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SliderMetricRow("Lebar pil", "$pillW dp", pillW.toFloat(), -40f..80f) {
                        pillW = it.toInt(); Prefs.setExtraWidthDp(context, pillW)
                    }
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SliderMetricRow("Tinggi pil", "$pillH dp", pillH.toFloat(), -10f..40f) {
                        pillH = it.toInt(); Prefs.setExtraHeightDp(context, pillH)
                    }
                }
            }
        }

        // Fitur Aktivitas
        item {
            Column {
                SectionLabel("Fitur Aktivitas")
                SettingsCardGroup {
                    SettingToggleRow(
                        icon = Icons.Outlined.Notifications,
                        title = "Status dering di Dynamic Island",
                        subtitle = "Pil Dering / Getar / Hening saat mode dering berubah.",
                        checked = ringStatus,
                        onCheckedChange = { ringStatus = it; Prefs.setRingStatusEnabled(context, it) }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingToggleRow(
                        icon = Icons.Outlined.Star,
                        title = "Bluetooth terhubung",
                        subtitle = "Nama perangkat + \"Terhubung\" saat earbud tersambung.",
                        checked = btConn,
                        onCheckedChange = { btConn = it; Prefs.setBtConnectedPill(context, it) }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingToggleRow(
                        icon = Icons.Outlined.Settings,
                        title = "Wi-Fi, Bluetooth, mode pesawat",
                        subtitle = "Pil On/Off saat salah satunya diubah.",
                        checked = sysPill,
                        onCheckedChange = { sysPill = it; Prefs.setSysTogglePill(context, it) }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingToggleRow(
                        icon = Icons.Outlined.Lock,
                        title = "Centang saat HP terbuka",
                        subtitle = "Centang hijau singkat setiap layar terbuka.",
                        checked = unlockCheck,
                        onCheckedChange = { unlockCheck = it; Prefs.setUnlockCheckEnabled(context, it) }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingToggleRow(
                        icon = Icons.Outlined.Refresh,
                        title = "Senter mati otomatis",
                        subtitle = "Senter dimatikan sendiri setelah 8 menit.",
                        checked = torchAuto,
                        onCheckedChange = { torchAuto = it; Prefs.setTorchAutoOff(context, it) }
                    )
                }
            }
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.card)
                    .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                    .clickable {
                        Prefs.resetGeometry(context)
                        compactW = 0; pillW = 0; pillH = 0
                    }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Reset semua ukuran", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun PintasanScreen() {
    val context = LocalContext.current
    val palette = LocalPalette.current

    var dndBtn by remember { mutableStateOf(Prefs.isDndShortcut(context)) }
    var haptic by remember { mutableStateOf(Prefs.isHapticFeedback(context)) }
    var hideSysNotif by remember { mutableStateOf(Prefs.isHideNotifContent(context)) }
    var recQual by remember { mutableIntStateOf(Prefs.recQuality(context)) }
    var recMic by remember { mutableStateOf(Prefs.recMic(context)) }
    var demoExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Text(
                text = "Fitur & Pintasan",
                style = IslandTypography.Title,
                color = palette.textPrimary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        // Kotak coba ketuk
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.card)
                    .border(1.dp, palette.border, RoundedCornerShape(18.dp))
                    .clickable { demoExpanded = !demoExpanded }
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(width = if (demoExpanded) 210.dp else 116.dp, height = if (demoExpanded) 46.dp else 32.dp)
                        .clip(CircleShape)
                        .background(Color.Black)
                        .border(1.dp, Color(0x33FFFFFF), CircleShape)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFF9F0A))
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "KETUK DYNAMIC ISLAND UNTUK MENCOBA",
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Kontrol Gestur
        item {
            Column {
                SectionLabel("Kontrol Gestur")
                SettingsCardGroup {
                    SettingToggleRow(
                        icon = Icons.Outlined.Notifications,
                        title = "Tombol hening & Jangan ganggu",
                        subtitle = "Pintasan cepat lonceng hening dan bulan di kapsul.",
                        checked = dndBtn,
                        onCheckedChange = { dndBtn = it; Prefs.setDndShortcut(context, it) }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SettingToggleRow(
                        icon = Icons.Outlined.Star,
                        title = "Umpan getar",
                        subtitle = "Getaran halus saat Dynamic Island diketuk.",
                        checked = haptic,
                        onCheckedChange = { haptic = it; Prefs.setHapticFeedback(context, it) }
                    )
                }
            }
        }

        // Notifikasi
        item {
            Column {
                SectionLabel("Notifikasi")
                SettingsCardGroup {
                    SettingToggleRow(
                        icon = Icons.Outlined.Lock,
                        title = "Sembunyikan pop-up notifikasi sistem",
                        subtitle = "Hanya Dynamic Island yang muncul; notifikasi tetap ada di panel.",
                        checked = hideSysNotif,
                        onCheckedChange = { hideSysNotif = it; Prefs.setHideNotifContent(context, it) }
                    )
                }
            }
        }

        // Rekam layar HD
        item {
            Column {
                SectionLabel("Rekam layar HD")
                SettingsCardGroup {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Video MP4 disimpan di Movies/DynamicIsland. Saat merekam, titik merah + menitan tampil di Dynamic Island.",
                            color = palette.textSecondary,
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.height(12.dp))
                        SegmentedChoiceRow(
                            title = "Kualitas Rekaman",
                            options = listOf("HD 720p", "Full HD", "Asli"),
                            selectedIndex = recQual,
                            onSelect = { recQual = it; Prefs.setRecQuality(context, it) }
                        )
                        HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                        SettingToggleRow(
                            icon = Icons.Outlined.PlayArrow,
                            title = "Rekam suara mikrofon",
                            subtitle = "Ikut merekam suara dari mikrofon (butuh izin mikrofon).",
                            checked = recMic,
                            onCheckedChange = { recMic = it; Prefs.setRecMic(context, it) }
                        )
                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (RecorderService.running) Color(0xFFFF453A) else palette.accentGreen)
                                .clickable {
                                    context.startActivity(
                                        Intent(context, RecordActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (RecorderService.running) "Stop rekam layar" else "Mulai rekam layar",
                                color = if (RecorderService.running) Color.White else Color.Black,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TampilanScreen(config: IslandUiConfig) {
    val context = LocalContext.current
    val palette = LocalPalette.current

    val hzOptions = listOf(0 to "Otomatis", 60 to "60", 90 to "90", 120 to "120", 165 to "165")
    var targetHz by remember { mutableIntStateOf(Prefs.getTargetRefreshHz(context)) }
    var multiMode by remember { mutableIntStateOf(Prefs.getMultiMode(context)) }
    var bubbleShape by remember { mutableIntStateOf(Prefs.getBubbleShape(context)) }
    var bubbleW by remember { mutableIntStateOf(Prefs.getBubbleWidthDp(context)) }
    var bubbleR by remember { mutableIntStateOf(Prefs.getBubbleCornerDp(context)) }
    var islandFont by remember { mutableStateOf(Prefs.getIslandFont(context)) }

    val fonts = listOf("Default", "Condensed", "Serif", "Mono", "Casual", "Cursive", "Light")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Text(
                text = "Tampilan",
                style = IslandTypography.Title,
                color = palette.textPrimary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        // Refresh Rate Dynamic Island
        item {
            Column {
                SectionLabel("Refresh Rate Dynamic Island")
                SettingsCardGroup {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Frame rate yang diminta untuk jendela Dynamic Island. HP memilih nilai terdekat yang didukung layarnya.",
                            color = palette.textSecondary,
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            hzOptions.forEach { (hz, label) ->
                                val sel = targetHz == hz
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sel) palette.accentGreen else palette.cardElevated)
                                        .clickable { targetHz = hz; Prefs.setTargetRefreshHz(context, hz) }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (sel) Color.Black else palette.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Multitasking
        item {
            Column {
                SectionLabel("Multitasking")
                SettingsCardGroup {
                    SegmentedChoiceRow(
                        title = "Bagaimana dua aktivitas tampil bersamaan",
                        options = listOf("Lingkaran", "Kartu"),
                        selectedIndex = multiMode,
                        onSelect = { multiMode = it; Prefs.setMultiMode(context, it) }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SegmentedChoiceRow(
                        title = "Bentuk Bubble Multitasking",
                        options = listOf("Lingkaran", "Squircle", "Adaptif", "Kustom"),
                        selectedIndex = bubbleShape,
                        onSelect = { bubbleShape = it; Prefs.setBubbleShape(context, it) }
                    )
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SliderMetricRow("Lebar Bubble", "$bubbleW dp", bubbleW.toFloat(), 28f..72f) {
                        bubbleW = it.toInt(); Prefs.setBubbleWidthDp(context, bubbleW)
                    }
                    HorizontalDivider(color = palette.border, thickness = 0.6.dp)
                    SliderMetricRow("Radius Sudut", "$bubbleR dp", bubbleR.toFloat(), 4f..32f) {
                        bubbleR = it.toInt(); Prefs.setBubbleCornerDp(context, bubbleR)
                    }
                }
            }
        }

        // Gaya Dynamic Island
        item {
            Column {
                SectionLabel("Gaya Dynamic Island")
                SettingsCardGroup {
                    SegmentedChoiceRow(
                        title = "Mode Dynamic Island",
                        options = listOf("Mode Biasa", "Mode Liquid Glass"),
                        selectedIndex = config.mode,
                        onSelect = { Prefs.setIslandMode(context, it) }
                    )
                }
            }
        }

        // Font Dynamic Island
        item {
            Column {
                SectionLabel("Font Dynamic Island")
                SettingsCardGroup {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Ganti jenis huruf teks di Dynamic Island.", color = palette.textSecondary, fontSize = 12.sp)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            fonts.take(4).forEach { fn ->
                                val sel = islandFont == fn
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sel) palette.accentGreen else palette.cardElevated)
                                        .clickable { islandFont = fn; Prefs.setIslandFont(context, fn) }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = fn,
                                        color = if (sel) Color.Black else palette.textPrimary,
                                        fontSize = 12.sp,
                                        fontFamily = if (fn == "Serif") FontFamily.Serif else if (fn == "Mono") FontFamily.Monospace else FontFamily.Default,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            fonts.drop(4).forEach { fn ->
                                val sel = islandFont == fn
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sel) palette.accentGreen else palette.cardElevated)
                                        .clickable { islandFont = fn; Prefs.setIslandFont(context, fn) }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = fn,
                                        color = if (sel) Color.Black else palette.textPrimary,
                                        fontSize = 12.sp,
                                        fontFamily = if (fn == "Cursive") FontFamily.Cursive else FontFamily.Default,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SliderMetricRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val palette = LocalPalette.current
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = palette.textPrimary, fontSize = 14.sp)
            Text(valueLabel, color = palette.accentGreen, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = palette.accentGreen,
                inactiveTrackColor = Color(0xFF3A3A3C)
            )
        )
    }
}
