package com.stremio.mobile.data.repository

import java.util.Date
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ForgetChannelTest {
    @Test
    fun `a channel loses when it was watched and keeps the rest`() {
        val item = JSONObject("""{"_id":"c1","type":"tv","temp":true,"_mtime":"2026-01-01T00:00:00Z","state":{"timeOffset":9,"lastWatched":"2026-01-01T00:00:00Z","videoId":"c1"}}""")
        val changed = AccountApi.withoutWatching(item, Date(1_767_571_200_000))
        assertEquals("2026-01-05T00:00:00.000Z", changed.getString("_mtime"))
        val state = changed.getJSONObject("state")
        assertEquals(0, state.getInt("timeOffset"))
        assertTrue(state.has("lastWatched") && state.isNull("lastWatched"))
        assertEquals("c1", state.getString("videoId"))
        assertTrue(changed.getBoolean("temp"))
    }
}
