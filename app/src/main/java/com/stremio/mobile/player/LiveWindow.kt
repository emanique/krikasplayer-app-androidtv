package com.stremio.mobile.player

import org.json.JSONObject

/** The part of a live broadcast that can be watched now, on the same clock as the player's position. */
data class LiveWindow(val startMs: Long, val endMs: Long) {
    val isSeekable: Boolean get() = endMs - startMs >= MIN_SEEKABLE_MS

    /** How far behind the broadcast [positionMs] is; zero while it is as close as it gets. */
    fun delayMs(positionMs: Long): Long = (endMs - positionMs).takeIf { it > TOLERANCE_MS } ?: 0L

    companion object {
        private const val MIN_SEEKABLE_MS = 10_000L
        private const val TOLERANCE_MS = 8_000L

        /** mpv keeps what it already received; [cacheState] is its description of it, in JSON. */
        fun ofMpvCache(cacheState: String?, cushionMs: Long): LiveWindow? {
            val ranges = runCatching { JSONObject(cacheState.orEmpty()).getJSONArray("seekable-ranges") }.getOrNull()
                ?: return null
            // The last one is not always the newest.
            val newest = (0 until ranges.length()).map { ranges.getJSONObject(it) }.maxByOrNull { it.optDouble("end", 0.0) }
                ?: return null
            val start = (newest.optDouble("start", 0.0) * 1000).toLong()
            val end = (newest.optDouble("end", 0.0) * 1000).toLong() - cushionMs
            return LiveWindow(start, maxOf(start, end))
        }
    }
}
