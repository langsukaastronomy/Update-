package com.langfansastronomy.dynamicisland.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.StatFs
import com.langfansastronomy.dynamicisland.lyrics.LyricLine
import com.langfansastronomy.dynamicisland.lyrics.LyricWord
import com.langfansastronomy.dynamicisland.lyrics.SyncedLyrics
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

data class StorageStats(
    val lyricsBytes: Long = 0L,
    val artBytes: Long = 0L,
    val cachedLyricsCount: Int = 0,
    val freePhoneBytes: Long = 0L
) {
    val totalUsedBytes: Long get() = lyricsBytes + artBytes
}

data class CachedLyricInfo(
    val fileName: String,
    val title: String,
    val artist: String,
    val source: String,
    val sizeBytes: Long,
    val lineCount: Int,
    val savedAt: Long
)

/**
 * Pengelola cache offline untuk lirik lagu dan gambar sampul.
 * Lirik yang sudah pernah diputar disimpan di cache lokal agar tetap tampil saat offline.
 */
object CacheManager {
    private const val DIR_LYRICS = "lyrics_cache"
    private const val DIR_ART = "art_cache"

    private fun lyricsDir(context: Context): File =
        File(context.applicationContext.cacheDir, DIR_LYRICS).apply { if (!exists()) mkdirs() }

    private fun artDir(context: Context): File =
        File(context.applicationContext.cacheDir, DIR_ART).apply { if (!exists()) mkdirs() }

    private fun hashKey(raw: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    private fun trackKey(title: String, artist: String, source: String, romanize: Boolean): String =
        "${source.lowercase()}|${artist.trim().lowercase()}|${title.trim().lowercase()}|$romanize"

    fun saveLyrics(
        context: Context,
        title: String,
        artist: String,
        source: String,
        romanize: Boolean,
        lyrics: SyncedLyrics
    ) {
        if (!Prefs.isCacheLyricsEnabled(context)) return
        if (lyrics.lines.isEmpty()) return
        try {
            val dir = lyricsDir(context)
            val key = trackKey(title, artist, source, romanize)
            val file = File(dir, "${hashKey(key)}.json")

            val linesArr = JSONArray()
            for (line in lyrics.lines) {
                val wordsArr = JSONArray()
                for (w in line.words) {
                    wordsArr.put(
                        JSONObject()
                            .put("s", w.startMs)
                            .put("e", w.endMs)
                            .put("t", w.text)
                    )
                }
                linesArr.put(
                    JSONObject()
                        .put("s", line.startMs)
                        .put("e", line.endMs)
                        .put("t", line.text)
                        .put("b", line.isInstrumentalBreak)
                        .put("w", wordsArr)
                )
            }

            val root = JSONObject()
                .put("trackKey", lyrics.trackKey)
                .put("title", title.trim())
                .put("artist", artist.trim())
                .put("source", source)
                .put("romanize", romanize)
                .put("savedAt", System.currentTimeMillis())
                .put("lines", linesArr)

            file.writeText(root.toString(), Charsets.UTF_8)
            trimDir(dir, Prefs.getLyricsCacheLimitMb(context) * 1024L * 1024L)
        } catch (_: Throwable) {}
    }

    fun loadLyrics(
        context: Context,
        title: String,
        artist: String,
        source: String,
        romanize: Boolean
    ): SyncedLyrics? {
        if (!Prefs.isCacheLyricsEnabled(context)) return null
        try {
            val dir = lyricsDir(context)
            val exactKey = trackKey(title, artist, source, romanize)
            val exactFile = File(dir, "${hashKey(exactKey)}.json")
            if (exactFile.exists()) {
                exactFile.setLastModified(System.currentTimeMillis())
                return parseLyricsJson(exactFile.readText(Charsets.UTF_8))
            }

            // Jika sumber Otomatis, cek apakah ada cache dari sumber mana saja untuk lagu ini
            if (source == Prefs.LYRIC_SRC_AUTO) {
                val candidates = listOf(
                    Prefs.LYRIC_SRC_PLAYER,
                    Prefs.LYRIC_SRC_LRCLIB,
                    Prefs.LYRIC_SRC_NETEASE,
                    Prefs.LYRIC_SRC_LYRICSOVH
                )
                for (src in candidates) {
                    val altFile = File(dir, "${hashKey(trackKey(title, artist, src, romanize))}.json")
                    if (altFile.exists()) {
                        altFile.setLastModified(System.currentTimeMillis())
                        return parseLyricsJson(altFile.readText(Charsets.UTF_8))
                    }
                }
            }
        } catch (_: Throwable) {}
        return null
    }

    private fun parseLyricsJson(raw: String): SyncedLyrics? {
        return try {
            val root = JSONObject(raw)
            val key = root.optString("trackKey", "")
            val arr = root.optJSONArray("lines") ?: return null
            val lines = ArrayList<LyricLine>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val wordsArr = obj.optJSONArray("w") ?: JSONArray()
                val words = ArrayList<LyricWord>(wordsArr.length())
                for (j in 0 until wordsArr.length()) {
                    val wObj = wordsArr.getJSONObject(j)
                    words.add(
                        LyricWord(
                            startMs = wObj.optLong("s"),
                            endMs = wObj.optLong("e"),
                            text = wObj.optString("t", "")
                        )
                    )
                }
                lines.add(
                    LyricLine(
                        startMs = obj.optLong("s"),
                        endMs = obj.optLong("e"),
                        text = obj.optString("t", ""),
                        words = words,
                        isInstrumentalBreak = obj.optBoolean("b", false)
                    )
                )
            }
            if (lines.isEmpty()) null else SyncedLyrics(key, lines, isFallbackFlow = false)
        } catch (_: Throwable) {
            null
        }
    }

    fun saveArt(context: Context, trackId: String, bitmap: Bitmap) {
        val limitMb = Prefs.getArtCacheLimitMb(context)
        if (limitMb <= 0) return
        try {
            val dir = artDir(context)
            val file = File(dir, "${hashKey(trackId)}.jpg")
            val maxDim = PerformanceManager.getEffectiveImageMaxPx(context)
            val scaled = if (bitmap.width > maxDim || bitmap.height > maxDim) {
                val ratio = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height)
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * ratio).toInt().coerceAtLeast(32),
                    (bitmap.height * ratio).toInt().coerceAtLeast(32),
                    true
                )
            } else {
                bitmap
            }
            val quality = when (PerformanceManager.resolveEffectiveEffects(context).imageQuality) {
                0 -> 72
                1 -> 84
                else -> 92
            }
            FileOutputStream(file).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            }
            trimDir(dir, limitMb * 1024L * 1024L)
        } catch (_: Throwable) {}
    }

    fun loadArt(context: Context, trackId: String): Bitmap? {
        return try {
            val file = File(artDir(context), "${hashKey(trackId)}.jpg")
            if (file.exists()) {
                file.setLastModified(System.currentTimeMillis())
                BitmapFactory.decodeFile(file.absolutePath)
            } else null
        } catch (_: Throwable) {
            null
        }
    }

    fun listCachedLyrics(context: Context): List<CachedLyricInfo> {
        val dir = lyricsDir(context)
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return emptyList()
        return files.mapNotNull { file ->
            try {
                val obj = JSONObject(file.readText(Charsets.UTF_8))
                val arr = obj.optJSONArray("lines")
                CachedLyricInfo(
                    fileName = file.name,
                    title = obj.optString("title", "Tanpa Judul"),
                    artist = obj.optString("artist", ""),
                    source = obj.optString("source", "auto"),
                    sizeBytes = file.length(),
                    lineCount = arr?.length() ?: 0,
                    savedAt = obj.optLong("savedAt", file.lastModified())
                )
            } catch (_: Throwable) {
                null
            }
        }
    }

    fun deleteCachedLyric(context: Context, fileName: String) {
        try {
            File(lyricsDir(context), fileName).delete()
        } catch (_: Throwable) {}
    }

    fun clearLyricsCache(context: Context) {
        try {
            lyricsDir(context).listFiles()?.forEach { it.delete() }
        } catch (_: Throwable) {}
    }

    fun clearArtCache(context: Context) {
        try {
            artDir(context).listFiles()?.forEach { it.delete() }
        } catch (_: Throwable) {}
    }

    fun getStorageStats(context: Context): StorageStats {
        val lFiles = lyricsDir(context).listFiles() ?: emptyArray()
        val aFiles = artDir(context).listFiles() ?: emptyArray()
        val lBytes = lFiles.sumOf { it.length() }
        val aBytes = aFiles.sumOf { it.length() }
        val freeBytes = try {
            val stat = StatFs(context.cacheDir.absolutePath)
            stat.availableBytes
        } catch (_: Throwable) {
            0L
        }
        return StorageStats(
            lyricsBytes = lBytes,
            artBytes = aBytes,
            cachedLyricsCount = lFiles.size,
            freePhoneBytes = freeBytes
        )
    }

    private fun trimDir(dir: File, maxBytes: Long) {
        val files = dir.listFiles()?.sortedBy { it.lastModified() }?.toMutableList() ?: return
        var total = files.sumOf { it.length() }
        var idx = 0
        while (total > maxBytes && idx < files.size) {
            val f = files[idx++]
            val len = f.length()
            if (f.delete()) total -= len
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return "${kb.toInt().coerceAtLeast(1)} KB"
        val mb = kb / 1024.0
        return if (mb >= 100.0) "${mb.toInt()} MB" else String.format("%.1f MB", mb).replace(".", ",")
    }
}
