package com.stremio.mobile.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerSearchTest {
    @Test
    fun asksEachNetworkOnce() {
        val all = ServerSearch.candidates(listOf("192.168.1.249", "192.168.1.20"))
        assertEquals(254, all.size)
        assertEquals("192.168.1.1", all.first())
    }

    @Test
    fun knowsAServerByItsAddress() {
        assertTrue(ServerSearch.isAt("https://192.168.1.24:12470", "192.168.1.24"))
        assertTrue(ServerSearch.isAt("http://192.168.1.24:11470", "192.168.1.24"))
        assertFalse(ServerSearch.isAt("https://192.168.1.20:12470", "192.168.1.24"))
    }

    @Test
    fun keepsTheSavedAddressUnlessTheServerNowHasACertificate() {
        val secure = "https://192.168.1.24:12470"
        val plain = "http://192.168.1.24:11470"
        fun address(isSecure: Boolean, saved: String) = ServerSearch.addressFor(
            FoundServer("name", "1", "192.168.1.24", plain, isSecure),
            ServerSelection(saved, listOf(ServerSelectionStore.LOCAL_URL, saved)),
        )
        assertEquals(secure, address(isSecure = true, saved = secure))
        assertEquals(plain, address(isSecure = false, saved = plain))
        // The plain one is where the certificate is read when the person chooses the server.
        assertEquals(plain, address(isSecure = true, saved = plain))
    }
}
