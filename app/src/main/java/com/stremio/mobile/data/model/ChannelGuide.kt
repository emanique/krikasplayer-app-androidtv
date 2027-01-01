package com.stremio.mobile.data.model

import com.stremio.mobile.core.extensions.optNullableString
import java.text.SimpleDateFormat
import java.util.Locale
import org.json.JSONObject

data class Programme(
    val title: String,
    val description: String?,
    val startMs: Long,
    val endMs: Long,
    val thumbnail: String? = null,
) {
    fun isOn(nowMs: Long): Boolean = nowMs in startMs until endMs

    /** From 0 to 1, how much of it has passed. */
    fun progress(nowMs: Long): Float = ((nowMs - startMs).toFloat() / (endMs - startMs)).coerceIn(0f, 1f)
}

/** What a television channel shows, in order. */
data class ChannelGuide(
    val name: String,
    val logo: String?,
    val programmes: List<Programme>,
) {
    fun current(nowMs: Long): Programme? = programmes.firstOrNull { it.isOn(nowMs) }

    /** What is on and what comes after. */
    fun fromNow(nowMs: Long): List<Programme> = programmes.filter { it.endMs > nowMs }

    companion object {
        /** Reads the answer of an add-on about a channel, whose videos are the programmes. */
        fun parse(body: String): ChannelGuide {
            val meta = JSONObject(body).getJSONObject("meta")
            val videos = meta.optJSONArray("videos")
            val programmes = (0 until (videos?.length() ?: 0)).mapNotNull { index ->
                val video = videos?.optJSONObject(index) ?: return@mapNotNull null
                val start = parseTime(video.optNullableString("startTime")) ?: return@mapNotNull null
                val end = parseTime(video.optNullableString("endTime")) ?: return@mapNotNull null
                if (end <= start) return@mapNotNull null
                Programme(
                    title = video.optNullableString("title") ?: video.optNullableString("name") ?: "",
                    description = video.optNullableString("overview") ?: video.optNullableString("description"),
                    startMs = start,
                    endMs = end,
                    thumbnail = video.optNullableString("thumbnail"),
                )
            }
            return ChannelGuide(
                name = meta.optString("name"),
                logo = meta.optNullableString("logo") ?: meta.optNullableString("poster"),
                programmes = programmes.sortedBy { it.startMs },
            )
        }

        /** An RFC 3339 time, with or without fractions of a second. */
        internal fun parseTime(value: String?): Long? {
            val withoutFraction = value?.replace(FRACTION, "") ?: return null
            return runCatching {
                SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.ROOT).parse(withoutFraction)?.time
            }.getOrNull()
        }

        private val FRACTION = Regex("\\.\\d+")
    }
}
