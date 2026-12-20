package io.vela.feature.home

import io.vela.core.ui.components.rememberBackdropPrefetch
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import io.vela.core.ui.components.VelaSprings
import io.vela.core.ui.theme.metaLine
import io.vela.core.ui.components.rememberedItems
import io.vela.core.ui.components.rememberFocusMemory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.vela.core.model.GameSummary
import io.vela.core.ui.components.GameCard
import io.vela.core.ui.components.PlatformChip
import io.vela.core.ui.components.Rail
import io.vela.core.ui.components.color
import io.vela.core.ui.image.VelaImage
import io.vela.core.ui.image.artworkModel
import io.vela.core.ui.theme.VelaTheme
import io.vela.core.ui.components.focusBleed
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue

/**
 * Console-style Home: the focused game owns the screen. Its scene is the background (hero
 * mode), its logo or title sits large at the bottom-left, and one row of covers plus a slim row
 * of system chips live along the bottom. Everything else is one press away in Library.
 */
@Composable
fun SpotlightHome(
    state: HomeUiState,
    spotlight: Spotlight?,
    viewModel: HomeViewModel,
    navigation: HomeNavigation,
    modifier: Modifier = Modifier,
) {
    val memory = rememberFocusMemory()
    val colors = VelaTheme.colors
    val games = remember(state) { state.spotlightGames() }
    val focusedGame = spotlight?.gameId?.let { id -> games.firstOrNull { it.id.value == id } }
    val prefetch = rememberBackdropPrefetch()
    val appSuggestions by viewModel.appSuggestions.collectAsStateWithLifecycle()
    val quickApps = remember(state, appSuggestions) { if (state.showsQuickApps) quickAppItems(state, appSuggestions, viewModel) else emptyList() }
    val showsChips = (state.showsPlatforms && state.platforms.isNotEmpty()) || quickApps.isNotEmpty()

    BoxWithConstraints(modifier.fillMaxSize()) {
        val dimens = VelaTheme.dimens
        // On a phone the chip row would leave the title no room: the covers give up a few dp
        // first, so the hero keeps at least one line.
        val chipRowHeight = if (showsChips) 64.dp else 0.dp
        val railChrome = focusBleed() * 2 + 6.dp
        val roomForCovers = maxHeight - chipRowHeight - HeroMinHeight - railChrome
        val coverWidth = minOf(dimens.cardWidth * 0.9f, roomForCovers * dimens.boxArtAspect).coerceAtLeast(dimens.cardWidth * 0.6f)
    Column(Modifier.fillMaxSize()) {
        // Title area takes whatever the rows leave; on short screens it drops to one line.
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = VelaTheme.dimens.screenPadding),
        ) {
            val roomy = maxHeight >= 150.dp
            // Below this the display title and the facts do not both fit: the title steps down a
            // size, so the focused game never loses what is known about it.
            val short = maxHeight < 92.dp
            val logoHeight = (maxHeight - (if (short) 30.dp else 48.dp)).coerceIn(32.dp, 120.dp)
            AnimatedContent(
                targetState = spotlight,
                transitionSpec = {
                    // The new title rises on the expressive spatial spring while the old one fades
                    // quickly, so a D-pad run never shows two titles fighting.
                    (fadeIn(VelaSprings.effects()) + slideInVertically(VelaSprings.spatial()) { it / 6 }) togetherWith
                        (fadeOut(VelaSprings.effectsFast()) + slideOutVertically(VelaSprings.spatial()) { -it / 10 })
                },
                label = "spotlightHero",
                modifier = Modifier.align(Alignment.BottomStart).padding(bottom = if (roomy) 10.dp else 4.dp),
            ) { s ->
                Column(Modifier.fillMaxWidth(0.66f)) {
                    val logo = focusedGame?.logo?.takeIf { s?.gameId == focusedGame.id.value }
                    if (logo != null) {
                        VelaImage(
                            model = artworkModel(logo),
                            contentDescription = s?.title,
                            // The logo is the title: as tall as the hero area allows once the facts line fits.
                            modifier = Modifier.height(logoHeight).fillMaxWidth(0.8f),
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.BottomStart,
                            placeholder = {},
                        )
                    } else {
                        Text(
                            s?.title ?: "Welcome back",
                            // Over a sharp scene the title carries its own soft shadow.
                            style = (if (short) VelaTheme.typography.title else VelaTheme.typography.display).copy(shadow = TitleShadow),
                            color = colors.onBackground,
                            maxLines = if (roomy) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(if (roomy) 8.dp else 2.dp))
                    // Plain facts under the title, read over the artwork: the hint bar already says
                    // what A and X do, so the hero carries only the game.
                    Text(
                        metaLine(s?.subtitle?.takeIf { it.isNotBlank() } ?: if (s == null) "Pick up where you left off" else "Not played yet"),
                        style = VelaTheme.typography.body.copy(shadow = TitleShadow),
                        color = colors.onBackground.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (games.isNotEmpty()) {
            Rail("", autoFocus = true, memory = memory) {
                rememberedItems(memory, games, key = { it.id.value }) { game ->
                    val accent = state.platformOf(game)?.platform?.color() ?: colors.accentSecondary
                    GameCard(
                        game = game,
                        accent = accent,
                        // The covers are the stars of this Home: larger than on any rail.
                        width = coverWidth,
                        onClick = { viewModel.launch(game) },
                        onLongPress = { viewModel.openMenu(game) },
                        onFocused = {
                            viewModel.spotlightGame(game)
                            // The next scene either way is decoded before the D-pad reaches it.
                            val i = games.indexOf(game)
                            prefetch(games.getOrNull(i + 1)?.let { it.background ?: it.boxArt })
                            prefetch(games.getOrNull(i - 1)?.let { it.background ?: it.boxArt })
                        },
                    )
                }
            }
        }
        if (showsChips) {
            Spacer(Modifier.height(4.dp))
            Rail("", autoFocus = games.isEmpty(), memory = memory, compact = true) {
                if (state.showsPlatforms) {
                    rememberedItems(memory, state.platforms, key = { it.id.value }) { entry ->
                        PlatformChip(
                            shortName = entry.platform.shortName,
                            count = entry.gameCount,
                            accent = entry.platform.color(),
                            icon = entry.iconPath,
                            onClick = { navigation.openPlatform(entry.id) },
                            onFocused = { viewModel.spotlightPlatform(entry) },
                        )
                    }
                }
                quickAppChips(quickApps, memory)
            }
        }
        Spacer(Modifier.height(6.dp))
    }
    }
}

/**
 * The title and the line of facts under it: the least the hero can live with. The covers give up
 * a little height before the focused game loses what is known about it.
 */
private val HeroMinHeight = 72.dp

private val TitleShadow = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 2f), blurRadius = 14f)

/** One row for the whole Home: what you were playing, then favourites, then what is new; no repeats. */
private fun HomeUiState.spotlightGames(): List<GameSummary> = gamesInOrder(40)
