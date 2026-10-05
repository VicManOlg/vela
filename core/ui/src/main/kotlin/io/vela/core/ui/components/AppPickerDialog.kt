package io.vela.core.ui.components

import androidx.compose.runtime.Composable
import io.vela.core.model.AppEntry
import io.vela.core.model.PlatformId
import io.vela.core.ui.image.appIconModel

/**
 * Picker over every launchable app, with its real icon. Selecting adds the app to the section
 * [mode] (games or quick apps); selecting an app already there removes it. Shared by Home,
 * the Android screen and Settings so the three stay identical.
 */
@Composable
fun AppPickerDialog(
    mode: PlatformId,
    entries: List<AppEntry>,
    onToggle: (AppEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val asGames = mode == PlatformId.ANDROID
    VelaMenuDialog(
        title = if (asGames) "Choose games" else "Choose apps",
        subtitle = "Select to add, select again to remove",
        options = entries.map { e ->
            val shownHere = e.shownAs == mode
            MenuOption(
                id = e.app.packageName,
                label = e.app.label,
                description = when {
                    shownHere -> if (asGames) "In your Android games" else "In your quick apps"
                    e.shownAs != null -> if (asGames) "In your quick apps" else "In your Android games"
                    e.app.isGame -> "Detected as a game"
                    else -> null
                },
                image = appIconModel(e.app.packageName),
                selected = shownHere,
            )
        },
        onSelect = { opt -> entries.firstOrNull { it.app.packageName == opt.id }?.let(onToggle) },
        onDismiss = onDismiss,
    )
}
