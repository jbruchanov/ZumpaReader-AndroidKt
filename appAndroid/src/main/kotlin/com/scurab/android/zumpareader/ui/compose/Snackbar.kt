package com.scurab.android.zumpareader.ui.compose

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The compose replacement for [android.widget.Toast]: a single [SnackbarHostState] mounted at the
 * host level and reachable from every screen through [LocalSnackbarController], so a screen only
 * has to say `snackbar.show(...)` without threading a state around.
 *
 * Fire-and-forget: [show] returns straight away and the snackbar plays out on the host's scope, so
 * it survives the composition that requested it going away - the way a toast used to.
 *
 * Latest wins, no stacking: a new [show] cancels whatever is on screen and puts itself in its
 * place. `showSnackbar` suspends until the snackbar goes away, so cancelling the coroutine that is
 * showing it dismisses it - and the new [launch] follows on the same scope, which is enough for the
 * host to pick the new message up on the next frame.
 */
class SnackbarController(
    val hostState: SnackbarHostState,
    private val scope: CoroutineScope,
    private val resources: Resources,
) {
    private var currentJob: Job? = null

    /**
     * The measured height of the currently-visible snackbar, or `0.dp` when nothing is on screen.
     * Written by the host in [com.scurab.android.zumpareader.ui.nav.ZumpaNavHost] via a size
     * observer, read by [liftForSnackbar] so a FAB lifts precisely above the snackbar rather than
     * guessing at a fixed offset. The single app-wide host means only one value is ever live at
     * once, so a plain `var` is enough.
     */
    var snackbarHeight: Dp by mutableStateOf(0.dp)
        internal set

    fun show(text: String) {
        currentJob?.cancel()
        currentJob = scope.launch { hostState.showSnackbar(text) }
    }

    fun show(@StringRes resId: Int) {
        show(resources.getString(resId))
    }
}

val LocalSnackbarController = staticCompositionLocalOf<SnackbarController> {
    error("No SnackbarController provided, the screen has to be hosted by ZumpaNavHost")
}

/**
 * Shifts the composable up by the current snackbar's height so it does not sit under it - what M3's
 * `Scaffold` does when the snackbar host is one of its slots, done here by hand because this app's
 * snackbar is hosted once at the nav level (a single shared host over two panes) and the two
 * screens' Scaffolds do not know about it. Animated, so the FAB slides up as the snackbar arrives
 * and back down as it goes away.
 *
 * A layout modifier rather than `.offset { ... }`: the offset needs to reduce the composable's
 * visual footprint from the parent's point of view, otherwise a FAB shifted up by 48dp leaves a
 * 48dp gap at the bottom of the Scaffold where the FAB used to be, and the ripple lands there
 * rather than on the FAB. `layout` places the child higher without reporting a taller size.
 */
@Composable
fun Modifier.liftForSnackbar(): Modifier {
    val controller = LocalSnackbarController.current
    val lift by animateDpAsState(controller.snackbarHeight, label = "snackbarFabLift")
    return this.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
            placeable.place(0, -lift.roundToPx())
        }
    }
}
