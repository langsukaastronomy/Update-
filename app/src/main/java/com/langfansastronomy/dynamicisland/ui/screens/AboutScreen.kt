package com.langfansastronomy.dynamicisland.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.langfansastronomy.dynamicisland.BuildConfig
import com.langfansastronomy.dynamicisland.data.Prefs
import com.langfansastronomy.dynamicisland.ui.components.DynamicIslandLogo
import com.langfansastronomy.dynamicisland.data.PerformanceManager
import com.langfansastronomy.dynamicisland.ui.components.SectionLabel
import com.langfansastronomy.dynamicisland.ui.components.SettingActionRow
import com.langfansastronomy.dynamicisland.ui.components.SettingToggleRow
import com.langfansastronomy.dynamicisland.ui.components.SettingsCardGroup
import com.langfansastronomy.dynamicisland.ui.theme.IslandTypography
import com.langfansastronomy.dynamicisland.ui.theme.LocalPalette
import com.langfansastronomy.dynamicisland.update.AppUpdater
import com.langfansastronomy.dynamicisland.update.UpdateInfo
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun AboutScreen() {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val scope = rememberCoroutineScope()

    var autoUpdate by remember { mutableStateOf(Prefs.isAutoUpdateEnabled(context)) }
    var checking by remember { mutableStateOf(false) }
    var upToDateDialog by remember { mutableStateOf(false) }
    var errorDialog by remember { mutableStateOf<String?>(null) }
    var availableUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableIntStateOf(0) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }
    var showReportDialog by remember { mutableStateOf(false) }
    var reporterEmail by remember { mutableStateOf("") }
    var reportCategory by remember { mutableStateOf("Bug") }
    var reportMessage by remember { mutableStateOf("") }
    var reportError by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Text(
                text = "Tentang",
                style = IslandTypography.Title,
                color = palette.textPrimary,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        // Identitas & Credit (HANYA di halaman Tentang)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.card)
                    .border(1.dp, palette.border, RoundedCornerShape(20.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                DynamicIslandLogo(fontSize = 22.sp, iconFirst = true)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Versi ${BuildConfig.VERSION_NAME}",
                    color = palette.textSecondary,
                    fontSize = 14.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Pembuat: TikTok @langfansastronomy",
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(18.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.textPrimary)
                        .clickable {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://www.tiktok.com/@langfansastronomy")
                            )
                            context.startActivity(intent)
                        }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Follow di TikTok",
                        color = if (palette.isDark) Color.Black else Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Section Pembaruan
        item {
            Column {
                SectionLabel("Pembaruan")
                SettingsCardGroup {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.cardElevated)
                                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                                .clickable(enabled = !checking && !downloading) {
                                    checking = true
                                    scope.launch {
                                        val res = AppUpdater.checkForUpdate(context)
                                        checking = false
                                        res.onSuccess { info ->
                                            if (info.hasUpdate) {
                                                availableUpdate = info
                                            } else {
                                                upToDateDialog = true
                                            }
                                        }.onFailure { err ->
                                            errorDialog = "Gagal memeriksa pembaruan: ${err.message ?: "Periksa koneksi internet"}"
                                        }
                                    }
                                }
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when {
                                    checking -> "Memeriksa pembaruan..."
                                    downloading -> "Mengunduh pembaruan ($downloadProgress%)"
                                    else -> "Periksa Pembaruan"
                                },
                                color = palette.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (downloading) {
                            Spacer(Modifier.height(12.dp))
                            LinearProgressIndicator(
                                progress = { downloadProgress / 100f },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                color = palette.accentGreen,
                                trackColor = palette.border
                            )
                        }
                    }

                    HorizontalDivider(color = palette.border, thickness = 0.7.dp)
                    SettingToggleRow(
                        icon = Icons.Outlined.Refresh,
                        title = "Update Otomatis",
                        subtitle = "Periksa pembaruan setiap kali aplikasi dibuka",
                        checked = autoUpdate,
                        onCheckedChange = {
                            autoUpdate = it
                            Prefs.setAutoUpdateEnabled(context, it)
                        }
                    )
                }
            }
        }

        // Section Lapor Bug / Masalah ke Admin
        item {
            Column {
                SectionLabel("Bantuan & Laporan")
                SettingsCardGroup {
                    SettingActionRow(
                        icon = Icons.Outlined.Email,
                        title = "Lapor Bug atau Masalah",
                        subtitle = "Kirim laporan langsung ke admin (warerdrop@gmail.com)",
                        trailingText = "Kirim",
                        onClick = {
                            reportError = null
                            showReportDialog = true
                        }
                    )
                }
            }
        }
    }


    if (showReportDialog) {
        val categories = listOf("Bug", "Lirik", "Tampilan", "Lainnya")
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("Kirim Laporan ke Admin") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Laporan akan dikirim ke warerdrop@gmail.com",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                    OutlinedTextField(
                        value = reporterEmail,
                        onValueChange = {
                            reporterEmail = it
                            reportError = null
                        },
                        label = { Text("Email kamu") },
                        placeholder = { Text("contoh@gmail.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categories.forEach { cat ->
                            val selected = reportCategory == cat
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (selected) palette.accentGreen else palette.cardElevated)
                                    .clickable { reportCategory = cat }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = cat,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) Color.Black else palette.textPrimary
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = reportMessage,
                        onValueChange = {
                            reportMessage = it
                            reportError = null
                        },
                        label = { Text("Jelaskan bug atau masalahnya") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (reportError != null) {
                        Text(
                            text = reportError!!,
                            color = Color(0xFFFF453A),
                            fontSize = 12.sp
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text("Batal") }
            },
            confirmButton = {
                TextButton(onClick = {
                    val emailTrim = reporterEmail.trim()
                    val msgTrim = reportMessage.trim()
                    if (!emailTrim.contains("@") || !emailTrim.contains(".")) {
                        reportError = "Masukkan email kamu yang valid."
                        return@TextButton
                    }
                    if (msgTrim.length < 5) {
                        reportError = "Tulis detail masalahnya minimal 5 karakter."
                        return@TextButton
                    }
                    val specs = PerformanceManager.detectSpecs(context)
                    val subject = "[Dynamic Island - $reportCategory] Laporan dari $emailTrim"
                    val body = buildString {
                        appendLine("Email Pelapor: $emailTrim")
                        appendLine("Kategori: $reportCategory")
                        appendLine("Versi App: ${BuildConfig.VERSION_NAME}")
                        appendLine("Perangkat: ${Build.MANUFACTURER} ${Build.MODEL} (${specs.androidVersionLabel})")
                        appendLine("Mode Performa: ${PerformanceManager.modeDisplayLabel(context)}")
                        appendLine()
                        appendLine("Deskripsi Masalah:")
                        appendLine(msgTrim)
                    }
                    val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                        data = Uri.parse("mailto:warerdrop@gmail.com")
                        putExtra(Intent.EXTRA_EMAIL, arrayOf("warerdrop@gmail.com"))
                        putExtra(Intent.EXTRA_SUBJECT, subject)
                        putExtra(Intent.EXTRA_TEXT, body)
                    }
                    try {
                        context.startActivity(Intent.createChooser(mailIntent, "Kirim laporan lewat Email"))
                        showReportDialog = false
                        reportMessage = ""
                    } catch (_: Throwable) {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Laporan Dynamic Island", "Kepada: warerdrop@gmail.com\n$subject\n\n$body"))
                        Toast.makeText(context, "Aplikasi email tidak ditemukan. Isi laporan disalin ke clipboard.", Toast.LENGTH_LONG).show()
                        showReportDialog = false
                    }
                }) {
                    Text("Kirim Laporan")
                }
            }
        )
    }

    if (upToDateDialog) {
        AlertDialog(
            onDismissRequest = { upToDateDialog = false },
            title = { Text("Pembaruan") },
            text = { Text("Kamu sudah pakai versi terbaru") },
            confirmButton = {
                TextButton(onClick = { upToDateDialog = false }) { Text("OK") }
            }
        )
    }

    val upd = availableUpdate
    if (upd != null) {
        AlertDialog(
            onDismissRequest = { availableUpdate = null },
            title = { Text("Versi ${upd.latestVersion} tersedia") },
            text = { Text(upd.changelog) },
            dismissButton = {
                TextButton(onClick = { availableUpdate = null }) { Text("Nanti") }
            },
            confirmButton = {
                TextButton(onClick = {
                    availableUpdate = null
                    downloading = true
                    downloadProgress = 0
                    scope.launch {
                        val dl = AppUpdater.downloadApk(context, upd.apkUrl) { pct ->
                            downloadProgress = pct
                        }
                        downloading = false
                        dl.onSuccess { file ->
                            downloadedApk = file
                        }.onFailure { err ->
                            errorDialog = "Gagal mengunduh pembaruan: ${err.message}"
                        }
                    }
                }) {
                    Text("Update Sekarang")
                }
            }
        )
    }

    val readyApk = downloadedApk
    if (readyApk != null) {
        AlertDialog(
            onDismissRequest = { downloadedApk = null },
            title = { Text("Update selesai diunduh, Instal sekarang?") },
            text = { Text("Data dan pengaturan Dynamic Island kamu tetap aman.") },
            dismissButton = {
                TextButton(onClick = { downloadedApk = null }) { Text("Nanti") }
            },
            confirmButton = {
                TextButton(onClick = {
                    downloadedApk = null
                    AppUpdater.installApk(context, readyApk)
                }) {
                    Text("Instal")
                }
            }
        )
    }

    if (errorDialog != null) {
        AlertDialog(
            onDismissRequest = { errorDialog = null },
            title = { Text("Informasi") },
            text = { Text(errorDialog ?: "") },
            confirmButton = {
                TextButton(onClick = { errorDialog = null }) { Text("Tutup") }
            }
        )
    }
}
