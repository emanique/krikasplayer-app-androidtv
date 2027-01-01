package com.stremio.mobile.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamLinksTest {
    @Test
    fun magnetKeepsOnlyTheTrackers() {
        assertEquals(
            "magnet:?xt=urn:btih:abc&dn=A%20film&tr=udp%3A%2F%2Ftracker.example%3A80",
            StreamLinks.magnet("abc", "A film", listOf("tracker:udp://tracker.example:80", "dht:abc")),
        )
    }

    @Test
    fun fileNamesAreValidAndKeepTheExtension() {
        assertEquals("A film 2.mkv", StreamLinks.fileName("A film: 2", "http://server/x/film.mkv?a=b", "mp4"))
        assertEquals("film.mp4", StreamLinks.fileName("film", "http://server/stream", "mp4"))
        assertEquals("film.mkv", StreamLinks.fileName("film.mkv", "film.mkv", "mp4"))
    }

    @Test
    fun onlyWholeFilesAreDownloaded() {
        fun links(url: String, isLive: Boolean = false) = StreamLinks(url, null, "film.mp4", isLive)
        assertTrue(links("http://server/film.mkv").canDownload)
        assertFalse(links("http://server/hlsv2/a/master.m3u8?x=1").canDownload)
        assertFalse(links("http://server/channel", isLive = true).canDownload)
    }

    @Test
    fun onlyWebPagesAreOpened() {
        assertTrue(isWebPage("https://example.com/configure"))
        assertTrue(isWebPage("HTTP://example.com"))
        for (other in listOf("intent://x#Intent;end", "file:///sdcard/a", "content://a/b", "javascript:1", "")) {
            assertFalse(other, isWebPage(other))
        }
    }

    @Test
    fun theServerLearnsTheTrackersOfASource() {
        assertEquals("", StreamLinks.trackersQuery(emptyList()))
        assertEquals(
            "?tr=tracker%3Ahttp%3A%2F%2Fa%2Fannounce%3Fk%3D1%262&tr=dht%3Aabc",
            StreamLinks.trackersQuery(listOf("tracker:http://a/announce?k=1&2", "dht:abc")),
        )
    }
}
