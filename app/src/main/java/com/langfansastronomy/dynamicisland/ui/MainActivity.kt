package com.langfansastronomy.dynamicisland.ui

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.viewinterop.AndroidView
import com.langfansastronomy.dynamicisland.ui.components.IconView
import com.langfansastronomy.dynamicisland.ui.screens.AktivitasScreen
import com.langfansastronomy.dynamicisland.ui.screens.PintasanScreen
import com.langfansastronomy.dynamicisland.ui.screens.TampilanScreen
import kotlinx.coroutines.launch
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.langfansastronomy.dynamicisland.data.IslandEventBus
import com.langfansastronomy.dynamicisland.data.Prefs
import com.langfansastronomy.dynamicisland.media.MediaDetector
import com.langfansastronomy.dynamicisland.notification.DynamicIslandNotificationListener
import com.langfansastronomy.dynamicisland.overlay.OverlayService
import com.langfansastronomy.dynamicisland.ui.screens.AboutScreen
import com.langfansastronomy.dynamicisland.ui.screens.HomeScreen
import com.langfansastronomy.dynamicisland.ui.screens.SettingsScreen
import com.langfansastronomy.dynamicisland.ui.screens.SplashScreen
import com.langfansastronomy.dynamicisland.ui.theme.DynamicIslandTheme
import com.langfansastronomy.dynamicisland.ui.theme.LocalPalette

@OptIn(ExperimentalFoundationApi::class)
class MainActivity : ComponentActivity() {

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> syncServices() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        IslandEventBus.refreshConfig(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            val config by IslandEventBus.config.collectAsState()
            val music by IslandEventBus.music.collectAsState()
            val musicRunning by IslandEventBus.musicServiceRunning.collectAsState()

            var showSplash by remember { mutableStateOf(true) }
            val pagerState = rememberPagerState(pageCount = { 5 })
            val navScope = rememberCoroutineScope()
            var showLowRamPrompt by remember { mutableStateOf(false) }
            var showOverlayRationale by remember { mutableStateOf(false) }

            LaunchedEffect(showSplash) {
                if (!showSplash) {
                    if (Prefs.isLowRamOrAndroid10(this@MainActivity) && !Prefs.isLowRamPromptShown(this@MainActivity)) {
                        showLowRamPrompt = true
                    }
                    // APK 100% offline: tidak melakukan koneksi internet otomatis saat dibuka.
                    // Fitur online hanya "Periksa Pembaruan" saat user menekan tombolnya di halaman Tentang.
                }
            }

            DynamicIslandTheme(darkTheme = config.darkTheme) {
                if (showSplash) {
                    SplashScreen(onFinished = {
                        showSplash = false
                        syncServices()
                    })
                } else {
                    val palette = LocalPalette.current
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.background)
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize().padding(top = 24.dp)
                        ) { tab ->
                            when (tab) {
                                0 -> HomeScreen(
                                    config = config,
                                    music = music,
                                    onToggleOverlay = { enable ->
                                        if (enable && !Settings.canDrawOverlays(this@MainActivity)) {
                                            showOverlayRationale = true
                                        } else {
                                            Prefs.setOverlayEnabled(this@MainActivity, enable)
                                            syncServices()
                                        }
                                    }
                                )
                                1 -> AktivitasScreen()
                                2 -> PintasanScreen()
                                3 -> SettingsScreen(
                                    config = config,
                                    musicServiceRunning = musicRunning,
                                    hasOverlayPermission = Settings.canDrawOverlays(this@MainActivity),
                                    hasNotificationAccess = isNotificationListenerEnabled(),
                                    onRequestOverlayPermission = { showOverlayRationale = true },
                                    onToggleOverlay = { enable ->
                                        if (enable && !Settings.canDrawOverlays(this@MainActivity)) {
                                            showOverlayRationale = true
                                        } else {
                                            Prefs.setOverlayEnabled(this@MainActivity, enable)
                                            syncServices()
                                        }
                                    }
                                )
                                else -> TampilanScreen(config = config)
                            }
                        }

                        FloatingBottomNav(
                            currentTab = pagerState.currentPage,
                            onSelect = { idx -> navScope.launch { pagerState.animateScrollToPage(idx) } },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 14.dp)
                        )
                    }

                    if (showLowRamPrompt) {
                        AlertDialog(
                            onDismissRequest = {
                                Prefs.setLowRamPromptShown(this@MainActivity, true)
                                showLowRamPrompt = false
                            },
                            title = { Text("Saran Performa") },
                            text = { Text("HP kamu lebih cocok Mode Biasa, mau ganti?") },
                            dismissButton = {
                                TextButton(onClick = {
                                    Prefs.setLowRamPromptShown(this@MainActivity, true)
                                    showLowRamPrompt = false
                                }) {
                                    Text("Tetap Liquid Glass")
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    Prefs.setIslandMode(this@MainActivity, Prefs.MODE_CLASSIC)
                                    Prefs.setLowRamPromptShown(this@MainActivity, true)
                                    showLowRamPrompt = false
                                }) {
                                    Text("Ganti ke Mode Biasa")
                                }
                            }
                        )
                    }

                    if (showOverlayRationale) {
                        AlertDialog(
                            onDismissRequest = { showOverlayRationale = false },
                            title = { Text("Tampilkan di Atas Aplikasi Lain") },
                            text = {
                                Text("Dynamic Island memerlukan izin tampil di atas aplikasi lain agar kapsul dapat muncul rapi saat kamu membuka WhatsApp, YouTube, atau aplikasi lainnya.")
                            },
                            dismissButton = {
                                TextButton(onClick = {
                                    Prefs.setOverlayEnabled(this@MainActivity, false)
                                    showOverlayRationale = false
                                }) {
                                    Text("Nanti")
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    showOverlayRationale = false
                                    Prefs.setOverlayEnabled(this@MainActivity, true)
                                    val intent = Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:$packageName")
                                    )
                                    startActivity(intent)
                                }) {
                                    Text("Izinkan")
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        IslandEventBus.refreshConfig(this)
        syncServices()
    }

    private fun syncServices() {
        if (Prefs.isOverlayEnabled(this) && Settings.canDrawOverlays(this)) {
            val intent = Intent(this, OverlayService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(intent)
                } else {
                    startService(intent)
                }
            } catch (_: Throwable) {}
        } else {
            stopService(Intent(this, OverlayService::class.java))
        }

        if (Prefs.isMusicServiceEnabled(this)) {
            MediaDetector.ensureMusicServiceRunning(this)
        }
    }

    private fun isNotificationListenerEnabled(): Boolean {
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        val cn = ComponentName(this, DynamicIslandNotificationListener::class.java).flattenToString()
        return flat.contains(cn)
    }
}

@Composable
private fun FloatingBottomNav(
    currentTab: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPalette.current
    val items = listOf(
        Triple(0, "home", "Beranda"),
        Triple(1, "grid", "Aktivitas"),
        Triple(2, "sliders", "Pintasan"),
        Triple(3, "gear", "Pengaturan"),
        Triple(4, "nav", "Tampilan")
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(999.dp))
            .background(palette.card.copy(alpha = 0.94f))
            .border(1.dp, palette.border, RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (idx, icon, label) ->
            val selected = currentTab == idx
            NavPillItem(
                icon = icon,
                label = label,
                selected = selected,
                onClick = { onSelect(idx) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun NavPillItem(
    icon: String,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPalette.current
    val tintInt = if (selected) android.graphics.Color.WHITE else 0xFF8E8E93.toInt()
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) palette.cardElevated else Color.Transparent)
            .clickable { onClick() }
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AndroidView(
            factory = { ctx -> IconView(ctx, icon, tintInt, 18f) },
            update = { v -> v.set(icon, tintInt) },
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            color = if (selected) palette.textPrimary else palette.textSecondary,
            fontSize = 10.sp,
            maxLines = 1,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}
