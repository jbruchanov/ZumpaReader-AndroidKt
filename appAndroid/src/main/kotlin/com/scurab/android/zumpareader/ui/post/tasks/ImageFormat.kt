package com.scurab.android.zumpareader.ui.post.tasks

/**
 * Whether a file is a gif, read off its first bytes.
 *
 * The header rather than `BitmapFactory.outMimeType` or the uri's extension: a gif committed by the
 * keyboard arrives under a `content://` uri with no name worth reading, and what matters here is
 * what the bytes are, not what anything calls them.
 */
object ImageFormat {

    /** Enough for the longest signature below. */
    const val HEADER_BYTES = 6

    private val GIF_SIGNATURES = listOf("GIF87a", "GIF89a").map { it.encodeToByteArray() }

    fun isGif(header: ByteArray): Boolean =
        GIF_SIGNATURES.any { signature -> header.startsWith(signature) }

    private fun ByteArray.startsWith(prefix: ByteArray): Boolean =
        size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }
}
