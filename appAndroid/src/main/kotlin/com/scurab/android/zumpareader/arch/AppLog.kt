package com.scurab.android.zumpareader.arch

import android.util.Log

/**
 * App-wide switchable logger. Off by default and cheap when off - the string is only built when
 * [enabled] is true, thanks to the inline lambda. Flip [AppLog.enabled] to `true` in the debugger
 * (or from anywhere at process start) to see every gated log line under its tag.
 *
 * Every method defaults [DEFAULT_TAG] and takes an optional tag override for the caller's own
 * subsystem - `AppLog.d { "..." }` for the general tag, `AppLog.d("ZR.Nav") { "..." }` to route to
 * a subsystem tag that logcat can filter on.
 */
object AppLog {
    const val DEFAULT_TAG = "ZR"

    var enabled: Boolean = false

    inline fun d(tag: String = DEFAULT_TAG, msg: () -> String) {
        if (enabled) Log.d(tag, msg())
    }

    inline fun w(tag: String = DEFAULT_TAG, msg: () -> String) {
        if (enabled) Log.w(tag, msg())
    }

    inline fun e(tag: String = DEFAULT_TAG, throwable: Throwable? = null, msg: () -> String) {
        if (enabled) Log.e(tag, msg(), throwable)
    }
}
