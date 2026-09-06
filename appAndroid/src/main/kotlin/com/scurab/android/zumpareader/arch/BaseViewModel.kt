package com.scurab.android.zumpareader.arch

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update

/**
 * A one-shot thing the view has to do - navigate, show a snackbar, scroll, touch the clipboard. Anything that
 * must not be replayed when the state is re-collected after a configuration change belongs here and
 * not in the ui state.
 */
interface UiEffect

data class ShowSnackbar(val text: String? = null, @StringRes val resId: Int = 0) : UiEffect

data object HideKeyboard : UiEffect

data class CopyToClipboard(val text: CharSequence) : UiEffect

/**
 * Holds the whole state of one screen in a single immutable [S] and exposes it as a [StateFlow].
 * The view layer subscribes to [uiState] and renders it, it never reads state back out of widgets.
 *
 * Nothing in [S] may be mutable, or a View/Context/Drawable - `@StringRes`/`@DrawableRes` ints are
 * the way to carry resources.
 */
abstract class BaseViewModel<S : Any>(initialState: S) : ViewModel() {

    private val _uiState = MutableStateFlow(initialState)
    val uiState: StateFlow<S> = _uiState.asStateFlow()

    protected val state: S get() = _uiState.value

    protected fun setState(reducer: S.() -> S) = _uiState.update(reducer)

    /**
     * Unlimited, not [Channel.BUFFERED]: the default is 64 items, and while nobody comes close in
     * normal use, an emission that overflows would come back as `trySend(...).isFailure` and be
     * silently dropped - a lost navigation is precisely what this class exists to avoid.
     */
    private val _effects = Channel<UiEffect>(Channel.UNLIMITED)

    /**
     * A hand-rolled `for (e in channel)` rather than [kotlinx.coroutines.flow.receiveAsFlow], to
     * close the cancellation-drop window that receiveAsFlow leaves open. Under the hood that one
     * uses `ChannelIterator.hasNext()` + `.next()`: `hasNext()` pulls the item off the buffer and
     * stores it on the iterator, and `next()` hands it to the collect lambda. Cancellation landing
     * between the two - which is exactly the shape of an Activity recreation cancelling the old
     * collector before the new one has attached - leaves the item pulled but undelivered, and the
     * next collector never sees it.
     *
     * [Channel.receiveCatching] is atomic: either the item is received AND emitted to the
     * downstream (which the collector then processes), or the channel/coroutine is closing and we
     * exit cleanly. An item pending on the channel survives cancellation and is delivered to
     * whichever coroutine collects next.
     */
    val effects: Flow<UiEffect> = flow {
        while (true) {
            val result = _effects.receiveCatching()
            emit(result.getOrNull() ?: break)
        }
    }

    protected fun effect(effect: UiEffect) {
        val result = _effects.trySend(effect)
        if (result.isFailure) {
            //should not happen with UNLIMITED - if it ever does, we want to know rather than
            //silently lose a navigation
            AppLog.w { "effect dropped: $effect (${result.exceptionOrNull()})" }
        }
    }

    /**
     * The api throws for everything the offline mode cannot do, and the messages are what the ui
     * shows, so every screen ends up doing the same thing with a failed call.
     */
    protected fun onError(err: Throwable) {
        err.printStackTrace()
        effect(ShowSnackbar(text = err.message))
    }

}
