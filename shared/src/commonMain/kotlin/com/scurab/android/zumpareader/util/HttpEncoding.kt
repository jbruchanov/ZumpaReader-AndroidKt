package com.scurab.android.zumpareader.util

/**
 * Form-encodes a value the way a browser would on the forum's page.
 *
 * The forum was ISO-8859-2 and its post form carries no `accept-charset`, so a browser submitted in
 * the page's charset and the app matched it. The page is UTF-8 now, so this is too - sending
 * Latin-2 bytes to a UTF-8 backend is what turned every diacritic into mojibake.
 *
 * A `&` the user typed is left alone and percent-encoded as itself, exactly as a browser leaves it.
 */
fun String.encodeHttp(): String = escapeAstral().percentEncodeUtf8()

/**
 * Replaces every code point above the BMP - emoji, in practice - with `&#<decimal>;`.
 *
 * UTF-8 can carry them and a browser would send them raw, but every emoji the forum stores is a
 * numeric character reference, because that is what a browser had to substitute while the site was
 * still Latin-2. Whether its store takes a four-byte character is not something a client can find
 * out without posting one, and a reference is known to work.
 *
 * Iterates by code point, not by char, so an emoji's surrogate pair becomes one reference rather
 * than two broken halves.
 */
private fun String.escapeAstral(): String {
    if (all { !it.isSurrogate() }) {
        return this
    }
    val out = StringBuilder(length + BUILDER_HEADROOM)
    var i = 0
    while (i < length) {
        val codePoint = codePointAtIndex(i)
        val chars = charCount(codePoint)
        if (chars == 1) {
            out.append(this[i])
        } else {
            out.append("&#").append(codePoint).append(';')
        }
        i += chars
    }
    return out.toString()
}

/**
 * `URLEncoder.encode(this, "UTF-8")`, to the letter: space becomes `+`, the unreserved set
 * `[A-Za-z0-9.\-*_]` is passed through, and every other character is percent-encoded one UTF-8
 * byte at a time.
 */
fun String.percentEncodeUtf8(): String {
    val out = StringBuilder(length + BUILDER_HEADROOM)
    for (byte in encodeToByteArray()) {
        val value = byte.toInt() and 0xFF
        val char = value.toChar()
        when {
            char in 'a'..'z' || char in 'A'..'Z' || char in '0'..'9' || char in UNRESERVED -> out.append(char)
            char == ' ' -> out.append('+')
            else -> out.append('%').append(HEX[value shr 4]).append(HEX[value and 0x0F])
        }
    }
    return out.toString()
}

private const val UNRESERVED = ".-*_"
private const val HEX = "0123456789ABCDEF"
private const val BUILDER_HEADROOM = 16
