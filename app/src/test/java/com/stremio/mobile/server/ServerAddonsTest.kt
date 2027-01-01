package com.stremio.mobile.server

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerAddonsTest {
    private val central = "https://192-0-2-10.example.org:12470"
    private val local = ServerSelectionStore.LOCAL_URL

    @Test
    fun addonsOfTheCentralServerAreOnlyShownWhileItIsInUse() {
        for (path in ServerAddons.KNOWN + "server-addons/radio/manifest.json") {
            assertFalse(ServerAddons.isOfAnotherServer("$central/$path", central))
            assertTrue(ServerAddons.isOfAnotherServer("$central/$path", local))
            assertTrue(ServerAddons.isOfAnotherServer("$local/$path", central))
        }
    }

    @Test
    fun otherAddonsAreAlwaysShown() {
        assertFalse(ServerAddons.isOfAnotherServer("https://v3-cinemeta.strem.io/manifest.json", local))
        assertFalse(ServerAddons.isOfAnotherServer("$local/local-addon/manifest.json", central))
        assertFalse(ServerAddons.isOfAnotherServer(null, local))
    }

    @Test
    fun theServerSaysWhichAddonsItHas() {
        val answer = JSONObject(
            """{"paths":["myplaylist/manifest.json","/server-addons/radio/manifest.json",
                "https://elsewhere.example/server-addons/x/manifest.json","settings"]}""",
        )
        assertEquals(
            listOf("myplaylist/manifest.json", "server-addons/radio/manifest.json"),
            ServerAddons.paths(answer),
        )
        assertEquals(ServerAddons.KNOWN, ServerAddons.paths(null))
    }

    @Test
    fun theServerOfTheDeviceOnlyHasItsFilms() {
        assertEquals(listOf("myplaylist/manifest.json"), ServerAddons.paths(null, onDevice = true))
    }
}
