package com.scurab.android.zumpareader.util

import kotlin.test.Test
import kotlin.test.assertEquals
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * The forum's charset is UTF-8. What matters is not the exact escape but that the value survives
 * the round trip the backend does - percent-decode as UTF-8 - with the characters still
 * identifiable.
 */
class HttpEncodingTest {

    private fun String.decoded(): String = URLDecoder.decode(this, "UTF-8")

    @Test
    fun `ascii is unchanged`() {
        assertEquals("hello", "hello".encodeHttp())
    }

    @Test
    fun `czech diacritics survive the round trip`() {
        val text = "Příliš žluťoučký kůň úpěl ďábelské ódy"
        assertEquals(text, text.encodeHttp().decoded())
    }

    @Test
    fun `a diacritic goes out as its utf-8 bytes and not as a latin-2 one`() {
        //%C4%9B is utf-8 for 'ě' - %EC was the latin-2 byte the forum no longer understands
        assertEquals("%C4%9B", "ě".encodeHttp())
    }

    @Test
    fun `characters outside latin-2 no longer need escaping at all`() {
        assertEquals("П", "П".encodeHttp().decoded())
        assertEquals("€", "€".encodeHttp().decoded())
    }

    @Test
    fun `an emoji still becomes a numeric character reference`() {
        //utf-8 could carry it - the forum's store is what has only ever held references
        assertEquals("&#128512;", "😀".encodeHttp().decoded())
    }

    @Test
    fun `a surrogate pair produces one reference and not two`() {
        assertEquals(1, Regex("&#\\d+;").findAll("😀".encodeHttp().decoded()).count())
    }

    @Test
    fun `only the astral characters are replaced`() {
        assertEquals("ahoj &#128512; světe", "ahoj 😀 světe".encodeHttp().decoded())
    }

    @Test
    fun `spaces still become plus signs so the form body is unchanged for plain text`() {
        assertEquals("a+b", "a b".encodeHttp())
    }

    @Test
    fun `an ampersand the user typed is percent encoded and not treated as markup`() {
        assertEquals("%26", "&".encodeHttp())
    }

    @Test
    fun `percent encoding matches the url encoder it stands in for`() {
        val samples = listOf(
            "hello",
            "a b",
            "&",
            "a+b",
            "Příliš žluťoučký kůň",
            "Жирный шрифт",
            "!~'()*-._",
            "a/b?c=d#e",
            " ",
            "line\nbreak",
            "😀",
        )
        for (sample in samples) {
            assertEquals(URLEncoder.encode(sample, "UTF-8"), sample.percentEncodeUtf8(), sample)
        }
    }
}
