package com.langfansastronomy.dynamicisland.lyrics

data class LyricWord(
    val text: String,
    val startMs: Long,
    val endMs: Long
)

data class LyricLine(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val words: List<LyricWord>,
    val isInstrumentalBreak: Boolean = false
)

data class SyncedLyrics(
    val trackKey: String,
    val lines: List<LyricLine>,
    val isFallbackFlow: Boolean = false
)
