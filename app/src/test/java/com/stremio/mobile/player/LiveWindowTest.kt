package com.stremio.mobile.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveWindowTest {
    @Test
    fun smallDelaysCountAsLive() {
        val window = LiveWindow(startMs = 0, endMs = 60_000)
        assertTrue(window.isSeekable)
        assertEquals(0L, window.delayMs(55_000))
        assertEquals(0L, window.delayMs(63_000))
        assertEquals(20_000L, window.delayMs(40_000))
    }

    @Test
    fun theNewestPartOfTheMpvCacheIsTheBroadcast() {
        val state = """{"cache-end":99,"seekable-ranges":[{"start":70.5,"end":126.0},{"start":10,"end":30}]}"""
        assertEquals(LiveWindow(70_500, 120_000), LiveWindow.ofMpvCache(state, cushionMs = 6_000))
        assertFalse(LiveWindow.ofMpvCache("""{"seekable-ranges":[{"start":5,"end":8}]}""", 6_000)!!.isSeekable)
        assertNull(LiveWindow.ofMpvCache("""{"seekable-ranges":[]}""", 6_000))
        assertNull(LiveWindow.ofMpvCache(null, 6_000))
    }
}
