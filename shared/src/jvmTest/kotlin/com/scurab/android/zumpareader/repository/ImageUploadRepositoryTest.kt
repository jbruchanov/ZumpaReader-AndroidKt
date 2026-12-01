package com.scurab.android.zumpareader.repository

import com.scurab.android.zumpareader.ZumpaPHPAPI
import com.scurab.android.zumpareader.model.ZumpaGenericResponse
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.io.path.createTempDirectory

/**
 * What reaches fotodisk, which is the one thing a gif cannot survive being wrong: the processed
 * file is uploaded only when the caller passes one, because an `_out` from an earlier edit of the
 * same picture outlives the screen that made it and is not what is on display.
 */
class ImageUploadRepositoryTest {

    private val gifBytes = "GIF89a".encodeToByteArray() + byteArrayOf(1, 2, 3)
    private val jpegBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 9, 9)

    private val dir = createTempDirectory("upload").toFile()

    private val sentName = slot<String>()
    private val sentBytes = slot<ByteArray>()
    private val api = mockk<ZumpaPHPAPI> {
        coEvery { postImage(capture(sentName), capture(sentBytes)) } returns
            ZumpaGenericResponse("http://host/x.gif".encodeToByteArray(), contentType = null)
    }

    private fun file(name: String, bytes: ByteArray) =
        dir.resolve(name).also { it.writeBytes(bytes) }.absolutePath

    @Test
    fun `the original goes up when nothing was processed`() = runTest {
        val original = file("source", gifBytes)

        ImageUploadRepository(api).upload(preferred = null, fallback = original)

        assertArrayEquals(gifBytes, sentBytes.captured)
    }

    @Test
    fun `a processed file left on disk is ignored unless it is offered`() = runTest {
        val original = file("gif", gifBytes)
        //the shape the screen writes - the same name plus `_out`, which survives the ViewModel
        file("gif_out", jpegBytes)

        ImageUploadRepository(api).upload(preferred = null, fallback = original)

        assertArrayEquals(gifBytes, sentBytes.captured)
    }

    @Test
    fun `the processed file goes up when it is offered and exists`() = runTest {
        val original = file("photo", gifBytes)
        val processed = file("photo_out", jpegBytes)

        ImageUploadRepository(api).upload(preferred = processed, fallback = original)

        assertArrayEquals(jpegBytes, sentBytes.captured)
    }

    @Test
    fun `an offered file that was never written falls back to the original`() = runTest {
        val original = file("only", gifBytes)

        ImageUploadRepository(api).upload(
            preferred = dir.resolve("only_out").absolutePath,
            fallback = original,
        )

        assertArrayEquals(gifBytes, sentBytes.captured)
    }

    @Test
    fun `the file name carries the extension the caller asked for`() = runTest {
        val original = file("abc123", gifBytes)

        ImageUploadRepository(api).upload(null, original, fileName = "abc123.gif")

        assertEquals("abc123.gif", sentName.captured)
    }

    @Test
    fun `without a name of its own the file keeps the one on disk`() = runTest {
        val original = file("abc123", jpegBytes)

        ImageUploadRepository(api).upload(null, original)

        assertEquals("abc123", sentName.captured)
    }

    @Test
    fun `the uploaded link is what comes back`() = runTest {
        val link = ImageUploadRepository(api).upload(null, file("x", gifBytes))

        assertTrue(link.isNotEmpty())
        assertEquals("http://host/x.gif", link)
    }
}
