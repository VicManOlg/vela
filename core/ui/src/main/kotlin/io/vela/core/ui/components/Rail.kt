package io.vela.core.ui.components

import androidx.compose.foundation.focusGroup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.vela.core.ui.theme.VelaTheme

/**
 * Horizontal shelf with a heading. `focusRestorer` returns focus to the last focused child when
 * the user comes back to the row; padding gives scaled cards room so they never get clipped.
 */
@Composable
fun Rail(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    state: LazyListState = rememberLazyListState(),
    focusRequester: FocusRequester? = null,
    /** Move focus into this rail as soon as it appears (first rail of a screen). */
    autoFocus: Boolean = false,
    /** With [autoFocus], the focus first goes back to the item [memory] remembers, in any rail. */
    memory: FocusMemory? = null,
    trailing: (@Composable () -> Unit)? = null,
    /** Chips, not cards: they barely grow on focus, so the row keeps only a sliver of vertical room. */
    compact: Boolean = false,
    /** Gap between items; rows of large tiles ask for more so the focused one does not lie over its neighbours. */
    spacing: Dp? = null,
    content: LazyListScope.() -> Unit,
) {
    val dimens = VelaTheme.dimens
    val bleed = if (compact) 8.dp else focusBleed()
    val requester = focusRequester ?: remember { FocusRequester() }
    if (autoFocus) {
        // Wait for the items: at start-up the lists arrive a moment after the screen, and a focus
        // request on an empty row fails silently, leaving the first D-pad press to seat the focus.
        val hasItems by remember(state) { derivedStateOf { state.layoutInfo.totalItemsCount > 0 } }
        LaunchedEffect(hasItems) {
            if (!hasItems) return@LaunchedEffect
            withFrameNanos { }
            withFrameNanos { }
            if (memory?.restore() != true) {
                // The remembered item is gone or scrolled out of composition: start from the first one, in view.
                state.scrollToItem(0)
                runCatching { requester.requestFocus() }
            }
        }
    }
    Column(modifier.fillMaxWidth()) {
        if (title.isNotEmpty() || subtitle != null || trailing != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = dimens.screenPadding),
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = VelaTheme.typography.headline, color = VelaTheme.colors.onBackground)
                    if (subtitle != null) Text(subtitle, style = VelaTheme.typography.caption, color = VelaTheme.colors.muted)
                }
                trailing?.invoke()
            }
            Spacer(Modifier.height(8.dp))
        }
        FocusRoom(spacing ?: dimens.railSpacing) {
        LazyRow(
            state = state,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(requester)
                .focusRestorer()
                .focusGroup(),
            contentPadding = PaddingValues(horizontal = dimens.screenPadding, vertical = bleed),
            horizontalArrangement = Arrangement.spacedBy(spacing ?: dimens.railSpacing),
            content = content,
        )
        }
    }
}
