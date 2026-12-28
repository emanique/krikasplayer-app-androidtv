package com.stremio.mobile.core

import org.junit.Assert.assertEquals
import org.junit.Test

class I18nTest {
    @Test
    fun `values go where the text has a mark, and any other percent stays`() {
        assertEquals("A enviar: 40%", fill("A enviar: %s%", arrayOf(40)))
        assertEquals("%s de 2", fill("%s de %s", arrayOf<Any?>("%s", 2)))
        assertEquals("100%", fill("100%", arrayOf()))
    }

    @Test
    fun `starts in the language of the device, or else in English`() {
        assertEquals("por", AppLanguage.ofDevice("pt"))
        assertEquals("eng", AppLanguage.ofDevice("ja"))
    }

    @Test
    fun `without a translation the English text stays`() {
        assertEquals("Season 2", tr("Season %s", 2))
        assertEquals(mapOf("Search" to "Pesquisar"), AppLanguage.parse("""{"Search":"Pesquisar"}"""))
    }
}
