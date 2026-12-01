package com.scurab.android.zumpareader.util

import java.nio.charset.Charset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * The hand-rolled Latin-2 table exists because `java.nio.charset` does not survive the move off the
 * JVM. While the tests still run on the JVM the JDK's own charset is available as an oracle, so the
 * table is checked against it rather than against a second copy of itself. These are the tests to
 * keep - as `androidTest`, or as fixed byte-vector assertions - once the code moves to `commonMain`.
 *
 * Decoding only: the forum is UTF-8 now and the encoding half of the table went with the switch.
 */
class Latin2Test {

    private val jdk: Charset = Charset.forName("ISO-8859-2")

    @Test
    fun `every one of the 256 bytes decodes to what the jdk charset says`() {
        val bytes = ByteArray(256) { it.toByte() }
        assertEquals(String(bytes, jdk), bytes.decodeLatin2())
    }

    @Test
    fun `code points walk surrogate pairs as one unit`() {
        val emoji = "😀" // U+1F600
        assertEquals(0x1F600, emoji.codePointAtIndex(0))
        assertEquals(2, charCount(emoji.codePointAtIndex(0)))
        assertEquals(1, charCount('a'.code))
    }
}
