package com.scurab.android.zumpareader.ui.compose

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.content.MediaType
import androidx.compose.foundation.content.consume
import androidx.compose.foundation.content.contentReceiver
import androidx.compose.foundation.content.hasMediaType
import androidx.compose.ui.Modifier

/**
 * Lets the keyboard hand pictures to a text field - Gboard's GIF and sticker pickers, and anything
 * else that commits content to an IME target.
 *
 * Gboard only offers those pickers when the field's `EditorInfo` advertises the mime types it
 * accepts, and `contentReceiver` is what puts them there. Only the `TextFieldState` field reads
 * this: the value-based `OutlinedTextField`/`BasicTextField` run on the legacy `CoreTextField`,
 * which has no part in the receive-content path at all, which is why the message fields are on the
 * state-based overload.
 *
 * The uri arrives under a one-off read grant that Compose requests and never releases, so it stays
 * readable for as long as the field holds its input connection - long enough for the copy
 * `CopyFromResourcesTask` makes, which is what everything downstream reads. Nothing here reads it.
 *
 * Text is deliberately left alone: returning it unconsumed is what lets a pasted string fall
 * through to the field.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.receiveImageContent(onImageReceived: (Uri) -> Unit): Modifier =
    contentReceiver { content ->
        if (!content.hasMediaType(MediaType.Image)) {
            return@contentReceiver content
        }
        content.consume { item ->
            val uri = item.uri
            uri?.also(onImageReceived) != null
        }
    }
