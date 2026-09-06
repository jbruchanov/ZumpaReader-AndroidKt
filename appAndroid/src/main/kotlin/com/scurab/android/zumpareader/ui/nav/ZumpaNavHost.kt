package com.scurab.android.zumpareader.ui.nav

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.DialogSceneStrategy
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEvent
import com.scurab.android.zumpareader.R
import com.scurab.android.zumpareader.arch.ShowSnackbar
import com.scurab.android.zumpareader.arch.WindowLayout
import com.scurab.android.zumpareader.repository.SelectedThreadStore
import com.scurab.android.zumpareader.ui.compose.LocalNavigator
import com.scurab.android.zumpareader.ui.compose.LocalSharedTransitionScope
import com.scurab.android.zumpareader.ui.compose.LocalSnackbarController
import com.scurab.android.zumpareader.ui.compose.SnackbarController
import com.scurab.android.zumpareader.ui.compose.theme.AppTheme
import com.scurab.android.zumpareader.ui.image.ImageScreen
import com.scurab.android.zumpareader.ui.main.LaunchPayload
import com.scurab.android.zumpareader.ui.main.MainEffect
import com.scurab.android.zumpareader.ui.main.MainViewModel
import com.scurab.android.zumpareader.ui.mainlist.MainListScreen
import com.scurab.android.zumpareader.ui.offline.OfflineDownloadScreen
import com.scurab.android.zumpareader.ui.post.PostScreen
import com.scurab.android.zumpareader.ui.settings.SettingsScreen
import com.scurab.android.zumpareader.ui.sublist.SubListScreen
import com.scurab.android.zumpareader.ui.tablet.TwoPaneScreen
import kotlinx.coroutines.flow.Flow
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

/**
 * The whole navigation graph, and the only host the app has. There are no fragments and no second
 * activity: a screen is a [ZumpaKey] in the back stack and a `NavEntry` that draws it.
 *
 * @param launches whatever the activity was started or re-started with - a push notification tap or
 * a share. The decision of what to do with it belongs to [MainViewModel], so this only forwards it.
 * @param onExit back at the root, which only the activity can act on.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun ZumpaNavHost(launches: Flow<LaunchPayload>, onExit: () -> Unit) {
    val context = LocalContext.current
    //one snackbar host for the whole app - the compose replacement for Toast - mounted below and
    //reached from every screen through LocalSnackbarController
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarScope = rememberCoroutineScope()
    val snackbarController = remember(snackbarHostState, snackbarScope, context) {
        SnackbarController(snackbarHostState, snackbarScope, context.resources)
    }
    //not scoped to an entry - this one belongs to the activity, like the intent it reacts to
    val mainViewModel = koinViewModel<MainViewModel>()
    val backStack = rememberNavBackStack(MainListKey)
    val navigator = remember(backStack, snackbarController) {
        BackStackNavigator(
            backStack = backStack,
            context = context,
            onExit = onExit,
            onLinkError = { snackbarController.show(R.string.unable_to_finish_operation) },
        )
    }

    //the window, not the device: a phone in landscape gets the two panes a tablet gets. Read from
    //the container rather than injected, because this is the one place that recomposes when it
    //changes; the ViewModels get told about it below, since a click has to decide the same thing.
    val windowLayout = koinInject<WindowLayout>()
    val selectedThread = koinInject<SelectedThreadStore>()
    val density = LocalDensity.current
    val containerWidth = LocalWindowInfo.current.containerSize.width
    val widthDp = remember(density, containerWidth) { with(density) { containerWidth.toDp() } }
    val isTwoPane = widthDp.value >= WindowLayout.TWO_PANE_MIN_WIDTH_DP
    //Width alone said "wide enough for two panes, so wide enough for a dialog", and a phone on its
    //side is where those two come apart: it clears the width bar and is barely a third of the
    //height. The post screen is a tab row over a growing text field over an action row, with the
    //keyboard up - a dialog that shape needs height, so it has to ask for height.
    //
    //The height comes from the configuration and not from the container the width comes from,
    //because the container is what the keyboard shrinks. Reading it there would drop a tablet in
    //landscape under the threshold the moment the field was focused, and swap the dialog for a full
    //screen mid-sentence; a configuration height is not touched by the ime.
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val postAsDialog = isTwoPane && screenHeightDp >= WindowLayout.COMPACT_HEIGHT_DP
    LaunchedEffect(widthDp) { windowLayout.onWidthChanged(widthDp.value.toInt()) }

    //crossing the threshold moves the open thread between a pane and a screen of its own, so the
    //back stack has to be fixed up: the same thread must not be visible twice, and must not vanish.
    LaunchedEffect(isTwoPane) {
        if (isTwoPane) {
            backStack.filterIsInstance<SubListKey>().lastOrNull()?.let { key ->
                selectedThread.select(key.threadId)
                backStack.removeAll { it is SubListKey }
            }
        } else {
            val selected = selectedThread.selected.value
            if (selected != null && selectedThread.isExplicit &&
                backStack.none { it is SubListKey }
            ) {
                //under whatever is on top rather than over it, so rotating with a dialog or the
                //settings open still finds the thread waiting when that closes
                backStack.add(1, SubListKey(selected))
            }
            //after the hand-over, never before it: the back stack entry is built out of this. The
            //thread is a screen now, so it is not a selection any more - leaving it set would light
            //a row in the list underneath, which reads as "open" for something that is only behind.
            //Rotating back re-selects from the back stack above, so nothing is lost by dropping it.
            selectedThread.clear()
        }
    }

    LaunchedEffect(Unit) { launches.collect { mainViewModel.onLaunch(it) } }
    LaunchedEffect(Unit) {
        mainViewModel.effects.collect { effect ->
            when (effect) {
                is MainEffect.OpenThread -> navigator.openThread(effect.threadId)
                is MainEffect.OpenPostDialog -> backStack.add(
                    PostKey(
                        subject = effect.subject,
                        message = effect.text,
                        uris = effect.uris.map { it.toString() },
                    )
                )

                is ShowSnackbar -> effect.text?.let { snackbarController.show(it) }
                    ?: snackbarController.show(effect.resId)
                else -> Unit
            }
        }
    }

    //SharedTransitionLayout wraps the whole host because a shared element has to be measured
    //against something both screens are inside. Handed down as a composition local rather than a
    //parameter so a screen that is composed outside a host - a preview, the tablet pane - does not
    //have to take one it cannot be given.
    SharedTransitionLayout {
        CompositionLocalProvider(
            LocalNavigator provides navigator,
            LocalSharedTransitionScope provides this@SharedTransitionLayout,
            LocalSnackbarController provides snackbarController,
        ) {
            Box(Modifier.fillMaxSize()) {
                NavDisplay(
                    backStack = backStack,
                    modifier = Modifier.fillMaxSize(),
                    onBack = {
                        //the root never gets here, NavDisplay leaves back to the activity instead
                        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
                    },
                    entryDecorators = listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        //so koinViewModel() in a screen is scoped to its entry and dies with it
                        rememberViewModelStoreNavEntryDecorator(),
                    ),
                    sceneStrategies = listOf(DialogSceneStrategy()),
                    transitionSpec = slideForward(),
                    popTransitionSpec = slideBack(),
                    predictivePopTransitionSpec = slideBackWithTheGesture(),
                    entryProvider = entryProvider {
                        //one root for both layouts, so rotating keeps the list's ViewModel and its
                        //place in the back stack instead of swapping one root key for another
                        entry<MainListKey> { if (isTwoPane) TwoPaneScreen() else MainListScreen() }
                        entry<SubListKey> { key -> SubListScreen(key.threadId) }
                        entry<ImageKey>(metadata = SHARED_IMAGE) { key -> ImageScreen(key.url) }
                        entry<SettingsKey> { SettingsScreen() }
                        entry<OfflineDownloadKey>(metadata = DIALOG) { OfflineDownloadScreen() }
                        //a dialog where there is room for one, a full screen where not
                        entry<PostKey>(metadata = if (postAsDialog) DIALOG else emptyMap()) { key ->
                            PostScreen(key.toArgs(), key.picker)
                        }
                    },
                )
                //the snackbar sits over every screen, above the ime and the navigation bar; being
                //outside the NavDisplay means it survives a screen change and does not slide with it
                val density = LocalDensity.current
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .safeDrawingPadding(),
                ) { data ->
                    //dark grey pane with white text - the M3 default is a light surface with dark
                    //text, which reads as a stray light card over the app's dark theme
                    Snackbar(
                        snackbarData = data,
                        containerColor = AppTheme.colorScheme.secondaryBackground,
                        contentColor = AppTheme.colorScheme.primaryText,
                        //feed the measured height to the controller so the FABs on screen can lift
                        //above it - Modifier.liftForSnackbar reads this. Cleared on dispose so the
                        //FAB slides back down as the snackbar goes away.
                        modifier = Modifier.onSizeChanged { size ->
                            snackbarController.snackbarHeight =
                                with(density) { size.height.toDp() }
                        },
                    )
                    DisposableEffect(data) {
                        onDispose { snackbarController.snackbarHeight = 0.dp }
                    }
                }
            }
        }
    }
}

/**
 * Both dialogs decide for themselves when they may go away - the download dialog blocks back while
 * it is downloading - so a tap outside must not take that decision from them. Back is left alone:
 * the screen's own `BackHandler` sits inside the dialog and wins over it when it wants to.
 *
 * `decorFitsSystemWindows = false` is what makes the keyboard animate rather than jump. Left true -
 * the default - the platform fits the dialog window to the system windows itself, which means it
 * resizes the dialog in one step when the ime appears and reports `WindowInsets.ime` as zero inside
 * it. Turning it off hands the insets to the content, which is set up to take them: PostScreen
 * pads the top and the sides and PostMessageScreen the bottom, and OfflineDownloadScreen - the
 * other screen that lands here - pads all four round its frame.
 */
private val DIALOG = DialogSceneStrategy.dialog(
    DialogProperties(dismissOnClickOutside = false, decorFitsSystemWindows = false)
)

/**
 * How long a screen takes to cross when it is not a finger doing the moving. Navigation3's own
 * default is 700ms, which is a long time to watch a whole screen travel; this is the quarter-second
 * a platform push has always been.
 */
private const val SLIDE_MILLIS = 250

/**
 * Forward: the screen being opened arrives from the end and pushes the one below it off towards the
 * start, so the stack reads as a stack rather than as one picture dissolving into another - which
 * is what navigation3 does if it is left alone.
 *
 * Start and end rather than left and right, because the manifest says `supportsRtl` - the same
 * reason [com.scurab.android.zumpareader.ui.tablet.TwoPaneScreen] consumes its insets by start and
 * end. In an rtl layout the whole movement mirrors with the reading direction.
 */
private fun <T : Any> slideForward():
    AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform = {
    slideIntoContainer(SlideDirection.Start, tween(SLIDE_MILLIS)) togetherWith
        slideOutOfContainer(SlideDirection.Start, tween(SLIDE_MILLIS))
}

/** Back: the same movement run the other way, for a back that is a press rather than a drag. */
private fun <T : Any> slideBack():
    AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform = {
    slideIntoContainer(SlideDirection.End, tween(SLIDE_MILLIS)) togetherWith
        slideOutOfContainer(SlideDirection.End, tween(SLIDE_MILLIS))
}

/**
 * Back under a gesture: the same slide again, with the finger driving it. No duration, and that is
 * the point - navigation3 *seeks* this transition to the gesture's progress rather than playing it,
 * so the screen sits wherever the drag has got to and comes back if the drag is abandoned. The
 * spring left in the defaults is only what finishes the movement once the finger lifts.
 *
 * The direction follows the edge that was grabbed, and an edge is a physical thing - so `Left` and
 * `Right` here where the two above use start and end. A swipe from the left edge pushes the screen
 * to the right whichever way the layout runs, because that is where the hand is going. `EDGE_NONE`
 * falls in with the left edge, which is the direction [slideBack] would have taken anyway.
 */
private fun <T : Any> slideBackWithTheGesture():
    AnimatedContentTransitionScope<Scene<T>>.(Int) -> ContentTransform = { edge ->
    val towards =
        if (edge == NavigationEvent.EDGE_RIGHT) SlideDirection.Left else SlideDirection.Right
    slideIntoContainer(towards) togetherWith slideOutOfContainer(towards)
}

/**
 * The image viewer keeps a crossfade instead, in all three directions.
 *
 * Opening it is the shared element's job - see [com.scurab.android.zumpareader.ui.compose.sharedImage],
 * which grows the tapped picture out of the row it was in. That movement is aimed at where the
 * picture will end up, and sliding the screen it is landing on moves the target while the picture is
 * still travelling to it: the two read as fighting rather than as one gesture. A crossfade underneath
 * leaves the shared element as the only thing moving, which is what it was written to be.
 *
 * On the entry rather than on the display because navigation3 takes the spec from whichever scene is
 * on top - which is this one both going in and coming back out.
 */
private val CROSSFADE =
    fadeIn(tween(SLIDE_MILLIS)) togetherWith fadeOut(tween(SLIDE_MILLIS))

private val SHARED_IMAGE: Map<String, Any> =
    NavDisplay.transitionSpec { CROSSFADE } +
        NavDisplay.popTransitionSpec { CROSSFADE } +
        NavDisplay.predictivePopTransitionSpec { CROSSFADE }
