package io.vela.ui

import coil3.request.ImageRequest
import coil3.compose.AsyncImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.animation.core.Animatable
import io.vela.core.ui.components.LocalNavAnimatedScope
import io.vela.core.ui.components.LocalSharedTransitionScope
import androidx.compose.animation.SharedTransitionLayout
import io.vela.core.ui.theme.LocalStageTint
import io.vela.core.ui.components.VelaSprings
import androidx.compose.animation.core.snap
import androidx.compose.animation.animateColorAsState
import io.vela.core.ui.components.LocalControllerLayout
import io.vela.core.ui.components.LocalHapticsEnabled
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import io.vela.core.ui.components.focusScrollMarginProvided
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.vela.core.data.usecase.UiMessage
import io.vela.core.model.CollectionId
import io.vela.core.model.ConfirmButton
import io.vela.core.model.TabBarMode
import io.vela.core.model.GameId
import io.vela.core.model.PlatformId
import io.vela.core.ui.components.ButtonHint
import io.vela.core.ui.components.ButtonHints
import io.vela.core.ui.components.DynamicBackground
import io.vela.core.ui.components.quietBackdrop
import io.vela.core.ui.components.TopBar
import io.vela.core.ui.components.TopTab
import io.vela.core.ui.input.GamepadButton
import io.vela.core.ui.input.GamepadHandler
import io.vela.core.ui.input.GamepadInputController
import io.vela.core.ui.input.LocalGamepad
import io.vela.core.ui.theme.VelaTheme
import io.vela.feature.apps.AndroidScreen
import io.vela.feature.home.HomeNavigation
import io.vela.feature.home.HomeScreen
import io.vela.feature.library.CollectionsScreen
import io.vela.feature.library.GameDetailRoute
import io.vela.feature.library.GameDetailScreen
import io.vela.feature.library.GameGridRoute
import io.vela.feature.library.GameGridScreen
import io.vela.feature.library.PlatformsScreen
import io.vela.feature.search.SearchScreen
import io.vela.feature.settings.SettingsScreen
import io.vela.feature.setup.SetupScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.vela.core.ui.image.VelaImage
import io.vela.core.ui.image.artworkModel
import io.vela.core.ui.sound.LocalUiSounds
import io.vela.core.ui.sound.UiSound
import io.vela.core.ui.sound.UiSounds
import kotlinx.coroutines.flow.Flow
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import io.vela.core.ui.theme.LocalDynamicAccent
import io.vela.core.ui.theme.liveAccent
import androidx.compose.foundation.layout.Row
import io.vela.core.ui.components.BatteryIndicator
import io.vela.core.ui.components.Clock
import io.vela.core.ui.components.VelaMark

@Serializable private data object SetupRoute
@Serializable private data object ShellRoute
@Serializable private data object AndroidRoute


/** Root composable: theme, backdrop, navigation, hints, launch overlay and transient messages. */
@Composable
fun VelaApp(
    gamepad: GamepadInputController,
    homePresses: Flow<Unit>,
    sounds: UiSounds?,
    viewModel: AppViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    val backdrop by viewModel.backdrop.collectAsStateWithLifecycle()
    val prefs = settings ?: return

    VelaTheme(spec = theme, uiScale = prefs.uiScale, reduceMotion = prefs.reduceMotion, showClock = prefs.showClock, showBattery = prefs.showBattery) {
        // The focused game's colour (its platform's when the art has no vivid one), eased from one
        // game to the next. Handed down as a State and read only while drawing.
        val tintTarget = backdrop.dynamicAccent?.let(::Color) ?: Color(backdrop.accent)
        val stageTint = animateColorAsState(tintTarget, if (VelaTheme.motion.reduceMotion) snap() else VelaSprings.effectsSlow(), label = "stageTint")
        CompositionLocalProvider(
            LocalStageTint provides if (VelaTheme.effects.artworkTint) stageTint else null,
            LocalGamepad provides gamepad,
            LocalUiSounds provides sounds,
            LocalDynamicAccent provides if (VelaTheme.effects.dynamicAccent) backdrop.dynamicAccent?.let(::Color) else null,
            LocalHapticsEnabled provides prefs.hapticFeedback,
            LocalControllerLayout provides prefs.controllerLayout,
            // Every list scrolls far enough to show the focused item's ring and halo, not just its bounds.
            focusScrollMarginProvided(),
        ) {
            val navController = rememberNavController()
            // Fixed for the life of the NavHost: flipping it when setup completes would rebuild the
            // graph underneath the setup screen's own navigation.
            val startDestination: Any = remember { if (prefs.setupCompleted) ShellRoute else SetupRoute }
            // The Home button (Vela as launcher) always lands on the shell's Home tab. One collector
            // for both: the Shell is not composed while a detail screen is on top.
            LaunchedEffect(navController) {
                homePresses.collect {
                    navController.popBackStack<ShellRoute>(inclusive = false)
                    viewModel.selectTab(ShellTab.HOME)
                }
            }
            // Screen transitions follow the theme's motion (and collapse to nothing under Reduce motion).
            val t = VelaTheme.motion.transitionDurationMs
            val long = (t * 0.875f).toInt()
            val short = (t * 0.56f).toInt()
            Box(Modifier.fillMaxSize().background(VelaTheme.colors.background)) {
                DynamicBackground(artwork = backdrop.artwork, accent = Color(backdrop.accent))
                // Covers fly between screens (a card into the detail's box art and back); every
                // destination hands its enter/exit scope down so cards need no extra parameters.
                SharedTransitionLayout {
                CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                    enterTransition = { fadeIn(tween(long)) + slideInHorizontally(tween(long)) { it / 14 } },
                    exitTransition = { fadeOut(tween(short)) + scaleOut(tween(long), targetScale = 0.98f) },
                    popEnterTransition = { fadeIn(tween(long)) + scaleIn(tween(long), initialScale = 0.98f) },
                    popExitTransition = { fadeOut(tween(short)) + slideOutHorizontally(tween(long)) { it / 14 } },
                ) {
                    composable<SetupRoute> {
                        SetupScreen(onDone = whileResumed { navController.navigate(ShellRoute) { popUpTo<SetupRoute> { inclusive = true } } })
                    }
                    composable<ShellRoute> {
                        CompositionLocalProvider(LocalNavAnimatedScope provides this) {
                        Shell(navController, viewModel, swapped = prefs.confirmButton == ConfirmButton.B, tabBar = prefs.tabBar)
                        }
                    }
                    composable<GameGridRoute> {
                        CompositionLocalProvider(LocalNavAnimatedScope provides this) {
                        Column(
                            // A wall of covers is read, not looked at: the scene behind it stays as atmosphere.
                            Modifier.fillMaxSize().quietBackdrop(),
                        ) {
                            GameGridScreen(
                                onOpenGame = whileResumed { id: GameId -> navController.navigate(GameDetailRoute(id.value)) },
                                onBackgroundArtwork = viewModel::setBackdrop,
                                modifier = Modifier.weight(1f),
                            )
                            ButtonHints(listOf(ButtonHint(GamepadButton.A, "Play"), ButtonHint(GamepadButton.X, "Menu"), ButtonHint(GamepadButton.Y, "Sort"), ButtonHint(GamepadButton.START, "View"), ButtonHint(GamepadButton.B, "Back")), swapped = prefs.confirmButton == ConfirmButton.B)
                        }
                        }
                    }
                    composable<AndroidRoute> {
                        CompositionLocalProvider(LocalNavAnimatedScope provides this) {
                        Column(Modifier.fillMaxSize().quietBackdrop()) {
                            AndroidScreen(
                                onOpenGame = whileResumed { id: GameId -> navController.navigate(GameDetailRoute(id.value)) },
                                onBackgroundArtwork = viewModel::setBackdrop,
                                modifier = Modifier.weight(1f),
                            )
                            ButtonHints(listOf(ButtonHint(GamepadButton.A, "Launch"), ButtonHint(GamepadButton.X, "Games"), ButtonHint(GamepadButton.Y, "Apps"), ButtonHint(GamepadButton.B, "Back")), swapped = prefs.confirmButton == ConfirmButton.B)
                        }
                        }
                    }
                    composable<GameDetailRoute> {
                        CompositionLocalProvider(LocalNavAnimatedScope provides this) {
                        Column(Modifier.fillMaxSize().quietBackdrop(0.72f)) {
                            GameDetailScreen(
                                onBack = whileResumed { navController.popBackStack() },
                                onOpenGame = whileResumed { id: GameId -> navController.navigate(GameDetailRoute(id.value)) },
                                onBackgroundArtwork = viewModel::setBackdrop,
                                modifier = Modifier.weight(1f),
                            )
                            ButtonHints(listOf(ButtonHint(GamepadButton.A, "Select"), ButtonHint(GamepadButton.X, "Menu"), ButtonHint(GamepadButton.Y, "Favorite"), ButtonHint(GamepadButton.B, "Back")), swapped = prefs.confirmButton == ConfirmButton.B)
                        }
                        }
                    }
                }
                }
                }
                LaunchOverlay(viewModel)
                MessageToast(viewModel)
            }
        }
    }
}

/**
 * Navigation from a screen that is no longer the resumed destination is dropped: a second press of
 * "Finish" would stack another Shell, a second popBackStack during the exit animation would pop
 * the start destination, and a ViewModel may call back after a suspension, when the user has left.
 * The lifecycle is the current NavBackStackEntry's.
 */
@Composable
private fun whileResumed(action: () -> Unit): () -> Unit {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val latest by rememberUpdatedState(action)
    return remember(lifecycle) { { if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) latest() } }
}

@Composable
private fun <T> whileResumed(action: (T) -> Unit): (T) -> Unit {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val latest by rememberUpdatedState(action)
    return remember(lifecycle) { { value: T -> if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) latest(value) } }
}

@Composable
private fun Shell(navController: NavHostController, appViewModel: AppViewModel, swapped: Boolean, tabBar: TabBarMode) {
    val tab by appViewModel.tab.collectAsStateWithLifecycle()
    val tabs = remember { ShellTab.entries.map { TopTab(it.name, it.label) } }
    val tabState = rememberSaveableStateHolder()
    val sounds = LocalUiSounds.current
    var seenTab by remember { mutableStateOf(tab) }
    LaunchedEffect(tab) {
        if (tab != seenTab) {
            seenTab = tab
            sounds?.play(UiSound.TAB)
        }
    }
    // Back from any other tab lands on Home. From Home it leaves the way a console does: Vela
    // goes to the background, alive, instead of being finished. A finished activity rebuilds
    // every screen on return, and on a device short of memory (whose image cache Android has
    // just made us empty) every cover then reloads in front of the user.
    val activity = LocalContext.current as? android.app.Activity
    BackHandler(enabled = tab != ShellTab.HOME) { appViewModel.selectTab(ShellTab.HOME) }
    BackHandler(enabled = tab == ShellTab.HOME && activity != null) { activity?.moveTaskToBack(true) }

    GamepadHandler { button ->
        when (button) {
            GamepadButton.L1 -> { appViewModel.selectTab(ShellTab.entries[(tab.ordinal - 1 + ShellTab.entries.size) % ShellTab.entries.size]); true }
            GamepadButton.R1 -> { appViewModel.selectTab(ShellTab.entries[(tab.ordinal + 1) % ShellTab.entries.size]); true }
            GamepadButton.SELECT -> { appViewModel.selectTab(ShellTab.SEARCH); true }
            else -> false
        }
    }

    val openGame = whileResumed { id: GameId -> navController.navigate(GameDetailRoute(id.value)) }
    val openPlatform = whileResumed { id: PlatformId -> navController.navigate(GameGridRoute(platformId = id.value)) }
    val openCollection = whileResumed { id: CollectionId -> navController.navigate(GameGridRoute(collectionId = id.value)) }
    val openAndroid = whileResumed { navController.navigate(AndroidRoute) }

    // Home is the stage; the other tabs put lists and text over the scene and dim it for them.
    Column(Modifier.fillMaxSize().quietBackdrop(if (tab == ShellTab.HOME) 0f else 0.55f)) {
        val showTabs = when (tabBar) {
            TabBarMode.THEME -> VelaTheme.spec.layout.showTabs || tab != ShellTab.HOME
            TabBarMode.ALWAYS -> true
            TabBarMode.HIDDEN -> false
        }
        if (showTabs) {
            TopBar(tabs = tabs, selectedId = tab.name, onSelect = { id -> appViewModel.selectTab(ShellTab.valueOf(id)) })
        } else {
            // Themes with a clean Home: just the mark and the status, tabs come back on other screens.
            Row(
                Modifier.fillMaxWidth().padding(horizontal = VelaTheme.dimens.screenPadding, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VelaMark()
                Spacer(Modifier.weight(1f))
                if (VelaTheme.dimens.showBattery) BatteryIndicator()
                if (VelaTheme.dimens.showClock) {
                    Spacer(Modifier.width(18.dp))
                    Clock()
                }
            }
        }
        Box(Modifier.weight(1f)) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val forward = targetState.ordinal >= initialState.ordinal
                    (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { if (forward) it / 16 else -it / 16 }) togetherWith fadeOut(tween(150))
                },
                label = "tab",
            ) { current ->
            // A tab leaves composition when another is shown; keep its saveable state (scroll
            // positions, open pickers) so coming back lands where the user left it.
            tabState.SaveableStateProvider(current.name) {
            when (current) {
                ShellTab.HOME -> HomeScreen(
                    navigation = HomeNavigation(
                        openGame = openGame,
                        openPlatform = openPlatform,
                        openCollection = openCollection,
                        openAndroid = openAndroid,
                        openLibrary = { appViewModel.selectTab(ShellTab.LIBRARY) },
                        openCollections = { appViewModel.selectTab(ShellTab.COLLECTIONS) },
                        openSearch = { appViewModel.selectTab(ShellTab.SEARCH) },
                        openSettings = { appViewModel.selectTab(ShellTab.SETTINGS) },
                    ),
                    onSpotlightChanged = { s -> appViewModel.setBackdrop(s?.artwork, s?.accent ?: 0xFF3D7BFF) },
                )
                ShellTab.LIBRARY -> PlatformsScreen(
                    onOpenPlatform = openPlatform,
                    onOpenAndroid = openAndroid,
                    onOpenFavorites = whileResumed { navController.navigate(GameGridRoute(favorites = true, title = "Favorites")) },
                    onOpenAll = whileResumed { navController.navigate(GameGridRoute(title = "All games")) },
                    onOpenSettings = { appViewModel.selectTab(ShellTab.SETTINGS) },
                    onBackgroundArtwork = appViewModel::setBackdrop,
                )
                ShellTab.COLLECTIONS -> {
                    // No artwork of its own: do not keep the previous tab's cover behind it.
                    LaunchedEffect(Unit) { appViewModel.setBackdrop(null, 0xFF7FD7FF) }
                    CollectionsScreen(onOpenCollection = openCollection)
                }
                ShellTab.SEARCH -> SearchScreen(onOpenGame = openGame, onBackgroundArtwork = appViewModel::setBackdrop)
                ShellTab.SETTINGS -> SettingsScreen(onBackgroundAccent = { appViewModel.setBackdrop(null, it) })
            }
            }
            }
        }
        ButtonHints(
            hints = when (tab) {
                ShellTab.HOME -> listOf(ButtonHint(GamepadButton.A, "Play"), ButtonHint(GamepadButton.X, "Menu"), ButtonHint(GamepadButton.L1, "Tabs"))
                ShellTab.LIBRARY -> listOf(ButtonHint(GamepadButton.A, "Open"), ButtonHint(GamepadButton.L1, "Tabs"))
                ShellTab.COLLECTIONS -> listOf(ButtonHint(GamepadButton.A, "Select"), ButtonHint(GamepadButton.X, "New"), ButtonHint(GamepadButton.L1, "Tabs"))
                ShellTab.SEARCH -> listOf(ButtonHint(GamepadButton.A, "Play"), ButtonHint(GamepadButton.X, "Type"), ButtonHint(GamepadButton.Y, "System"), ButtonHint(GamepadButton.L1, "Tabs"))
                ShellTab.SETTINGS -> listOf(ButtonHint(GamepadButton.A, "Change"), ButtonHint(GamepadButton.L2, "Pages"), ButtonHint(GamepadButton.L1, "Tabs"))
            },
            swapped = swapped,
        )
    }
}

/**
 * Full-screen hand-off while the emulator starts, staged like a console powering on: the game's
 * own colours spread across the screen, its cover rising to the centre on a slow spring, the
 * logo or title under it, which player is launching, and a pulsing bar in the game's colour. It fades out once the app has left and come back, or
 * after a safety timeout if the emulator never took the screen.
 */
@Composable
private fun LaunchOverlay(viewModel: AppViewModel) {
    val launching by viewModel.launching.collectAsStateWithLifecycle()
    val sounds = LocalUiSounds.current
    val colors = VelaTheme.colors

    LaunchedEffect(launching) { if (launching != null) sounds?.play(UiSound.LAUNCH) }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { viewModel.onUiPaused() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onUiResumed() }

    // The last launch, kept while the overlay fades out so the cover does not vanish first.
    var shown by remember { mutableStateOf(launching) }
    if (launching != null) shown = launching
    AnimatedVisibility(visible = launching != null, enter = fadeIn(tween(220)), exit = fadeOut(tween(450))) {
        val game = shown?.game
        val player = shown?.playerName
        // Read in the draw phase only: the pulse must not recompose the overlay 60 times a second.
        val pulse = rememberInfiniteTransition(label = "launchPulse").animateFloat(
            initialValue = 0.25f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "launchPulseValue",
        )
        val reduce = VelaTheme.motion.reduceMotion
        // The cover rises from slightly small and below, then keeps a slow push-in while waiting.
        val rise = remember { Animatable(if (reduce) 1f else 0f) }
        LaunchedEffect(game?.id) { if (!reduce) rise.animateTo(1f, VelaSprings.spatialSlow()) }
        val tint = LocalStageTint.current
        val accent = VelaTheme.liveAccent
        Box(Modifier.fillMaxSize().background(colors.background), contentAlignment = Alignment.Center) {
            val art = game?.background ?: game?.boxArt
            if (art != null) {
                // The art at a few dozen pixels, stretched: its colours as a soft glow, no blur pass.
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current).data(artworkModel(art)).size(24).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Medium,
                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.5f },
                )
            }
            Box(
                Modifier.fillMaxSize().drawBehind {
                    val glow = tint?.value ?: accent
                    drawRect(Brush.radialGradient(listOf(glow.copy(alpha = 0.28f), colors.background.copy(alpha = 0.55f), colors.background.copy(alpha = 0.92f)), center = Offset(size.width / 2f, size.height * 0.42f), radius = size.maxDimension * 0.6f))
                },
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val cover = game?.boxArt
                val coverShape = VelaTheme.shapes.card
                if (cover != null) {
                    Box(
                        Modifier
                            .height(170.dp)
                            .aspectRatio(VelaTheme.dimens.boxArtAspect)
                            .graphicsLayer {
                                val r = rise.value
                                val s = 0.8f + 0.2f * r
                                scaleX = s
                                scaleY = s
                                translationY = (1f - r) * 40.dp.toPx()
                                alpha = r.coerceIn(0f, 1f)
                                shadowElevation = 24.dp.toPx()
                                val glow = tint?.value ?: accent
                                spotShadowColor = glow
                                ambientShadowColor = glow
                                shape = coverShape
                                clip = true
                            },
                    ) {
                        VelaImage(model = artworkModel(cover), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop, placeholder = {})
                    }
                    Spacer(Modifier.height(22.dp))
                }
                if (game?.logo != null) {
                    VelaImage(
                        model = artworkModel(game.logo),
                        contentDescription = game.title,
                        modifier = Modifier.height(if (cover != null) 64.dp else 120.dp).fillMaxWidth(0.5f),
                        contentScale = ContentScale.Fit,
                        placeholder = {},
                    )
                } else {
                    Text(game?.title ?: "", style = if (cover != null) VelaTheme.typography.title else VelaTheme.typography.display, color = colors.onBackground, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth(0.7f))
                }
                Spacer(Modifier.height(18.dp))
                Text(if (player != null) "Launching in $player…" else "Launching…", style = VelaTheme.typography.body, color = colors.muted)
                Spacer(Modifier.height(26.dp))
                Box(Modifier.width(180.dp).height(3.dp).clip(VelaTheme.shapes.chip).drawBehind { drawRect((tint?.value ?: accent).copy(alpha = pulse.value)) })
            }
        }
    }
}

@Composable
private fun MessageToast(viewModel: AppViewModel) {
    var current by remember { mutableStateOf<UiMessage?>(null) }
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.messages.collect { message ->
                current = message
                scope.launch {
                    delay(3200)
                    // Identity, not equality: the same text twice in a row is two messages.
                    if (current === message) current = null
                }
            }
        }
    }
    Box(Modifier.fillMaxSize().padding(bottom = 64.dp), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(visible = current != null, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut() + slideOutVertically { it / 2 }) {
            val message = current ?: return@AnimatedVisibility
            val colors = VelaTheme.colors
            Box(
                Modifier
                    .clip(VelaTheme.shapes.chip)
                    .background(if (message.isError) colors.danger else colors.onBackground)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(message.text, style = VelaTheme.typography.bodyStrong, color = if (message.isError) colors.onBackground else colors.background)
            }
        }
    }
}
