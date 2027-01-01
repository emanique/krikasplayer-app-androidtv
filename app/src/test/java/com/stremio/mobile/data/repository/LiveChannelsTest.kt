package com.stremio.mobile.data.repository

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Test

class LiveChannelsTest {
    @Test
    fun `the channels watched come with the last one first`() {
        fun item(id: String, type: String, lastWatched: String?, more: String = "") =
            """{"_id":"$id","type":"$type","name":"$id","poster":null$more,"state":{"timeOffset":0,"lastWatched":${lastWatched?.let { "\"$it\"" }}}}"""
        val library = JSONArray(
            listOf(
                item("old", "tv", "2026-01-01T10:00:00Z"),
                item("new", "tv", "2026-01-02T10:00:00.123Z", ""","removed":true,"temp":true"""),
                item("film", "movie", "2026-01-03T10:00:00Z"),
                item("dismissed", "tv", null),
                item("removed", "tv", "2026-01-04T10:00:00Z", ""","removed":true,"temp":false"""),
            ).joinToString(",", "[", "]"),
        )
        val channels = LiveChannels.watched(library)
        assertEquals(listOf("new", "old"), channels.map { it.id })
        assertEquals(listOf(true, true), channels.map { it.isContinueWatching && it.poster == null })
    }

    @Test
    fun `a channel belongs to the add-on that describes it, in the server in use`() {
        val addons = JSONArray(
            """[
            {"transportUrl":"https://films.example/manifest.json","manifest":{"types":["movie"],"resources":["meta"]}},
            {"transportUrl":"https://tv.example/manifest.json","manifest":{"types":["tv"],"idPrefixes":["tv:"],"resources":["stream",{"name":"meta","types":["tv"],"idPrefixes":["tv:"]}]}},
            {"transportUrl":"https://192.168.1.2:12470/iptv/manifest.json","manifest":{"types":["tv"],"idPrefixes":["iptv:"],"resources":["catalog","meta"]}}]""",
        )
        fun address(id: String) = LiveChannels.addressOf(addons, LiveChannels.watched(
            JSONArray("""[{"_id":"$id","type":"tv","name":"x","state":{"lastWatched":"2026-01-01T10:00:00Z"}}]"""),
        ).single(), "https://10.0.0.5:12470")
        assertEquals("https://tv.example/manifest.json", address("tv:1"))
        assertEquals("https://10.0.0.5:12470/iptv/manifest.json", address("iptv:1"))
        assertEquals(null, address("other:1"))
    }
}
