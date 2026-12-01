package com.scurab.android.zumpareader.repository

import com.scurab.android.zumpareader.ZumpaPHPAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readByteArray

/** The fotodisk upload behind the same shape as the other repositories. */
class ImageUploadRepository(private val api: ZumpaPHPAPI) {

    /**
     * Uploads [preferred] when it exists on disk, otherwise [fallback] - the caller passes the
     * processed file only when it has one, because a file left over from an earlier edit of the
     * same picture is still on disk and is not what is on screen.
     *
     * [fileName] overrides the name sent with the bytes, which the backend reads the extension off.
     */
    suspend fun upload(
        preferred: String?,
        fallback: String,
        fileName: String? = null,
    ): String = withContext(Dispatchers.IO) {
        val path = preferred?.let(::Path)?.takeIf { SystemFileSystem.exists(it) } ?: Path(fallback)
        //read rather than streamed: this is an already-resized photo, and it keeps the multipart
        //body free of any file handling in the api layer
        val bytes = SystemFileSystem.source(path).buffered().use { it.readByteArray() }
        api.postImage(fileName ?: path.name, bytes).asUTFString()
    }
}
