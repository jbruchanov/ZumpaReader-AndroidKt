package com.scurab.android.zumpareader.ui.post.tasks

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The header is what decides whether a picture is uploaded untouched, so the signatures are checked
 * against real ones rather than against the same constants the code holds.
 */
class ImageFormatTest {

    private fun header(vararg bytes: Int) = ByteArray(bytes.size) { bytes[it].toByte() }

    @Test
    fun `the 1989 gif signature is a gif`() {
        assertTrue(ImageFormat.isGif("GIF89a".encodeToByteArray()))
    }

    @Test
    fun `the older 1987 signature is a gif too`() {
        //what a sticker saved years ago can still be
        assertTrue(ImageFormat.isGif("GIF87a".encodeToByteArray()))
    }

    @Test
    fun `the signature is only matched at the front`() {
        assertFalse(ImageFormat.isGif("xGIF89a".encodeToByteArray()))
    }

    @Test
    fun `a jpeg is not a gif`() {
        assertTrue(ImageFormat.HEADER_BYTES >= 3)
        assertFalse(ImageFormat.isGif(header(0xFF, 0xD8, 0xFF, 0xE0, 0x00, 0x10)))
    }

    @Test
    fun `a png is not a gif`() {
        assertFalse(ImageFormat.isGif(header(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A)))
    }

    @Test
    fun `a webp is not a gif`() {
        assertFalse(ImageFormat.isGif("RIFF\u0000\u0000".encodeToByteArray()))
    }

    @Test
    fun `a header too short to tell is not a gif`() {
        assertFalse(ImageFormat.isGif("GIF".encodeToByteArray()))
    }

    @Test
    fun `an empty file is not a gif`() {
        assertFalse(ImageFormat.isGif(ByteArray(0)))
    }
}
