package com.langfansastronomy.dynamicisland.lyrics

import android.content.Context
import com.langfansastronomy.dynamicisland.data.CacheManager
import com.langfansastronomy.dynamicisland.data.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/**
 * Pengambil lirik multi-platform.
 * User bisa memilih sumber lirik (Otomatis, Platform Pemutar, LRCLIB, Netease, Lyrics.ovh).
 * Jika sedang offline atau tidak ditemukan, APK tetap jalan normal (tampil kontrol Play/Pause/Prev/Next).
 */
object LyricRepository {
    private val cache = ConcurrentHashMap<String, SyncedLyrics>()
    private val timeTagRegex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?]""")
    private val wordTagRegex = Regex("""<(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?>\s*([^<\n]+)""")

    suspend fun getLyrics(
        title: String,
        artist: String,
        durationMs: Long,
        source: String,
        platformPayload: String?,
        romanize: Boolean,
        context: Context? = null
    ): SyncedLyrics? = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        val cleanArtist = artist.trim()
        val cacheKey = "$source|${cleanArtist.lowercase()}|${cleanTitle.lowercase()}|$romanize"
        cache[cacheKey]?.let { return@withContext it }

        if (context != null) {
            CacheManager.loadLyrics(context, cleanTitle, cleanArtist, source, romanize)?.let { diskCached ->
                cache[cacheKey] = diskCached
                return@withContext diskCached
            }
        }

        val result: SyncedLyrics? = when (source) {
            Prefs.LYRIC_SRC_PLAYER -> parseFromPlatform(cacheKey, platformPayload, durationMs, romanize)
            Prefs.LYRIC_SRC_LRCLIB -> fetchLrcLib(cleanTitle, cleanArtist, durationMs, cacheKey, romanize)
            Prefs.LYRIC_SRC_NETEASE -> fetchNetease(cleanTitle, cleanArtist, durationMs, cacheKey, romanize)
            Prefs.LYRIC_SRC_LYRICSOVH -> fetchLyricsOvh(cleanTitle, cleanArtist, durationMs, cacheKey, romanize)
            else -> {
                // Otomatis: coba Platform Pemutar -> LRCLIB -> Netease -> Lyrics.ovh
                parseFromPlatform(cacheKey, platformPayload, durationMs, romanize)
                    ?: fetchLrcLib(cleanTitle, cleanArtist, durationMs, cacheKey, romanize)
                    ?: fetchNetease(cleanTitle, cleanArtist, durationMs, cacheKey, romanize)
                    ?: fetchLyricsOvh(cleanTitle, cleanArtist, durationMs, cacheKey, romanize)
            }
        }

        if (result != null) {
            cache[cacheKey] = result
            if (context != null) {
                CacheManager.saveLyrics(context, cleanTitle, cleanArtist, source, romanize, result)
            }
        }
        result
    }

    fun clearCache() {
        cache.clear()
    }

    private fun parseFromPlatform(
        key: String,
        payload: String?,
        durationMs: Long,
        romanize: Boolean
    ): SyncedLyrics? {
        val raw = payload?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val text = if (romanize) transliterateIfNeeded(raw) else raw
        val synced = parseLrc(text, durationMs)
        if (synced.isNotEmpty()) return SyncedLyrics(key, synced, isFallbackFlow = false)
        val plain = distributePlainLyrics(text, durationMs)
        return if (plain.isNotEmpty()) SyncedLyrics(key, plain, isFallbackFlow = false) else null
    }

    private fun cleanArtist(raw: String): String =
        raw.replace(Regex("""(?i)\s*-\s*topic$"""), "")
            .replace(Regex("""(?i)\s*(feat\.?|ft\.?).*"""), "")
            .substringBefore(",")
            .substringBefore("&")
            .trim()

    private fun fetchLrcLib(
        title: String,
        artist: String,
        durationMs: Long,
        key: String,
        romanize: Boolean
    ): SyncedLyrics? {
        val variants = buildTitleVariations(title)
        val cArtist = cleanArtist(artist)
        val durSec = (durationMs / 1000L).coerceAtLeast(0L)

        // 1) Exact /api/get first when we have artist + duration
        for (v in variants.take(2)) {
            if (cArtist.isNotEmpty() && durSec > 0) {
                try {
                    val qTitle = URLEncoder.encode(v, "UTF-8")
                    val qArtist = URLEncoder.encode(cArtist, "UTF-8")
                    val body = httpGet("https://lrclib.net/api/get?track_name=$qTitle&artist_name=$qArtist&duration=$durSec")
                    if (!body.isNullOrBlank() && body.trimStart().startsWith("{")) {
                        parseLrcLibObject(JSONObject(body), key, durationMs, romanize)?.let { return it }
                    }
                } catch (_: Throwable) {}
            }
        }

        // 2) Fallback /api/search?q=... (handles slight duration mismatch / YouTube / TikTok titles)
        for (v in variants.take(3)) {
            try {
                val query = listOf(v, cArtist).filter { it.isNotBlank() }.joinToString(" ")
                val q = URLEncoder.encode(query, "UTF-8")
                val body = httpGet("https://lrclib.net/api/search?q=$q") ?: continue
                if (!body.trimStart().startsWith("[")) continue
                val arr = JSONArray(body)
                var bestSynced: SyncedLyrics? = null
                var bestSyncedDiff = Double.MAX_VALUE
                var bestPlain: SyncedLyrics? = null
                val normArtistTokens = cArtist.lowercase().split(Regex("\\s+")).filter { it.length >= 2 }
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val objArtist = obj.optString("artistName", "").lowercase()
                    val objDurSec = obj.optDouble("duration", -1.0)
                    val artistMatches = normArtistTokens.isEmpty() || normArtistTokens.any { objArtist.contains(it) }
                    val diff = if (durSec > 0L && objDurSec > 0.0) kotlin.math.abs(objDurSec - durSec) else 0.0
                    val durMatches = durSec <= 0L || objDurSec <= 0.0 || diff <= 15.0
                    if (!artistMatches && !durMatches) continue
                    if (normArtistTokens.isNotEmpty() && !artistMatches) continue
                    val hasSynced = obj.optString("syncedLyrics", "").isNotBlank()
                    val parsed = parseLrcLibObject(obj, key, durationMs, romanize) ?: continue
                    if (hasSynced && diff < bestSyncedDiff) {
                        bestSynced = parsed
                        bestSyncedDiff = diff
                    } else if (!hasSynced && bestPlain == null) {
                        bestPlain = parsed
                    }
                }
                if (bestSynced != null) return bestSynced
                if (bestPlain != null) return bestPlain
            } catch (_: Throwable) {}
        }
        return null
    }

    private fun parseLrcLibObject(obj: JSONObject, key: String, durationMs: Long, romanize: Boolean): SyncedLyrics? {
        val synced = obj.optString("syncedLyrics", "")
        if (synced.isNotBlank()) {
            val text = if (romanize) transliterateIfNeeded(synced) else synced
            val lines = parseLrc(text, durationMs)
            if (lines.isNotEmpty()) return SyncedLyrics(key, lines, isFallbackFlow = false)
        }
        val plain = obj.optString("plainLyrics", "")
        if (plain.isNotBlank()) {
            val text = if (romanize) transliterateIfNeeded(plain) else plain
            val lines = distributePlainLyrics(text, durationMs)
            if (lines.isNotEmpty()) return SyncedLyrics(key, lines, isFallbackFlow = false)
        }
        return null
    }

    private fun fetchNetease(
        title: String,
        artist: String,
        durationMs: Long,
        key: String,
        romanize: Boolean
    ): SyncedLyrics? {
        return try {
            val q = URLEncoder.encode("$title $artist".trim(), "UTF-8")
            val searchBody = httpGet("https://music.163.com/api/search/get?s=$q&type=1&limit=3") ?: return null
            val songs = JSONObject(searchBody).optJSONObject("result")?.optJSONArray("songs") ?: return null
            if (songs.length() == 0) return null
            val songId = songs.getJSONObject(0).optLong("id", 0L)
            if (songId <= 0L) return null

            val lyricBody = httpGet("https://music.163.com/api/song/lyric?id=$songId&lv=1&tv=1") ?: return null
            val root = JSONObject(lyricBody)
            val lrc = root.optJSONObject("lrc")?.optString("lyric", "").orEmpty()
            if (lrc.isBlank()) return null
            val text = if (romanize) transliterateIfNeeded(lrc) else lrc
            val lines = parseLrc(text, durationMs)
            if (lines.isNotEmpty()) SyncedLyrics(key, lines, isFallbackFlow = false) else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun fetchLyricsOvh(
        title: String,
        artist: String,
        durationMs: Long,
        key: String,
        romanize: Boolean
    ): SyncedLyrics? {
        val cArtist = cleanArtist(artist)
        if (cArtist.isBlank() || title.isBlank()) return null
        for (v in buildTitleVariations(title).take(2)) {
            try {
                val encArtist = URLEncoder.encode(cArtist, "UTF-8").replace("+", "%20")
                val encTitle = URLEncoder.encode(v, "UTF-8").replace("+", "%20")
                val body = httpGet("https://api.lyrics.ovh/v1/$encArtist/$encTitle") ?: continue
                val raw = JSONObject(body).optString("lyrics", "")
                if (raw.isBlank()) continue
                val text = if (romanize) transliterateIfNeeded(raw) else raw
                val lines = distributePlainLyrics(text, durationMs)
                if (lines.isNotEmpty()) return SyncedLyrics(key, lines, isFallbackFlow = false)
            } catch (_: Throwable) {}
        }
        return null
    }

    private fun buildTitleVariations(raw: String): List<String> {
        val list = LinkedHashSet<String>()
        val trimmed = raw.trim()
        if (trimmed.isNotEmpty()) list.add(trimmed)
        val noParens = trimmed.replace(Regex("""\s*[\(\[].*?[\)\]]"""), "").trim()
        if (noParens.isNotEmpty()) list.add(noParens)
        val stripped = noParens
            .replace(Regex("""(?i)\s*(feat\.?|ft\.?|official|audio|video|lyrics?|mv|remix|slowed|reverb|sped\s*up|speed\s*up|nightcore|version|ver\.?|live|acoustic|cover|tiktok).*"""), "")
            .trim()
        if (stripped.isNotEmpty()) list.add(stripped)
        if (stripped.contains(" - ")) {
            val after = stripped.substringAfter(" - ").trim()
            val before = stripped.substringBefore(" - ").trim()
            if (after.isNotEmpty()) list.add(after)
            if (before.isNotEmpty()) list.add(before)
        }
        return list.toList()
    }

    private fun httpGet(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6500
                readTimeout = 6500
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Alat-iOS/1.0 (Android; https://github.com/langsukaastronomy/Update-)")
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun parseLrc(rawLrc: String, totalDurationMs: Long): List<LyricLine> {
        val rawEntries = ArrayList<Pair<Long, String>>()
        rawLrc.lines().forEach { line ->
            val matches = timeTagRegex.findAll(line).toList()
            if (matches.isEmpty()) return@forEach
            val text = line.replace(timeTagRegex, "").trim()
            for (m in matches) {
                val min = m.groupValues[1].toLongOrNull() ?: 0L
                val sec = m.groupValues[2].toLongOrNull() ?: 0L
                val fracStr = m.groupValues[3]
                val ms = when (fracStr.length) {
                    0 -> 0L
                    1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                    else -> (fracStr.take(3).toLongOrNull() ?: 0L)
                }
                rawEntries.add((min * 60_000L + sec * 1000L + ms) to text)
            }
        }
        rawEntries.sortBy { it.first }
        if (rawEntries.isEmpty()) return emptyList()

        val result = ArrayList<LyricLine>()
        for (i in rawEntries.indices) {
            val (startMs, rawText) = rawEntries[i]
            val nextStart = if (i + 1 < rawEntries.size) rawEntries[i + 1].first else maxOf(startMs + 4500L, totalDurationMs)
            val endMs = maxOf(startMs + 800L, nextStart)
            if (rawText.isBlank()) {
                result.add(LyricLine(startMs, endMs, "", emptyList(), isInstrumentalBreak = true))
            } else {
                val words = buildWordTimings(rawText, startMs, endMs)
                result.add(LyricLine(startMs, endMs, words.joinToString(" ") { it.text }, words, isInstrumentalBreak = false))
            }
        }
        return result
    }

    private fun buildWordTimings(rawText: String, startMs: Long, endMs: Long): List<LyricWord> {
        val enhancedMatches = wordTagRegex.findAll(rawText).toList()
        if (enhancedMatches.isNotEmpty()) {
            val words = ArrayList<LyricWord>()
            for (i in enhancedMatches.indices) {
                val m = enhancedMatches[i]
                val min = m.groupValues[1].toLongOrNull() ?: 0L
                val sec = m.groupValues[2].toLongOrNull() ?: 0L
                val frac = m.groupValues[3]
                val ms = when (frac.length) {
                    0 -> 0L
                    1 -> (frac.toLongOrNull() ?: 0L) * 100L
                    2 -> (frac.toLongOrNull() ?: 0L) * 10L
                    else -> frac.take(3).toLongOrNull() ?: 0L
                }
                val wStart = min * 60_000L + sec * 1000L + ms
                val wEnd = if (i + 1 < enhancedMatches.size) {
                    val nm = enhancedMatches[i + 1]
                    val nMin = nm.groupValues[1].toLongOrNull() ?: 0L
                    val nSec = nm.groupValues[2].toLongOrNull() ?: 0L
                    val nFrac = nm.groupValues[3]
                    val nMs = when (nFrac.length) {
                        0 -> 0L
                        1 -> (nFrac.toLongOrNull() ?: 0L) * 100L
                        2 -> (nFrac.toLongOrNull() ?: 0L) * 10L
                        else -> nFrac.take(3).toLongOrNull() ?: 0L
                    }
                    maxOf(wStart + 150L, nMin * 60_000L + nSec * 1000L + nMs)
                } else maxOf(wStart + 250L, endMs)
                words.add(LyricWord(m.groupValues[4].trim(), wStart, wEnd))
            }
            return words
        }

        val tokens = rawText.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return emptyList()
        val span = (endMs - startMs).coerceAtLeast(400L)
        val activeSpan = (span * 0.90).toLong().coerceAtLeast(350L)
        val weights = tokens.mapIndexed { idx, w ->
            val base = w.length.coerceIn(2, 12).toFloat()
            if (idx == tokens.lastIndex) base * 1.35f else base
        }
        val totalW = weights.sum().coerceAtLeast(1f)
        val words = ArrayList<LyricWord>(tokens.size)
        var cursor = startMs
        for (i in tokens.indices) {
            val dur = ((weights[i] / totalW) * activeSpan).toLong().coerceAtLeast(120L)
            val wEnd = if (i == tokens.lastIndex) endMs else (cursor + dur).coerceAtMost(endMs)
            words.add(LyricWord(tokens[i], cursor, wEnd))
            cursor = wEnd
        }
        return words
    }

    private fun distributePlainLyrics(plain: String, durationMs: Long): List<LyricLine> {
        val rawLines = plain.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (rawLines.isEmpty()) return emptyList()
        val total = if (durationMs > 15_000L) durationMs else rawLines.size * 3500L
        val step = total / rawLines.size
        return rawLines.mapIndexed { idx, text ->
            val start = idx * step
            val end = start + step
            LyricLine(start, end, text, buildWordTimings(text, start, end), isInstrumentalBreak = false)
        }
    }

    fun resolveIndices(lyrics: SyncedLyrics?, positionMs: Long): Pair<Int, Int> {
        if (lyrics == null || lyrics.lines.isEmpty()) return 0 to 0
        val lines = lyrics.lines
        val lineIdx = lines.indexOfLast { positionMs >= it.startMs }
        if (lineIdx < 0) return -1 to 0
        val line = lines[lineIdx]
        if (line.words.isEmpty()) return lineIdx to 0
        val wordIdx = line.words.indexOfLast { positionMs >= it.startMs }.coerceAtLeast(0)
        return lineIdx to wordIdx
    }

    private fun transliterateIfNeeded(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch.code) {
                in 0xAC00..0xD7A3 -> sb.append(hangulSyllableToRomaji(ch.code))
                in 0x3041..0x3096 -> sb.append(kanaToRomaji(ch))
                in 0x30A1..0x30F6 -> sb.append(kanaToRomaji((ch.code - 0x60).toChar()))
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun hangulSyllableToRomaji(code: Int): String {
        val initials = arrayOf("g", "kk", "n", "d", "tt", "r", "m", "b", "pp", "s", "ss", "", "j", "jj", "ch", "k", "t", "p", "h")
        val medials = arrayOf("a", "ae", "ya", "yae", "eo", "e", "yeo", "ye", "o", "wa", "wae", "oe", "yo", "u", "wo", "we", "wi", "yu", "eu", "ui", "i")
        val finals = arrayOf("", "k", "k", "ks", "n", "nj", "nh", "t", "l", "lk", "lm", "lb", "ls", "lt", "lp", "lh", "m", "p", "ps", "t", "ss", "ng", "t", "t", "k", "t", "p", "h")
        val idx = code - 0xAC00
        return initials[idx / (21 * 28)] + medials[(idx % (21 * 28)) / 28] + finals[idx % 28]
    }

    private fun kanaToRomaji(ch: Char): String = when (ch) {
        'あ' -> "a"; 'い' -> "i"; 'う' -> "u"; 'え' -> "e"; 'お' -> "o"
        'か' -> "ka"; 'き' -> "ki"; 'く' -> "ku"; 'け' -> "ke"; 'こ' -> "ko"
        'さ' -> "sa"; 'し' -> "shi"; 'す' -> "su"; 'せ' -> "se"; 'そ' -> "so"
        'た' -> "ta"; 'ち' -> "chi"; 'つ' -> "tsu"; 'て' -> "te"; 'と' -> "to"
        'な' -> "na"; 'に' -> "ni"; 'ぬ' -> "nu"; 'ね' -> "ne"; 'の' -> "no"
        'は' -> "ha"; 'ひ' -> "hi"; 'ふ' -> "fu"; 'へ' -> "he"; 'ほ' -> "ho"
        'ま' -> "ma"; 'み' -> "mi"; 'む' -> "mu"; 'め' -> "me"; 'も' -> "mo"
        'や' -> "ya"; 'ゆ' -> "yu"; 'よ' -> "yo"
        'ら' -> "ra"; 'り' -> "ri"; 'る' -> "ru"; 'れ' -> "re"; 'ろ' -> "ro"
        'わ' -> "wa"; 'を' -> "o"; 'ん' -> "n"
        'が' -> "ga"; 'ぎ' -> "gi"; 'ぐ' -> "gu"; 'げ' -> "ge"; 'ご' -> "go"
        'ざ' -> "za"; 'じ' -> "ji"; 'ず' -> "zu"; 'ぜ' -> "ze"; 'ぞ' -> "zo"
        'だ' -> "da"; 'ぢ' -> "ji"; 'づ' -> "zu"; 'で' -> "de"; 'ど' -> "do"
        'ば' -> "ba"; 'び' -> "bi"; 'ぶ' -> "bu"; 'べ' -> "be"; 'ぼ' -> "bo"
        'ぱ' -> "pa"; 'ぴ' -> "pi"; 'ぷ' -> "pu"; 'ぺ' -> "pe"; 'ぽ' -> "po"
        else -> ch.toString()
    }
}
