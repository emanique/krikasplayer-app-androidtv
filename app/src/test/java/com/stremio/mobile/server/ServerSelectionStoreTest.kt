package com.stremio.mobile.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerSelectionStoreTest {
    @Test
    fun normalizesAddresses() {
        assertEquals("http://192.168.1.10:11470", ServerSelectionStore.normalize(" 192.168.1.10:11470/ "))
        assertEquals("http://192.168.1.10:11470", ServerSelectionStore.normalize("192.168.1.10"))
        assertEquals("http://192.168.1.10", ServerSelectionStore.normalize("http://192.168.1.10"))
        assertEquals("https://192-0-2-10.example.org:12470", ServerSelectionStore.normalize("https://192-0-2-10.example.org:12470/web/#/"))
        assertEquals("https://example.com", ServerSelectionStore.normalize("https://Example.com:443/"))
        assertEquals(ServerSelectionStore.LOCAL_URL, ServerSelectionStore.normalize("http://localhost:11470"))
    }

    @Test
    fun rejectsInvalidAddresses() {
        assertNull(ServerSelectionStore.normalize(""))
        assertNull(ServerSelectionStore.normalize("ftp://192.168.1.10"))
        assertNull(ServerSelectionStore.normalize("not a server"))
    }

    @Test
    fun forgetsTheCertificateNamesOfTheOldVersions() {
        assertEquals(
            "http://192.168.1.10:11470",
            ServerSelectionStore.withoutCertificateName("https://192-168-1-10.0123abc.example.net:12470"),
        )
        for (url in listOf("https://192.168.1.10:12470", "http://192.168.1.10:11470", "https://tv.example.net")) {
            assertEquals(url, ServerSelectionStore.withoutCertificateName(url))
        }
    }
}
