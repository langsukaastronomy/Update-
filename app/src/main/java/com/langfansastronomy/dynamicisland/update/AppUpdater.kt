package com.langfansastronomy.dynamicisland.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.langfansastronomy.dynamicisland.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val latestVersion: String,
    val apkUrl: String,
    val changelog: String,
    val minAndroid: String,
    val hasUpdate: Boolean
)

object AppUpdater {
    private val mediaFireDirectRegex = Regex("""https://download\d*\.mediafire\.com/[^"'\s<>]+""")
    private val mediaFireHrefRegex = Regex("""href="(https://download[^"]+)"[^>]*id="downloadButton"|id="downloadButton"[^>]*href="(https://download[^"]+)"""")

    private fun loadUpdateJsonUrl(context: Context): String {
        return try {
            val raw = context.assets.open("update_config.json").bufferedReader().use { it.readText() }
            JSONObject(raw).optString("update_json_url")
                .ifBlank { "https://raw.githubusercontent.com/langsukaastronomy/DynamicIsland/main/update.json" }
        } catch (_: Throwable) {
            "https://raw.githubusercontent.com/langsukaastronomy/DynamicIsland/main/update.json"
        }
    }

    suspend fun checkForUpdate(context: Context): Result<UpdateInfo> = withContext(Dispatchers.IO) {
        try {
            val endpoint = loadUpdateJsonUrl(context)
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", "DynamicIsland/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code == 404) {
                conn.disconnect()
                return@withContext Result.success(UpdateInfo(BuildConfig.VERSION_NAME, "", "", "10", false))
            }
            if (code !in 200..299) {
                conn.disconnect()
                return@withContext Result.failure(IllegalStateException("HTTP $code"))
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val json = JSONObject(body)
            val latest = json.optString("latest_version", BuildConfig.VERSION_NAME)
            val apkUrl = json.optString("apk_url", "")
            val changelog = json.optString("changelog", "Peningkatan stabilitas dan performa.")
            val minAndroid = json.optString("min_android", "10")
            val newer = isNewerVersion(latest, BuildConfig.VERSION_NAME)

            Result.success(
                UpdateInfo(
                    latestVersion = latest,
                    apkUrl = apkUrl,
                    changelog = changelog,
                    minAndroid = minAndroid,
                    hasUpdate = newer && apkUrl.isNotBlank()
                )
            )
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun resolveDirectApkUrl(rawUrl: String): String {
        if (!rawUrl.contains("mediafire.com", ignoreCase = true) || rawUrl.contains("download", ignoreCase = true) && rawUrl.endsWith(".apk", ignoreCase = true)) {
            return rawUrl
        }
        return try {
            val conn = (URL(rawUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                instanceFollowRedirects = true
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
                )
            }
            val html = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val hrefMatch = mediaFireHrefRegex.find(html)
            val extracted = hrefMatch?.groupValues?.drop(1)?.firstOrNull { it.isNotBlank() }
                ?: mediaFireDirectRegex.find(html)?.value
            extracted ?: rawUrl
        } catch (_: Throwable) {
            rawUrl
        }
    }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val directUrl = resolveDirectApkUrl(apkUrl)
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(dir, "Dynamic-Island-update.apk")
            val conn = (URL(directUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 15000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "DynamicIsland/${BuildConfig.VERSION_NAME}")
            }
            val total = conn.contentLength.coerceAtLeast(1)
            conn.inputStream.use { input ->
                FileOutputStream(outFile).use { output ->
                    val buf = ByteArray(8192)
                    var downloaded = 0L
                    var read: Int
                    while (input.read(buf).also { read = it } != -1) {
                        output.write(buf, 0, read)
                        downloaded += read
                        val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                        onProgress(pct)
                    }
                }
            }
            conn.disconnect()

            // Pastikan file benar-benar APK (header ZIP 'PK'), bukan halaman HTML
            val header = ByteArray(2)
            FileInputStream(outFile).use { it.read(header) }
            if (header[0] != 0x50.toByte() || header[1] != 0x4B.toByte()) {
                outFile.delete()
                return@withContext Result.failure(IllegalStateException("Tautan tidak mengarah langsung ke file APK."))
            }

            onProgress(100)
            Result.success(outFile)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun installApk(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }

    private fun isNewerVersion(remote: String, current: String): Boolean {
        val r = remote.split(".").mapNotNull { it.toIntOrNull() }
        val c = current.split(".").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(r.size, c.size)
        for (i in 0 until maxLen) {
            val rv = r.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (rv > cv) return true
            if (rv < cv) return false
        }
        return false
    }
}
