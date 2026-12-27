package com.stremio.mobile.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

class ChannelGuideSourceTest {
    @Test
    fun theChannelIsAskedToItsOwnAddon() {
        assertEquals(
            "https://192.0.2.1:12470/iptv/abc/meta/tv/iptv%3A1%2F2.json",
            ChannelGuideSource.address("https://192.0.2.1:12470/iptv/abc/manifest.json", "tv", "iptv:1/2"),
        )
    }
}
