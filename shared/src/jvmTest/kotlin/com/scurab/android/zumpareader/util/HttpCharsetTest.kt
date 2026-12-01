package com.scurab.android.zumpareader.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

/**
 * The forum switched from ISO-8859-2 to UTF-8, so the same Czech text arrives as two different byte
 * sequences depending on what the response declares. These check that the header is what decides.
 */
class HttpCharsetTest {

    private val czech = "Příliš žluťoučký kůň"

    private val latin2 = czech.toByteArray(charset("ISO-8859-2"))
    private val utf8 = czech.toByteArray(Charsets.UTF_8)

    @Test
    fun `a utf-8 page is decoded as utf-8`() {
        assertEquals(czech, utf8.decodeHttpBody("text/html; charset=UTF-8"))
    }

    @Test
    fun `a latin-2 page is still decoded as latin-2`() {
        assertEquals(czech, latin2.decodeHttpBody("text/html; charset=iso-8859-2"))
    }

    @Test
    fun `a response declaring no charset falls back to latin-2`() {
        assertEquals(czech, latin2.decodeHttpBody("text/html"))
    }

    @Test
    fun `a response with no content type at all falls back to latin-2`() {
        assertEquals(czech, latin2.decodeHttpBody(null))
    }

    @Test
    fun `a charset nothing here implements falls back to latin-2 rather than failing`() {
        assertEquals(czech, latin2.decodeHttpBody("text/html; charset=windows-1250"))
    }

    @Test
    fun `the hyphenless utf8 spelling counts as utf-8`() {
        assertEquals(czech, utf8.decodeHttpBody("text/html; charset=utf8"))
    }

    @Test
    fun `the header is load-bearing and not a formality`() {
        //a utf-8 page read with the fallback is the mojibake this change exists to stop
        assertNotEquals(czech, utf8.decodeHttpBody("text/html"))
    }

    //region header parsing
    @Test
    fun `the charset parameter is read case-insensitively and lowercased`() {
        assertEquals("utf-8", "text/html; CharSet=UTF-8".httpCharsetOrNull())
    }

    @Test
    fun `a quoted charset loses its quotes`() {
        assertEquals("utf-8", "text/html; charset=\"utf-8\"".httpCharsetOrNull())
    }

    @Test
    fun `a charset after another parameter is still found`() {
        assertEquals("utf-8", "text/html; boundary=xyz; charset=utf-8".httpCharsetOrNull())
    }

    @Test
    fun `a header with no charset parameter has none`() {
        assertNull("text/html".httpCharsetOrNull())
    }

    @Test
    fun `an empty charset parameter counts as none`() {
        assertNull("text/html; charset=".httpCharsetOrNull())
    }

    @Test
    fun `a parameter merely ending in charset is not mistaken for one`() {
        assertNull("text/html; xcharset=utf-8".httpCharsetOrNull())
    }
    //endregion
}
