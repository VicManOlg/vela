package io.vela.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import io.vela.core.ui.components.pageEntrance
import kotlinx.coroutines.launch
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.lazy.rememberLazyListState
import io.vela.core.ui.components.rememberedItems
import io.vela.core.ui.components.rememberFocusMemory
import io.vela.core.model.ControllerLayout
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Check
import io.vela.core.model.HomeRail
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.vela.core.data.repository.PlatformEntry
import io.vela.core.data.repository.isVisible
import io.vela.core.model.AppSettings
import io.vela.core.model.ConfirmButton
import io.vela.core.model.LibrarySource
import io.vela.core.model.PlatformId
import io.vela.core.model.PlatformKind
import io.vela.core.model.PlatformVisibility
import io.vela.core.model.ScanProgress
import io.vela.core.model.ScrapeProgress
import io.vela.core.ui.components.ConfirmDialog
import io.vela.core.ui.components.AppPickerDialog
import io.vela.core.ui.components.rememberAutoFocus
import androidx.compose.ui.focus.focusRequester
import io.vela.core.ui.components.MenuOption
import io.vela.core.ui.components.SectionHeader
import io.vela.core.ui.components.SettingRow
import io.vela.core.ui.components.TextInputDialog
import io.vela.core.ui.components.VelaMenuDialog
import io.vela.core.ui.components.velaFocusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import io.vela.core.ui.input.GamepadButton
import io.vela.core.ui.input.GamepadHandler
import io.vela.core.ui.theme.VelaTheme

/**
 * Settings: sections on the left, content on the right. L2/R2 switch sections so the user never
 * has to move focus back across the screen.
 */
@Composable
fun SettingsScreen(
    onBackgroundAccent: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val section by viewModel.section.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val appPicker by viewModel.appPicker.collectAsStateWithLifecycle()
    val colors = VelaTheme.colors

    LaunchedEffect(Unit) { onBackgroundAccent(0xFF3D7BFF) }

    val sectionList = rememberLazyListState()
    val sectionFocus = remember { SettingsSection.entries.associateWith { FocusRequester() } }
    val scope = rememberCoroutineScope()
    // L2/R2 change the page and take the focus to its row, or the ring stays on the old page.
    fun showSection(next: SettingsSection) {
        viewModel.selectSection(next)
        scope.launch {
            sectionList.scrollToItem(next.ordinal)
            withFrameNanos { }
            runCatching { sectionFocus.getValue(next).requestFocus() }
        }
    }

    GamepadHandler { button ->
        val sections = SettingsSection.entries
        when (button) {
            GamepadButton.L2 -> { showSection(sections[(sections.indexOf(section) - 1 + sections.size) % sections.size]); true }
            GamepadButton.R2 -> { showSection(sections[(sections.indexOf(section) + 1) % sections.size]); true }
            else -> false
        }
    }

    Row(modifier.fillMaxSize().padding(horizontal = VelaTheme.dimens.screenPadding)) {
        Column(Modifier.width(340.dp).fillMaxHeight()) {
            Spacer(Modifier.height(12.dp))
            val memory = rememberFocusMemory()
            val autoFocus = rememberAutoFocus(memory = memory)
            LazyColumn(Modifier.focusRequester(autoFocus).focusRestorer().focusGroup(), state = sectionList, verticalArrangement = Arrangement.spacedBy(2.dp), contentPadding = PaddingValues(bottom = 80.dp)) {
                rememberedItems(memory, SettingsSection.entries, key = { it.name }) { s ->
                    SettingRow(
                        modifier = Modifier.focusRequester(sectionFocus.getValue(s)),
                        title = s.title,
                        description = s.summary,
                        // The mark keeps its place on every row, so the text never re-wraps as the selection moves.
                        trailing = { Box(Modifier.size(8.dp).clip(CircleShape).background(if (s == section) VelaTheme.colors.accent else Color.Transparent)) },
                        onClick = { viewModel.selectSection(s) },
                        onFocused = { viewModel.selectSection(s) },
                    )
                }
            }
        }
        Spacer(Modifier.width(32.dp))
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Spacer(Modifier.height(12.dp))
            // A new section rises into place, so L2/R2 read as turning a page.
            LazyColumn(Modifier.fillMaxSize().pageEntrance(section).focusRestorer().focusGroup(), verticalArrangement = Arrangement.spacedBy(2.dp), contentPadding = PaddingValues(bottom = 80.dp)) {
                when (section) {
                    SettingsSection.LIBRARY -> librarySection(viewModel, settings)
                    SettingsSection.PLATFORMS -> platformsSection(viewModel)
                    SettingsSection.EMULATORS -> emulatorsSection(viewModel)
                    SettingsSection.SCRAPING -> scrapingSection(viewModel, settings)
                    SettingsSection.THEME -> themeSection(viewModel, settings)
                    SettingsSection.LAYOUT -> layoutSection(viewModel, settings)
                    SettingsSection.INTERFACE -> interfaceSection(viewModel, settings)
                    SettingsSection.CONTROLLER -> controllerSection(viewModel, settings)
                    SettingsSection.ANDROID -> androidSection(viewModel, settings)
                    SettingsSection.ADVANCED -> advancedSection(viewModel, settings)
                }
            }
        }
    }
    appPicker?.let { AppPickerDialog(mode = it.mode, entries = it.entries, onToggle = viewModel::toggleApp, onDismiss = viewModel::closeAppPicker) }
}

private typealias Scope = androidx.compose.foundation.lazy.LazyListScope

// ---- Library ----------------------------------------------------------------------------------

private fun Scope.librarySection(vm: SettingsViewModel, settings: AppSettings) {
    item { LibrarySources(vm) }
    item { SectionHeader("Scanning") }
    item {
        val progress by vm.scanProgress.collectAsStateWithLifecycle()
        val (title, desc) = when (val p = progress) {
            ScanProgress.Idle -> "Scan now" to "Looks for new, changed and removed files"
            is ScanProgress.Running -> "Scanning ${p.source}…" to "${p.filesSeen} files seen, ${p.gamesFound} games so far"
            is ScanProgress.Finished -> "Scan now" to "Last scan: +${p.result.added} new, ${p.result.updated} changed, ${p.result.removed} missing in ${p.result.durationMs / 1000}s"
            is ScanProgress.Failed -> "Scan now" to "Last scan failed: ${p.message}"
        }
        SettingRow(title, description = desc, onClick = { if (progress is ScanProgress.Running) vm.cancelScan() else vm.scanNow() })
    }
    item { SettingRow("Scan on startup", description = "Refresh the library each time Vela opens", checked = settings.scanOnStartup, onClick = { vm.update { it.copy(scanOnStartup = !it.scanOnStartup) } }) }
    item { SettingRow("Remove missing games", description = "Delete entries whose file is gone instead of keeping their stats", checked = settings.purgeMissingGames, onClick = { vm.update { it.copy(purgeMissingGames = !it.purgeMissingGames) } }) }
    item { SectionHeader("Display") }
    item { SettingRow("Show hidden games", checked = settings.showHiddenGames, onClick = { vm.update { it.copy(showHiddenGames = !it.showHiddenGames) } }) }
    item { SettingRow("Merge regional versions", description = "Show one card per game; other regions appear in its details", checked = settings.hideDuplicateRegions, onClick = { vm.update { it.copy(hideDuplicateRegions = !it.hideDuplicateRegions) } }) }
}

@Composable
private fun LibrarySources(vm: SettingsViewModel) {
    val sources by vm.sources.collectAsStateWithLifecycle()
    val platforms by vm.platforms.collectAsStateWithLifecycle()
    var addMenu by remember { mutableStateOf(false) }
    var pathInput by remember { mutableStateOf(false) }
    var pendingPlatformFor by remember { mutableStateOf<LibrarySource?>(null) }
    var removing by remember { mutableStateOf<LibrarySource?>(null) }
    var editing by remember { mutableStateOf<LibrarySource?>(null) }
    val treePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        uri?.let { vm.addTreeSource(it, null) }
    }

    Column {
        SectionHeader("Folders")
        sources.forEach { source ->
            SettingRow(
                title = source.displayName,
                description = listOfNotNull(
                    source.platformId?.let { id -> platforms.firstOrNull { it.id == id }?.displayName ?: id.value } ?: "Systems detected from folder names",
                    if (source.lastScanGameCount > 0) "${source.lastScanGameCount} games" else null,
                    if (!source.enabled) "Disabled" else null,
                ).joinToString("   "),
                icon = if (source.access.name == "FILE") Icons.Rounded.Folder else Icons.Rounded.FolderOpen,
                onClick = { editing = source },
            )
        }
        SettingRow("Add folder", icon = Icons.Rounded.Add, onClick = { addMenu = true })
    }

    if (addMenu) {
        val suggested by produceState(emptyList<java.io.File>()) { value = vm.suggestedFolders() }
        val hasAccess = vm.hasAllFilesAccess()
        VelaMenuDialog(
            title = "Add folder",
            subtitle = if (hasAccess) "Pick a common location, type a path or browse" else "Browse with the system picker, or grant All files access in Storage for faster scans",
            options = buildList {
                if (hasAccess) suggested.forEach { add(MenuOption("path:${it.absolutePath}", it.name, description = it.absolutePath, icon = Icons.Rounded.Folder)) }
                if (hasAccess) add(MenuOption("type", "Type a path…", icon = Icons.Rounded.Folder))
                add(MenuOption("browse", "Browse…", description = "System folder picker", icon = Icons.Rounded.FolderOpen))
            },
            onSelect = { opt ->
                addMenu = false
                when {
                    opt.id == "browse" -> treePicker.launch(null)
                    opt.id == "type" -> pathInput = true
                    opt.id.startsWith("path:") -> vm.addPathSource(opt.id.removePrefix("path:"), null)
                }
            },
            onDismiss = { addMenu = false },
        )
    }
    if (pathInput) {
        TextInputDialog("Folder path", "/storage/emulated/0/ROMs", "/storage/emulated/0/ROMs", "Add", onConfirm = { vm.addPathSource(it, null); pathInput = false }, onDismiss = { pathInput = false })
    }
    editing?.let { source ->
        VelaMenuDialog(
            title = source.displayName,
            subtitle = source.uri,
            options = listOf(
                MenuOption("platform", "Assign to one system…", description = "Use when the folder holds a single system"),
                MenuOption("toggle", if (source.enabled) "Disable" else "Enable"),
                MenuOption("rescan", "Rescan this folder"),
                MenuOption("remove", "Remove folder", icon = Icons.Rounded.Delete, danger = true),
            ),
            onSelect = { opt ->
                editing = null
                when (opt.id) {
                    "platform" -> pendingPlatformFor = source
                    "toggle" -> vm.toggleSource(source)
                    "rescan" -> vm.rescanSource(source)
                    "remove" -> removing = source
                }
            },
            onDismiss = { editing = null },
        )
    }
    pendingPlatformFor?.let { source ->
        VelaMenuDialog(
            title = "System for ${source.displayName}",
            options = listOf(MenuOption("auto", "Detect from folder names", selected = source.platformId == null)) +
                platforms.filter { it.platform.kind != PlatformKind.ANDROID }.map { MenuOption(it.id.value, it.displayName, selected = it.id == source.platformId) },
            onSelect = { opt ->
                pendingPlatformFor = null
                vm.setSourcePlatform(source, opt.id.takeIf { it != "auto" }?.let(::PlatformId))
            },
            onDismiss = { pendingPlatformFor = null },
        )
    }
    removing?.let { source ->
        ConfirmDialog("Remove ${source.displayName}?", "Games found in this folder leave the library. Favourites and play time for them are lost.", "Remove", onConfirm = { vm.removeSource(source.id); removing = null }, onDismiss = { removing = null }, danger = true)
    }
}

// ---- Systems ----------------------------------------------------------------------------------

private fun Scope.platformsSection(vm: SettingsViewModel) {
    item { PlatformsList(vm) }
}

/** Every system in the user's order, hidden and empty ones included; a row opens the system's own page. */
@Composable
private fun PlatformsList(vm: SettingsViewModel) {
    val platforms by vm.platforms.collectAsStateWithLifecycle()
    val systems = remember(platforms) { platforms.filter { it.platform.kind != PlatformKind.ANDROID } }
    var editing by remember { mutableStateOf<PlatformId?>(null) }
    val shown = remember(systems) { systems.filter { it.isVisible } }
    val rest = remember(systems) { systems.filter { !it.isVisible } }
    Column {
        SectionHeader("Shown, in this order")
        shown.forEach { entry -> PlatformRow(entry, vm) { editing = entry.id } }
        SectionHeader("Not shown")
        rest.forEach { entry -> PlatformRow(entry, vm) { editing = entry.id } }
    }
    // Keyed by id, not by entry: the page keeps showing the system's live values after each change.
    systems.firstOrNull { it.id == editing }?.let { entry ->
        SystemPage(
            entry = entry,
            canMoveUp = entry.isVisible && shown.first().id != entry.id,
            canMoveDown = entry.isVisible && shown.last().id != entry.id,
            vm = vm,
            onClose = { editing = null },
        )
    }
}

@Composable
private fun PlatformRow(entry: PlatformEntry, vm: SettingsViewModel, onEdit: () -> Unit) {
    val playerName = entry.settings.playerId?.let(vm::playerName) ?: "Automatic"
    val games = when (entry.gameCount) { 0 -> "No games"; 1 -> "1 game"; else -> "${entry.gameCount} games" }
    SettingRow(
        title = entry.displayName,
        description = listOfNotNull(games, playerName, entry.settings.coreId).joinToString("   "),
        value = when (entry.settings.visibility) {
            PlatformVisibility.NEVER -> "Hidden"
            PlatformVisibility.ALWAYS -> "Always shown"
            PlatformVisibility.AUTO -> null
        },
        subdued = entry.settings.visibility == PlatformVisibility.AUTO,
        onClick = onEdit,
    )
}

private enum class SystemSub { SHOW, PLAYER, CORE, RENAME }

/** One system's options: when it shows, which emulator and core run it, its name and its place. */
@Composable
private fun SystemPage(entry: PlatformEntry, canMoveUp: Boolean, canMoveDown: Boolean, vm: SettingsViewModel, onClose: () -> Unit) {
    val context = LocalContext.current
    var sub by remember { mutableStateOf<SystemSub?>(null) }
    var installing by remember { mutableStateOf<PlayerStatus?>(null) }
    val players by produceState<List<PlayerStatus>?>(null, entry.id) { value = vm.playerOptions(entry) }
    val chosen = players?.firstOrNull { it.definition.id == entry.settings.playerId }
    val cores = chosen?.definition?.coresFor(entry.id).orEmpty()
    val games = when (entry.gameCount) { 0 -> "No games yet"; 1 -> "1 game"; else -> "${entry.gameCount} games" }
    VelaMenuDialog(
        title = entry.displayName,
        subtitle = listOf(games, entry.platform.extensions.joinToString(" ") { ".$it" }).filter { it.isNotBlank() }.joinToString("   "),
        options = buildList {
            add(MenuOption("show", "Show", description = "${entry.settings.visibility.label} · ${entry.settings.visibility.description}"))
            add(MenuOption("player", "Emulator", description = entry.settings.playerId?.let(vm::playerName) ?: "Automatic · first installed in the recommended order"))
            if (cores.isNotEmpty()) add(MenuOption("core", "Core", description = cores.firstOrNull { it.id == entry.settings.coreId }?.name ?: "${cores.first().name} (default)"))
            add(MenuOption("rename", "Rename", description = if (entry.settings.customName != null) "Catalog name: ${entry.platform.name}" else "Shown as ${entry.platform.name}"))
            add(MenuOption("up", "Move up", enabled = canMoveUp))
            add(MenuOption("down", "Move down", enabled = canMoveDown))
        },
        onSelect = { opt ->
            when (opt.id) {
                "show" -> sub = SystemSub.SHOW
                "player" -> sub = SystemSub.PLAYER
                "core" -> sub = SystemSub.CORE
                "rename" -> sub = SystemSub.RENAME
                "up" -> vm.movePlatform(entry, -1)
                "down" -> vm.movePlatform(entry, +1)
            }
        },
        onDismiss = onClose,
    )
    when (sub) {
        SystemSub.SHOW -> VelaMenuDialog(
            title = "Show ${entry.displayName}",
            options = PlatformVisibility.entries.map { MenuOption(it.name, it.label, description = it.description, selected = it == entry.settings.visibility) },
            onSelect = { opt -> vm.setPlatformVisibility(entry, PlatformVisibility.valueOf(opt.id)); sub = null },
            onDismiss = { sub = null },
        )
        SystemSub.PLAYER -> players?.let { options ->
            VelaMenuDialog(
                title = "Emulator for ${entry.displayName}",
                subtitle = "Emulators that are not installed open their store page",
                options = listOf(MenuOption("auto", "Automatic", description = "First installed emulator in the recommended order", selected = entry.settings.playerId == null)) +
                    options.map { p ->
                        MenuOption(
                            id = p.definition.id.value,
                            label = p.definition.name,
                            description = when {
                                p.installedPackage == null -> "Not installed · get it"
                                p.definition.coresFor(entry.id).isNotEmpty() -> "Then choose a core"
                                else -> p.installedPackage
                            },
                            selected = p.definition.id == entry.settings.playerId,
                        )
                    },
                onSelect = { opt ->
                    if (opt.id == "auto") {
                        vm.setPlatformPlayer(entry, null, null); sub = null
                    } else {
                        val status = options.first { it.definition.id.value == opt.id }
                        when {
                            status.installedPackage == null -> installing = status
                            status.definition.coresFor(entry.id).isEmpty() -> { vm.setPlatformPlayer(entry, status.definition.id, null); sub = null }
                            else -> { vm.setPlatformPlayer(entry, status.definition.id, null); sub = SystemSub.CORE }
                        }
                    }
                },
                onDismiss = { sub = null },
            )
        }
        SystemSub.CORE -> chosen?.let { player ->
            VelaMenuDialog(
                title = "${player.definition.name} core",
                subtitle = "Download cores inside RetroArch first (Online Updater)",
                options = cores.map { MenuOption(it.id, it.name, description = it.fileName, selected = it.id == entry.settings.coreId) },
                onSelect = { opt -> vm.setPlatformPlayer(entry, player.definition.id, opt.id); sub = null },
                onDismiss = { sub = null },
            )
        }
        SystemSub.RENAME -> TextInputDialog(
            title = "Rename ${entry.platform.name}",
            initial = entry.displayName,
            placeholder = entry.platform.name,
            confirmLabel = "Save",
            onConfirm = { vm.renamePlatform(entry, it); sub = null },
            onDismiss = { sub = null },
        )
        null -> Unit
    }
    installing?.let { p ->
        ConfirmDialog(
            title = "${p.definition.name} is not installed",
            message = "Get it from its store page, then come back and pick it for ${entry.displayName}.",
            confirmLabel = "Get it",
            onConfirm = { openFirst(context, vm.installIntents(p.definition)); installing = null },
            onDismiss = { installing = null },
        )
    }
}

/** Starts the first intent something on the device can handle (Play Store app, then web, then a site). */
private fun openFirst(context: android.content.Context, intents: List<android.content.Intent>) {
    intents.firstOrNull { runCatching { context.startActivity(it) }.isSuccess }
}

// ---- Emulators --------------------------------------------------------------------------------

private fun Scope.emulatorsSection(vm: SettingsViewModel) {
    item {
        // Re-check installed packages every time this page opens; the user may just have installed one.
        LaunchedEffect(Unit) { vm.refreshPlayers() }
        val all = vm.players.collectAsStateWithLifecycle().value.orEmpty()
        var showing by remember { mutableStateOf<PlayerStatus?>(null) }
        Column {
            SectionHeader("Installed")
            all.filter { it.installedPackage != null }.forEach { p -> SettingRow(p.definition.name, description = p.installedPackage, onClick = { showing = p }) }
            SectionHeader("Supported, not installed")
            all.filter { it.installedPackage == null }.forEach { p -> SettingRow(p.definition.name, description = p.definition.packages.firstOrNull() ?: "No package listed", onClick = { showing = p }) }
            SectionHeader("Custom emulators")
            val custom by vm.customPlayers.collectAsStateWithLifecycle()
            val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? -> uri?.let(vm::importPlayers) }
            SettingRow(
                "Import players.json",
                description = "Same schema as the bundled catalog; adds or replaces emulators after a restart",
                value = if (custom) "Installed" else null,
                onClick = { picker.launch(arrayOf("application/json", "text/plain", "*/*")) },
            )
            if (custom) SettingRow("Remove custom emulators", description = "Back to the built-in catalog after a restart", danger = true, onClick = vm::removeCustomPlayers)
            val imported by vm.playersImport.collectAsStateWithLifecycle()
            imported?.let { message ->
                ConfirmDialog(title = "Custom emulators", message = message, confirmLabel = "OK", onConfirm = vm::dismissPlayersImport, onDismiss = vm::dismissPlayersImport)
            }
        }
        showing?.let { p ->
            val context = LocalContext.current
            VelaMenuDialog(
                title = p.definition.name,
                subtitle = p.definition.notes ?: p.definition.website ?: "",
                options = buildList {
                    if (p.installedPackage == null) add(MenuOption("get", "Get it", description = "Opens its store page or website"))
                    p.definition.packages.forEach { add(MenuOption(it, it, description = if (it == p.installedPackage) "Installed" else "Not installed", selected = it == p.installedPackage)) }
                    if (p.definition.platforms.isNotEmpty()) add(MenuOption("platforms", "Systems: " + p.definition.platforms.joinToString(", ") { it.value }))
                },
                onSelect = { opt -> if (opt.id == "get") openFirst(context, vm.installIntents(p.definition)); showing = null },
                onDismiss = { showing = null },
            )
        }
    }
}

// ---- Scraping ---------------------------------------------------------------------------------

private fun Scope.scrapingSection(vm: SettingsViewModel, settings: AppSettings) {
    item {
        val progress by vm.scrapeProgress.collectAsStateWithLifecycle()
        val (title, desc) = when (val p = progress) {
            ScrapeProgress.Idle -> "Fetch missing artwork now" to "Downloads box art for games that have none"
            is ScrapeProgress.Running -> "Fetching ${p.done}/${p.total}…" to p.currentTitle
            is ScrapeProgress.Finished -> "Fetch missing artwork now" to "Last run: ${p.scraped} updated, ${p.notFound} not found, ${p.failed} failed"
            is ScrapeProgress.Stopped -> "Fetch missing artwork now" to "Stopped: ${p.reason}"
        }
        SettingRow(title, description = desc, onClick = { if (progress is ScrapeProgress.Running) vm.cancelScrape() else vm.scrapeMissing() })
    }
    item { SettingRow("Fetch artwork for new games", description = "Right after each scan", checked = settings.scraping.autoScrapeNewGames, onClick = { vm.update { it.copy(scraping = it.scraping.copy(autoScrapeNewGames = !it.scraping.autoScrapeNewGames)) } }) }
    item { SettingRow("Wi-Fi only", checked = settings.scraping.wifiOnly, onClick = { vm.update { it.copy(scraping = it.scraping.copy(wifiOnly = !it.scraping.wifiOnly)) } }) }
    item { SettingRow("Wikipedia descriptions", description = "Use the article lead as the description (CC BY-SA)", checked = settings.scraping.wikipediaDescriptions, onClick = { vm.update { it.copy(scraping = it.scraping.copy(wikipediaDescriptions = !it.scraping.wikipediaDescriptions)) } }) }
    item { SectionHeader("Providers") }
    item {
        var picking by remember { mutableStateOf(false) }
        val providers = remember { vm.providers() }
        val current = providers.firstOrNull { it.id == settings.scraping.metadataProviderId }
        SettingRow("Metadata source", description = current?.description, value = current?.name ?: settings.scraping.metadataProviderId, onClick = { picking = true })
        if (picking) {
            VelaMenuDialog(
                title = "Metadata source",
                options = providers.map { MenuOption(it.id, it.name, description = it.description, selected = it.id == settings.scraping.metadataProviderId) },
                onSelect = { opt -> vm.update { it.copy(scraping = it.scraping.copy(metadataProviderId = opt.id, artworkProviderIds = listOf(opt.id, "libretro").distinct())) }; picking = false },
                onDismiss = { picking = false },
            )
        }
    }
    // Only the chosen source's account: a login alone never switches the source.
    val provider = settings.scraping.metadataProviderId
    if (provider.contains("screenscraper", ignoreCase = true)) {
        item(key = "ssUser") { CredentialRow("ScreenScraper user", settings.scraping.screenScraperUser) { v -> vm.update { it.copy(scraping = it.scraping.copy(screenScraperUser = v)) } } }
        item(key = "ssPass") { CredentialRow("ScreenScraper password", settings.scraping.screenScraperPassword, secret = true) { v -> vm.update { it.copy(scraping = it.scraping.copy(screenScraperPassword = v)) } } }
    }
    if (provider.contains("steamgrid", ignoreCase = true)) {
        item(key = "sgdbKey") { CredentialRow("SteamGridDB API key", settings.scraping.steamGridDbApiKey, secret = true, description = "Optional: the built-in key is shared by every Vela user") { v -> vm.update { it.copy(scraping = it.scraping.copy(steamGridDbApiKey = v)) } } }
    }
    item { SectionHeader("Preferences") }
    item {
        var picking by remember { mutableStateOf(false) }
        val preferred = settings.scraping.preferredRegions.firstOrNull() ?: "eu"
        SettingRow("Preferred region", value = preferred.uppercase(), onClick = { picking = true })
        if (picking) {
            val regions = listOf("eu" to "Europe", "us" to "USA", "jp" to "Japan", "wor" to "World")
            VelaMenuDialog("Preferred region", regions.map { MenuOption(it.first, it.second, selected = it.first == preferred) },
                onSelect = { opt -> vm.update { it.copy(scraping = it.scraping.copy(preferredRegions = listOf(opt.id) + it.scraping.preferredRegions.filter { r -> r != opt.id })) }; picking = false },
                onDismiss = { picking = false })
        }
    }
}

@Composable
private fun CredentialRow(title: String, value: String, secret: Boolean = false, description: String? = null, onChange: (String) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    SettingRow(title, description = description, value = if (value.isEmpty()) "Not set" else if (secret) "••••••" else value, onClick = { editing = true })
    if (editing) {
        TextInputDialog(title, value, "", "Save", onConfirm = { onChange(it); editing = false }, onDismiss = { editing = false })
    }
}

// ---- Appearance: see AppearanceSection.kt ------------------------------------------------------

/**
 * Two-level editor for the Home sections: pick a section, then move it up or down or hide it.
 * Every choice is saved at once; the list reopens so several changes take a few presses.
 */
@Composable
internal fun HomeSectionsEditor(settings: AppSettings, vm: SettingsViewModel, onClose: () -> Unit) {
    val ordered = settings.homeRails + HomeRail.entries.filter { it !in settings.homeRails }
    var editing by remember { mutableStateOf<HomeRail?>(null) }
    val target = editing
    if (target == null) {
        VelaMenuDialog(
            title = "Home sections",
            subtitle = "Pick a section to move it or hide it. Empty sections never show.",
            options = ordered.map { r ->
                val hidden = r in settings.hiddenHomeRails
                MenuOption(r.name, r.label, description = if (hidden) "Hidden" else r.description, icon = if (hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Check)
            },
            onSelect = { editing = HomeRail.valueOf(it.id) },
            onDismiss = onClose,
        )
    } else {
        val index = ordered.indexOf(target)
        val hidden = target in settings.hiddenHomeRails
        VelaMenuDialog(
            title = target.label,
            subtitle = target.description,
            options = buildList {
                if (index > 0) add(MenuOption("up", "Move up", icon = Icons.Rounded.KeyboardArrowUp))
                if (index < ordered.lastIndex) add(MenuOption("down", "Move down", icon = Icons.Rounded.KeyboardArrowDown))
                add(if (hidden) MenuOption("show", "Show", icon = Icons.Rounded.Visibility) else MenuOption("hide", "Hide", icon = Icons.Rounded.VisibilityOff))
            },
            onSelect = { opt ->
                vm.update { s ->
                    val list = ordered.toMutableList()
                    when (opt.id) {
                        "up" -> java.util.Collections.swap(list, index, index - 1)
                        "down" -> java.util.Collections.swap(list, index, index + 1)
                    }
                    s.copy(
                        homeRails = list,
                        hiddenHomeRails = when (opt.id) {
                            "hide" -> (s.hiddenHomeRails + target).distinct()
                            "show" -> s.hiddenHomeRails - target
                            else -> s.hiddenHomeRails
                        },
                    )
                }
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

// ---- Controller -------------------------------------------------------------------------------

private fun Scope.controllerSection(vm: SettingsViewModel, settings: AppSettings) {
    item {
        var picking by remember { mutableStateOf(false) }
        SettingRow("Button layout", description = settings.controllerLayout.description, value = settings.controllerLayout.label, onClick = { picking = true })
        if (picking) {
            VelaMenuDialog("Button layout", ControllerLayout.entries.map { MenuOption(it.name, it.label, description = it.description, selected = it == settings.controllerLayout) },
                onSelect = { opt -> vm.update { it.copy(controllerLayout = ControllerLayout.valueOf(opt.id)) }; picking = false }, onDismiss = { picking = false })
        }
    }
    item {
        val layout = settings.controllerLayout
        val confirm = if (settings.confirmButton == ConfirmButton.A) "A" else "B"
        val back = if (settings.confirmButton == ConfirmButton.A) "B" else "A"
        SettingRow(
            "Confirm button",
            description = "${layout.glyphOf(confirm)} (${layout.positionOf(confirm)}) confirms, ${layout.glyphOf(back)} (${layout.positionOf(back)}) goes back",
            value = layout.glyphOf(confirm),
            onClick = { vm.update { it.copy(confirmButton = if (it.confirmButton == ConfirmButton.A) ConfirmButton.B else ConfirmButton.A) } },
        )
    }
    item { SettingRow("Navigate with analog sticks", checked = settings.analogStickNavigation, onClick = { vm.update { it.copy(analogStickNavigation = !it.analogStickNavigation) } }) }
    item { SettingRow("Vibration", checked = settings.hapticFeedback, onClick = { vm.update { it.copy(hapticFeedback = !it.hapticFeedback) } }) }
    item {
        var picking by remember { mutableStateOf(false) }
        SettingRow("Hold-to-scroll speed", value = when (settings.repeatIntervalMs) { in 0..60 -> "Fast"; in 61..120 -> "Normal"; else -> "Slow" }, onClick = { picking = true })
        if (picking) {
            VelaMenuDialog("Hold-to-scroll speed", listOf("Slow" to 160, "Normal" to 90, "Fast" to 50).map { MenuOption(it.second.toString(), it.first, selected = it.second == settings.repeatIntervalMs) },
                onSelect = { opt -> vm.update { it.copy(repeatIntervalMs = opt.id.toInt()) }; picking = false }, onDismiss = { picking = false })
        }
    }
    item { SectionHeader("Button map") }
    item { ButtonMapCard() }
}

/** Reference card: one focusable block (so the page scrolls to it) listing what each button does. */
@Composable
private fun ButtonMapCard() {
    val interaction = remember { MutableInteractionSource() }
    val map = listOf(
        "A / B" to "Confirm / back",
        "X" to "Game menu (also hold confirm); add games on Android, new collection in Collections",
        "Y" to "Sort or filter in game lists, favourite in details, quick apps on Android",
        "L1 / R1" to "Switch sections in the top bar",
        "L2 / R2" to "Switch settings pages",
        "Start" to "Display menu in game lists: view and sort",
    )
    Column(
        Modifier
            .fillMaxWidth()
            .velaFocusable(RoundedCornerShape(12.dp), interaction, onClick = {}, scaleOverride = 1f)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        map.forEach { (button, action) ->
            Row(verticalAlignment = Alignment.Top) {
                Text(button, style = VelaTheme.typography.bodyStrong, color = VelaTheme.colors.onBackground, modifier = Modifier.width(96.dp))
                Text(action, style = VelaTheme.typography.caption, color = VelaTheme.colors.muted)
            }
        }
    }
}

// ---- Android apps -----------------------------------------------------------------------------

private fun Scope.androidSection(vm: SettingsViewModel, settings: AppSettings) {
    item { SettingRow("Detect games automatically", description = "Adds apps Android classifies as games", checked = settings.autoDetectGames, onClick = { vm.update { it.copy(autoDetectGames = !it.autoDetectGames) } }) }
    item { SettingRow("Show system apps in the picker", checked = settings.showSystemApps, onClick = { vm.update { it.copy(showSystemApps = !it.showSystemApps) } }) }
    item(key = "pickApps") { SettingRow("Choose quick apps", description = "Apps pinned to Home, one press away from the games", onClick = { vm.openAppPicker(asGames = false) }) }
    item(key = "pickGames") { SettingRow("Choose Android games", description = "Installed games Android did not detect", onClick = { vm.openAppPicker(asGames = true) }) }
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    bytes < 1024L * 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
    else -> String.format(java.util.Locale.US, "%.1f GB", bytes / (1024.0 * 1024 * 1024))
}

// ---- Advanced ---------------------------------------------------------------------------------

private fun Scope.advancedSection(vm: SettingsViewModel, settings: AppSettings) {
    item {
        val context = LocalContext.current
        var isDefault by remember { mutableStateOf(vm.isDefaultLauncher()) }
        val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { isDefault = vm.isDefaultLauncher() }
        Column {
            SectionHeader("Home app")
            SettingRow(
                "Use Vela as the home app",
                description = if (isDefault) "Vela opens when you press Home. Android Settings stays one press away below." else "Android will ask you to confirm. You can switch back any time.",
                value = if (isDefault) "Active" else null,
                onClick = { roleLauncher.launch(vm.requestHomeRoleIntent()) },
            )
            SettingRow("Choose default home app", description = "Opens the Android chooser, also to restore the original launcher", onClick = { context.startActivity(vm.homeSettingsIntent()) })
            SettingRow("Android settings", description = "System settings, Wi-Fi, Bluetooth, controllers", onClick = { context.startActivity(vm.androidSettingsIntent()) })
        }
    }
    item {
        var granted by remember { mutableStateOf(vm.hasAllFilesAccess()) }
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { granted = vm.hasAllFilesAccess() }
        val bytes by vm.artworkBytes.collectAsStateWithLifecycle()
        LaunchedEffect(Unit) { granted = vm.hasAllFilesAccess() }
        Column {
            SectionHeader("Storage")
            SettingRow(
                "All files access",
                description = if (granted) "Granted. Fast scans and RetroArch launching work." else "Recommended on handhelds: fast scans and path-based emulators such as RetroArch.",
                value = if (granted) "On" else "Off",
                onClick = { launcher.launch(vm.allFilesAccessIntent()) },
            )
            SettingRow("Downloaded artwork", value = formatBytes(bytes), description = "Stored in app storage; works offline. Press to recount.", onClick = { vm.refreshStorageStats() })
        }
    }
    item {
        val context = LocalContext.current
        Column {
            SectionHeader("About")
            SettingRow("Vela ${vm.appVersion}", description = "Open source console frontend for Android handhelds. Opens the project page.", onClick = {
                context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse("https://github.com/VicManOlg/vela/releases")))
            })
        }
    }
    @Suppress("UNUSED_VARIABLE") val unused = settings
}
