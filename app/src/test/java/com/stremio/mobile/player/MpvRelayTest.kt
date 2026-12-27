package com.stremio.mobile.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MpvRelayTest {
    private val request = "GET /iptv/live/1.m3u8 HTTP/1.1\r\nHost: 127.0.0.1:4000\r\nRange: bytes=5-\r\n" +
        "Connection: keep-alive\r\nX-Relay-Token: secret\r\n\r\n"

    @Test
    fun theServerReceivesItsOwnNameAndNotTheToken() {
        assertEquals(
            "GET /iptv/live/1.m3u8 HTTP/1.1\r\nHost: 192.0.2.1:12470\r\nRange: bytes=5-\r\nConnection: close\r\n\r\n",
            MpvRelay.rewriteHead(request, "secret", "192.0.2.1:12470"),
        )
    }

    @Test
    fun withoutTheTokenThereIsNoAnswer() {
        assertNull(MpvRelay.rewriteHead(request, "other", "192.0.2.1:12470"))
    }
}
