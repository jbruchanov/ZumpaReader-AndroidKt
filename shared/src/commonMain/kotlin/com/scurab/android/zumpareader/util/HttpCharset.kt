package com.scurab.android.zumpareader.util

/**
 * Decodes a response body with the charset its `Content-Type` header names.
 *
 * The forum served ISO-8859-2 for its whole life and then switched to UTF-8 without warning, which
 * is exactly what a hard-coded charset cannot survive - so the header decides. A response that
 * names no charset is decoded as Latin-2, which is what the forum sent back when it still declared
 * nothing, and so is a charset this does not know: every byte is valid Latin-2, so it always
 * produces a string rather than failing.
 */
fun ByteArray.decodeHttpBody(contentType: String?): String =
    when (contentType.httpCharsetOrNull()) {
        in UTF_8_NAMES -> decodeToString()
        else -> decodeLatin2()
    }

/** The lowercased `charset` parameter of a `Content-Type`, or `null` when it carries none. */
fun String?.httpCharsetOrNull(): String? {
    val header = this ?: return null
    for (part in header.split(';')) {
        val param = part.trim()
        if (!param.startsWith(CHARSET_PARAM, ignoreCase = true)) {
            continue
        }
        return param.substring(CHARSET_PARAM.length)
            .trim()
            .trim('"')
            .lowercase()
            .takeIf { it.isNotEmpty() }
    }
    return null
}

private const val CHARSET_PARAM = "charset="
private val UTF_8_NAMES = setOf("utf-8", "utf8")
