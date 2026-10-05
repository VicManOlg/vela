package io.vela.feature.home

import io.vela.core.ui.components.VelaSprings
import io.vela.core.ui.components.FocusMemory
import io.vela.core.ui.components.rememberedItems
import io.vela.core.ui.components.rememberFocusMemory
import io.vela.core.model.GameMenuEvent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.vela.core.model.CollectionId
import io.vela.core.model.GameId
import io.vela.core.model.GameSummary
import io.vela.core.model.HomeRail
import io.vela.core.model.PlatformId
import io.vela.core.ui.components.CollectionTile
import io.vela.core.ui.components.EmptyState
import io.vela.core.ui.components.GameCard
import io.vela.core.ui.components.GameMenuEvents
import io.vela.core.ui.components.GameMenuHost
import io.vela.core.ui.components.HeroCard
import io.vela.core.ui.components.PlatformTile
import io.vela.core.ui.components.Rail
import io.vela.core.ui.components.color
import io.vela.core.ui.components.formatLastPlayed
import io.vela.core.ui.input.GamepadButton
import io.vela.core.ui.input.GamepadHandler
import io.vela.core.ui.theme.VelaTheme
import io.vela.core.model.HomeLayout
import io.vela.core.ui.components.VelaButton
import io.vela.core.ui.components.AppPickerDialog
import io.vela.core.ui.components.velaFocusable
import io.vela.core.ui.image.VelaImage
import io.vela.core.ui.image.appIconModel
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.lazy.LazyListScope
import io.vela.core.ui.components.PlatformChip

/** Navigation the Home feature can request; the app module wires these to routes. */
class HomeNavigation(
    val openGame: (GameId) -> Unit,
    val openPlatform: (PlatformId) -> Unit,
    val openCollection: (CollectionId) -> Unit,
    val openAndroid: () -> Unit,
    val openLibrary: () -> Unit,
    val openCollections: () -> Unit,
    val openSearch: () -> Unit,
    val openSettings: () -> Unit,
)

/**
 * Home: a spotlight header that follows focus, then the rails the user enabled. The whole
 * screen is one vertical list so D-pad down/up walks rails naturally.
 */
@Composable
fun HomeScreen(
    navigation: HomeNavigation,
    onSpotlightChanged: (Spotlight?) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val memory = rememberFocusMemory()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val spotlight by viewModel.spotlight.collectAsStateWithLifecycle()
    val menuState by viewModel.menuState.collectAsStateWithLifecycle()
    val appPicker by viewModel.appPicker.collectAsStateWithLifecycle()
    val appSuggestions by viewModel.appSuggestions.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    LaunchedEffect(spotlight) { onSpotlightChanged(spotlight) }

    GamepadHandler { button ->
        when (button) {
            GamepadButton.X -> {
                val id = spotlight?.gameId
                val game = id?.let { gid -> state.allGames().firstOrNull { it.id.value == gid } }
                if (game != null) viewModel.openMenu(game)
                game != null
            }
            else -> false
        }
    }

    Box(modifier.fillMaxSize()) {
        if (state.isEmpty && state.android.isEmpty()) {
            EmptyState(
                title = "Your library is empty",
                message = "Add the folders where your games live and Vela will find them, sort them by system and fetch artwork.",
                actionLabel = "Open settings",
                onAction = navigation.openSettings,
                modifier = Modifier.padding(top = 40.dp),
            )
            return@Box
        }
        val layout = when (state.layout) {
            HomeLayout.THEME -> homeLayoutFor(VelaTheme.spec.layout.homeLayout)
            else -> state.layout
        }
        when (layout) {
            HomeLayout.SPOTLIGHT -> { SpotlightHome(state, spotlight, viewModel, navigation); return@Box }
            HomeLayout.TILES -> { TilesHome(state, spotlight, viewModel, navigation); return@Box }
            HomeLayout.STRIP -> { StripHome(state, spotlight, viewModel, navigation); return@Box }
            HomeLayout.DASHBOARD -> { DashboardHome(state, viewModel, navigation); return@Box }
            HomeLayout.CAROUSEL -> { CarouselHome(state, spotlight, viewModel, navigation); return@Box }
            HomeLayout.RAILS, HomeLayout.THEME -> Unit
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 80.dp),
            verticalArrangement = Arrangement.spacedBy(VelaTheme.dimens.sectionSpacing - 12.dp),
        ) {
            item(key = "spotlight") { SpotlightHeader(spotlight) }

            var railsShown = 0
            state.rails.forEach { rail ->
                val first = railsShown == 0
                when (rail) {
                    HomeRail.CONTINUE_PLAYING -> if (state.continuePlaying.isNotEmpty()) {
                        item(key = rail.name) {
                            Rail("Continue playing", autoFocus = first, memory = memory) {
                                rememberedItems(memory, state.continuePlaying, key = { it.id.value }) { game ->
                                    val accent = state.platformOf(game)?.platform?.color() ?: VelaTheme.colors.accentSecondary
                                    HeroCard(
                                        game = game,
                                        accent = accent,
                                        subtitle = formatLastPlayed(game.lastPlayedAt),
                                        onClick = { viewModel.launch(game) },
                                        onLongPress = { viewModel.openMenu(game) },
                                        onFocused = { viewModel.spotlightGame(game) },
                                    )
                                }
                            }
                        }
                    }
                    HomeRail.RECENT -> gameRail(rail.name, "Recent", state.recent, state, viewModel, navigation, autoFocus = first, memory = memory)
                    HomeRail.FAVORITES -> gameRail(rail.name, "Favorites", state.favorites, state, viewModel, navigation, autoFocus = first, memory = memory)
                    HomeRail.RECOMMENDED -> gameRail(rail.name, "Because you play", state.recommended, state, viewModel, navigation, subtitle = "Unplayed games from the systems you use most", autoFocus = first, memory = memory)
                    HomeRail.RECENTLY_ADDED -> gameRail(rail.name, "Recently added", state.recentlyAdded, state, viewModel, navigation, autoFocus = first, memory = memory)
                    HomeRail.TOP_RATED -> gameRail(rail.name, "Your top rated", state.topRated, state, viewModel, navigation, subtitle = "Games you gave the most stars", autoFocus = first, memory = memory)
                    HomeRail.ANDROID -> gameRail(rail.name, "Android games", state.android, state, viewModel, navigation, accentOverride = Color(0xFF3DDC84), autoFocus = first, memory = memory)
                    HomeRail.APPS -> item(key = rail.name) {
                        val appBlue = Color(QuickAppsAccent)
                        if (state.quickApps.isNotEmpty()) {
                            Rail("Quick apps", subtitle = "Pinned apps, one press away from the games", autoFocus = first, memory = memory, trailing = { VelaButton("Edit", viewModel::openAppPicker) }) {
                                rememberedItems(memory, state.quickApps, key = { it.id.value }) { app ->
                                    GameCard(
                                        game = app,
                                        accent = appBlue,
                                        width = VelaTheme.dimens.cardWidth * 0.8f,
                                        onClick = { viewModel.launch(app) },
                                        onLongPress = { viewModel.openMenu(app) },
                                        onFocused = { viewModel.spotlightGame(app) },
                                    )
                                }
                            }
                        } else {
                            // Nothing pinned yet: the rail still shows, so the feature can be found from Home.
                            Rail("Quick apps", subtitle = "Pin Settings, a browser or a file manager so you never need the stock launcher", autoFocus = first, memory = memory) {
                                val tiles = listOf("add" to "Add apps") + appSuggestions.take(6).map { (label, pkg) -> pkg to label }
                                rememberedItems(memory, tiles, key = { it.first }) { (pkg, label) ->
                                    val isAdd = pkg == "add"
                                    GhostTile(
                                        label = label,
                                        image = if (isAdd) null else appIconModel(pkg),
                                        accent = appBlue,
                                        onClick = { if (isAdd) viewModel.openAppPicker() else viewModel.pinApp(pkg) },
                                        onFocused = { viewModel.spotlightText(label, if (isAdd) "Choose any installed app" else "Pin to Home", QuickAppsAccent) },
                                    )
                                }
                            }
                        }
                    }
                    HomeRail.PLATFORMS -> if (state.platforms.isNotEmpty()) {
                        item(key = rail.name) {
                            Rail("Systems", subtitle = "${state.platforms.size} systems, ${state.totalGames} games", autoFocus = first, memory = memory) {
                                rememberedItems(memory, state.platforms, key = { it.id.value }) { entry ->
                                    PlatformTile(
                                        name = entry.displayName,
                                        shortName = entry.platform.shortName,
                                        count = entry.gameCount,
                                        accent = entry.platform.color(),
                                        icon = entry.iconPath,
                                        onClick = { navigation.openPlatform(entry.id) },
                                        onFocused = { viewModel.spotlightPlatform(entry) },
                                    )
                                }
                            }
                        }
                    }
                    HomeRail.COLLECTIONS -> if (state.collections.isNotEmpty()) {
                        item(key = rail.name) {
                            Rail("Collections", autoFocus = first, memory = memory) {
                                rememberedItems(memory, state.collections, key = { it.id.value }) { collection ->
                                    CollectionTile(
                                        name = collection.name,
                                        count = collection.gameCount,
                                        coverArt = collection.coverArt,
                                        accent = collection.accentColor?.let(::Color) ?: VelaTheme.colors.accent,
                                        onClick = { navigation.openCollection(collection.id) },
                                        onFocused = { viewModel.spotlightCollection(collection) },
                                    )
                                }
                            }
                        }
                    }
                }
                railsShown += when (rail) {
                    HomeRail.CONTINUE_PLAYING -> if (state.continuePlaying.isNotEmpty()) 1 else 0
                    HomeRail.RECENT -> if (state.recent.isNotEmpty()) 1 else 0
                    HomeRail.FAVORITES -> if (state.favorites.isNotEmpty()) 1 else 0
                    HomeRail.RECOMMENDED -> if (state.recommended.isNotEmpty()) 1 else 0
                    HomeRail.RECENTLY_ADDED -> if (state.recentlyAdded.isNotEmpty()) 1 else 0
                    HomeRail.TOP_RATED -> if (state.topRated.isNotEmpty()) 1 else 0
                    HomeRail.ANDROID -> if (state.android.isNotEmpty()) 1 else 0
                    HomeRail.APPS -> 1
                    HomeRail.PLATFORMS -> if (state.platforms.isNotEmpty()) 1 else 0
                    HomeRail.COLLECTIONS -> if (state.collections.isNotEmpty()) 1 else 0
                }
            }
        }
    }

    appPicker?.let { entries ->
        AppPickerDialog(mode = PlatformId.ANDROID_APPS, entries = entries, onToggle = viewModel::toggleApp, onDismiss = viewModel::closeAppPicker)
    }
    GameMenuEvents(viewModel.menuEvents) { event ->
        if (event is GameMenuEvent.OpenDetails) navigation.openGame(event.game.id)
    }
    GameMenuHost(state = menuState, actions = viewModel.menu)
}

/** The quick-apps blue, shared by every Home layout. */
internal const val QuickAppsAccent = 0xFF8AB4F8

/** What the quick-apps chips or tiles of a Home show: pinned apps, suggestions while nothing is pinned, then the picker. */
internal data class QuickAppItem(val key: String, val label: String, val image: Any?, val onClick: () -> Unit, val onFocused: () -> Unit)

internal fun quickAppItems(state: HomeUiState, suggestions: List<Pair<String, String>>, viewModel: HomeViewModel, maxSuggestions: Int = 3): List<QuickAppItem> {
    val pinned = state.quickApps.map { app ->
        QuickAppItem("app:${app.id.value}", app.title, app.packageName?.let(::appIconModel), { viewModel.launch(app) }, { viewModel.spotlightGame(app) })
    }
    val suggested = if (pinned.isEmpty()) suggestions.take(maxSuggestions).map { (label, pkg) ->
        QuickAppItem("suggest:$pkg", label, appIconModel(pkg), { viewModel.pinApp(pkg) }, { viewModel.spotlightText(label, "Pin to Home", QuickAppsAccent) })
    } else emptyList()
    val add = QuickAppItem(
        "apps:add", if (pinned.isEmpty()) "Add apps" else "Apps", null,
        viewModel::openAppPicker,
        { viewModel.spotlightText("Quick apps", "Pin Settings, a browser or a file manager, one press away from the games", QuickAppsAccent) },
    )
    return pinned + suggested + add
}

/** Quick apps as chips, for the Homes that keep their systems in a chip row. */
internal fun LazyListScope.quickAppChips(items: List<QuickAppItem>, memory: FocusMemory) {
    val accent = Color(QuickAppsAccent)
    rememberedItems(memory, items, key = { it.key }) { item ->
        PlatformChip(
            shortName = item.label,
            count = -1,
            accent = accent,
            icon = item.image as? String,
            iconVector = if (item.image == null) Icons.Rounded.Add else null,
            onClick = item.onClick,
            onFocused = item.onFocused,
        )
    }
}

/** Card-sized tile for an action in a rail: an app to pin, or the picker. Same footprint as a quick-app card. */
@Composable
internal fun GhostTile(
    label: String,
    image: Any?,
    accent: Color,
    onClick: () -> Unit,
    onFocused: () -> Unit,
    width: androidx.compose.ui.unit.Dp = VelaTheme.dimens.cardWidth * 0.8f,
) {
    val shape = VelaTheme.shapes.card
    val colors = VelaTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .width(width)
            .aspectRatio(VelaTheme.dimens.boxArtAspect)
            .velaFocusable(shape, interaction, onClick, onFocused = onFocused, edge = true)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.18f), colors.surface))),
    ) {
        if (image != null) {
            VelaImage(image, contentDescription = null, modifier = Modifier.align(Alignment.Center).fillMaxSize(0.5f).aspectRatio(1f), contentScale = ContentScale.Fit, accent = accent)
        } else {
            Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.onBackground, modifier = Modifier.align(Alignment.Center).fillMaxSize(0.34f))
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, colors.background.copy(alpha = 0.7f))))
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Text(label, style = VelaTheme.typography.label, color = colors.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.Center))
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.gameRail(
    key: String,
    title: String,
    games: List<GameSummary>,
    state: HomeUiState,
    viewModel: HomeViewModel,
    navigation: HomeNavigation,
    subtitle: String? = null,
    accentOverride: Color? = null,
    autoFocus: Boolean = false,
    memory: FocusMemory,
) {
    if (games.isEmpty()) return
    item(key = key) {
        Rail(title, subtitle = subtitle, autoFocus = autoFocus, memory = memory) {
            rememberedItems(memory, games, key = { it.id.value }) { game ->
                val accent = accentOverride ?: state.platformOf(game)?.platform?.color() ?: VelaTheme.colors.accentSecondary
                GameCard(
                    game = game,
                    accent = accent,
                    onClick = { viewModel.launch(game) },
                    onLongPress = { viewModel.openMenu(game) },
                    onFocused = { viewModel.spotlightGame(game) },
                )
            }
        }
    }
}

@Composable
private fun SpotlightHeader(spotlight: Spotlight?) {
    val colors = VelaTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = VelaTheme.dimens.screenPadding)
            .height((VelaTheme.typography.display.fontSize.value * 2.7f).dp),
        verticalArrangement = Arrangement.Bottom,
    ) {
        AnimatedContent(
            targetState = spotlight,
            transitionSpec = {
                (fadeIn(VelaSprings.effects()) + slideInVertically(VelaSprings.spatial()) { it / 6 }) togetherWith (fadeOut(VelaSprings.effectsFast()) + slideOutVertically(VelaSprings.spatial()) { -it / 10 })
            },
            label = "spotlight",
        ) { s ->
            Column {
                Text(
                    s?.title ?: "Welcome back",
                    style = VelaTheme.typography.display,
                    color = colors.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(0.7f),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    s?.subtitle ?: "Pick up where you left off",
                    style = VelaTheme.typography.body,
                    color = colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Theme key -> layout; unknown or missing keys mean the classic rails. */
internal fun homeLayoutFor(key: String?): HomeLayout = when (key?.lowercase()) {
    "spotlight" -> HomeLayout.SPOTLIGHT
    "tiles" -> HomeLayout.TILES
    "strip" -> HomeLayout.STRIP
    "dashboard" -> HomeLayout.DASHBOARD
    "carousel" -> HomeLayout.CAROUSEL
    else -> HomeLayout.RAILS
}

private fun HomeUiState.allGames(): List<GameSummary> =
    continuePlaying + recent + favorites + android + recommended + recentlyAdded + topRated + quickApps
