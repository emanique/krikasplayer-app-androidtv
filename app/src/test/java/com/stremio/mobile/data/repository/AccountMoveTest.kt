package com.stremio.mobile.data.repository

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountMoveTest {
    // SHA-256 of "key".
    private val session = "2c70e12b7a0646f92279f427c7b38e7334d8e5389cff167a1dc30e73f826b683"
    private val index = """{"users":{
        "m":{"id":"m","parent":null,"email":"ana@example.com","registered":"1"},
        "p":{"id":"p","parent":"m","name":"Rui","avatar":3,"registered":"2"},
        "q":{"id":"q","parent":"m","name":"Eva","pin":"hash","registered":"3"},
        "x":{"id":"x","parent":null,"email":"other@example.com","registered":"4"}
    },"sessions":{"$session":"p"}}"""
    private val library = """{"library":{"tt1":{"_id":"tt1"}},"addons":[
        {"transportUrl":"http://127.0.0.1:11470/a/manifest.json"},{"transportUrl":"https://a.example/manifest.json"}]}"""

    @Test
    fun `brings the whole account of who is logged in, without what is locked`() {
        val people = AccountMove.read(index, "key") { library }
        assertEquals(listOf("ana", "Rui", "Eva"), people.map { it.name })
        assertEquals(listOf(1, 1, 0), people.map { it.items })
        assertEquals(listOf(false, false, true), people.map { it.hasPin })
        // The title and one add-on: the other is of the device.
        assertEquals(2, people[0].data.length())
        assertEquals(3, people[1].avatar)
    }

    @Test
    fun `with several accounts and nobody logged in it brings nothing`() {
        assertTrue(AccountMove.read(index, null) { library }.isEmpty())
        assertTrue(AccountMove.read("{}", "key") { null }.isEmpty())
    }

    @Test
    fun `the add-ons of the server that is left stay with it`() {
        val addons = JSONArray(listOf("http://10.0.0.2:11470/iptv/manifest.json", "https://a.example/manifest.json").map { JSONObject().put("transportUrl", it) })
        val data = AccountMove.dataOf(JSONArray(), addons, "https://10.0.0.2:12470")
        assertEquals("https://a.example/manifest.json", data.getJSONObject(0).getString("transportUrl"))
        assertEquals(1, data.length())
    }

    @Test
    fun `whoever goes back to a server that has everything is not asked`() {
        fun item(changed: String) = JSONObject().put("_id", "tt1").put("_mtime", changed)
        fun person(name: String, data: JSONArray, items: Int = 1) = AccountOffer.Person(name, name, null, null, false, items, data)
        val old = JSONArray(listOf(item("2026-12-27T10:00:00Z")))
        val recent = JSONArray(listOf(item("2026-12-28T10:00:00Z")))
        assertEquals(false, AccountMove.isNews(AccountOffer("a", listOf(person("Ana", old))), recent, listOf("Ana")))
        assertTrue(AccountMove.isNews(AccountOffer("a", listOf(person("Ana", recent))), old, listOf("Ana")))
        assertTrue(AccountMove.isNews(AccountOffer("a", listOf(person("Ana", old))), JSONArray(), listOf("Ana")))
        assertTrue(AccountMove.isNews(AccountOffer("a", listOf(person("Ana", old), person("Rui", old))), recent, listOf("Ana")))
    }
}
