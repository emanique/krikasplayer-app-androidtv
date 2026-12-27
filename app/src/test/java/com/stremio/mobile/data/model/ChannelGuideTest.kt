package com.stremio.mobile.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChannelGuideTest {
    private val body = """{"meta":{"id":"c","name":"Channel","poster":"http://x/p.png","videos":[
        {"id":"2","title":"News","startTime":"2026-12-27T17:00:00+01:00","endTime":"2026-12-27T17:30:00+01:00"},
        {"id":"1","title":"Film","overview":"About","startTime":"2026-12-27T15:00:00.000Z","endTime":"2026-12-27T16:00:00Z"},
        {"id":"3","title":"Without times"}]}}"""

    @Test
    fun programmesAreInOrderAndHaveTimes() {
        val guide = ChannelGuide.parse(body)
        assertEquals("http://x/p.png", guide.logo)
        assertEquals(listOf("Film", "News"), guide.programmes.map { it.title })
        val film = guide.programmes.first()
        assertEquals("About", film.description)
        assertEquals(film.endMs, guide.programmes[1].startMs)
        val half = film.startMs + 1_800_000
        assertEquals(film, guide.current(half))
        assertEquals(0.5f, film.progress(half), 0.001f)
        assertEquals("News", guide.current(film.endMs)?.title)
        assertEquals(listOf("News"), guide.fromNow(film.endMs).map { it.title })
    }

    @Test
    fun aChannelWithoutScheduleIsNotAnError() {
        assertNull(ChannelGuide.parse("""{"meta":{"id":"c","name":"Channel"}}""").current(0))
        assertNull(ChannelGuide.parseTime("soon"))
    }
}
