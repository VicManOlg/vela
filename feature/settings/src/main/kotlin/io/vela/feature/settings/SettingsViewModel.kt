package io.vela.feature.settings

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.vela.core.data.repository.LibraryRepository
import io.vela.core.data.repository.AppsRepository
import io.vela.core.model.AppEntry
import io.vela.core.data.repository.PlatformEntry
import io.vela.core.data.repository.ScrapeRepository
import io.vela.core.data.system.HomeAppRole
import io.vela.core.data.system.StorageAccess
import io.vela.core.data.system.UserPlayers
import io.vela.core.data.usecase.PlayGame
import io.vela.core.model.AppSettings
import io.vela.core.model.AppearanceOverrides
import io.vela.core.model.HomeLayout
import io.vela.core.model.LibraryLayout
import io.vela.core.model.LibraryView
import io.vela.core.model.TabBarMode
import io.vela.core.model.LibrarySource
import io.vela.core.model.LibrarySourceId
import io.vela.core.model.MetadataProviderInfo
import io.vela.core.model.PlatformId
import io.vela.core.model.PlatformVisibility
import io.vela.core.model.PlayerDefinition
import io.vela.core.model.PlayerId
import io.vela.core.model.ScanProgress
import io.vela.core.model.SourceAccess
import io.vela.core.model.ThemeSpec
import io.vela.core.model.ScrapeProgress
import io.vela.core.data.repository.AppSettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import io.vela.core.data.repository.ThemeRepository

enum class SettingsSection(val title: String, val summary: String) {
    LIBRARY("Library", "Folders, scanning, hidden games"),
    PLATFORMS("Systems", "Which systems show, their emulators and order"),
    EMULATORS("Emulators", "Installed and supported players"),
    SCRAPING("Metadata", "Artwork, descriptions and accounts"),
    THEME("Theme", "Pick a look; tune colours, cards and text"),
    LAYOUT("Layout", "Home, systems and library views, tab bar"),
    INTERFACE("Interface", "Size, clock, hints, sounds, motion"),
    CONTROLLER("Controller", "Buttons, sticks, repeat speed"),
    ANDROID("Android apps", "Quick apps and game detection"),
    ADVANCED("Advanced", "Home app, storage, about"),
}

data class PlayerStatus(val definition: PlayerDefinition, val installedPackage: String?)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: AppSettingsRepository,
    private val storage: StorageAccess,
    private val homeRole: HomeAppRole,
    private val library: LibraryRepository,
    private val scrape: ScrapeRepository,
    private val play: PlayGame,
    private val apps: AppsRepository,
    private val userPlayers: UserPlayers,
    val themes: ThemeRepository,
) : ViewModel() {

    /** Section being edited and the installed apps while an app picker is open, null otherwise. */
    data class AppPicker(val mode: PlatformId, val entries: List<AppEntry>)

    private val _appPicker = MutableStateFlow<AppPicker?>(null)
    val appPicker: StateFlow<AppPicker?> = _appPicker.asStateFlow()

    fun openAppPicker(asGames: Boolean) = viewModelScope.launch {
        _appPicker.value = AppPicker(if (asGames) PlatformId.ANDROID else PlatformId.ANDROID_APPS, apps.installedApps())
    }

    fun closeAppPicker() { _appPicker.value = null }

    fun toggleApp(entry: AppEntry) = viewModelScope.launch {
        val mode = _appPicker.value?.mode ?: return@launch
        when {
            entry.shownAs == mode -> apps.remove(entry.app.packageName)
            mode == PlatformId.ANDROID -> apps.addAsGame(entry.app.packageName)
            else -> apps.addAsApp(entry.app.packageName)
        }
        _appPicker.value = AppPicker(mode, apps.installedApps())
    }

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), settingsRepository.loaded)
    val sources: StateFlow<List<LibrarySource>> = library.observeSources()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val platforms: StateFlow<List<PlatformEntry>> = library.observeAllPlatforms()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val scanProgress: StateFlow<ScanProgress> = library.scanProgress
    val scrapeProgress: StateFlow<ScrapeProgress> = scrape.progress

    private val _artworkBytes = MutableStateFlow(0L)
    val artworkBytes: StateFlow<Long> = _artworkBytes

    private val _section = MutableStateFlow(SettingsSection.LIBRARY)
    val section: StateFlow<SettingsSection> = _section.asStateFlow()
    fun selectSection(value: SettingsSection) { _section.value = value }

    init { refreshStorageStats() }

    fun update(transform: (AppSettings) -> AppSettings) = viewModelScope.launch { settingsRepository.update(transform) }

    // ---- Library ------------------------------------------------------------------------------

    fun addTreeSource(uri: Uri, platformId: PlatformId?) = viewModelScope.launch {
        val name = storage.persistTree(uri)
        val id = library.addSource(uri.toString(), name, SourceAccess.DOCUMENT_TREE, platformId)
        library.scanSource(id)
    }

    fun addPathSource(path: String, platformId: PlatformId?) = viewModelScope.launch {
        val file = File(path)
        if (!file.isDirectory) return@launch
        val id = library.addSource(file.absolutePath, file.name.ifEmpty { path }, SourceAccess.FILE, platformId)
        library.scanSource(id)
    }

    fun removeSource(id: LibrarySourceId) = viewModelScope.launch { library.removeSource(id) }
    fun setSourcePlatform(source: LibrarySource, platformId: PlatformId?) = viewModelScope.launch {
        library.setSourcePlatform(source, platformId)
        library.scanSource(source.id)
    }
    fun toggleSource(source: LibrarySource) = viewModelScope.launch { library.setSourceEnabled(source, !source.enabled) }
    fun scanNow() = library.scanInBackground()
    fun rescanSource(source: LibrarySource) = viewModelScope.launch { library.scanSource(source.id) }
    fun cancelScan() = library.cancelScan()

    suspend fun suggestedFolders(): List<File> = storage.suggestedFolders()

    fun hasAllFilesAccess(): Boolean = storage.hasAllFilesAccess()

    fun allFilesAccessIntent(): Intent = storage.allFilesAccessIntent()

    // ---- Platforms / players ------------------------------------------------------------------

    fun setPlatformVisibility(entry: PlatformEntry, visibility: PlatformVisibility) = viewModelScope.launch {
        library.updatePlatformSettings(entry.settings.copy(visibility = visibility))
    }

    /** A blank name, or the catalog's own, clears the custom name. */
    fun renamePlatform(entry: PlatformEntry, name: String) = viewModelScope.launch {
        library.updatePlatformSettings(entry.settings.copy(customName = name.trim().takeIf { it.isNotEmpty() && it != entry.platform.name }))
    }

    fun movePlatform(entry: PlatformEntry, delta: Int) = viewModelScope.launch { library.movePlatform(entry, delta) }

    /** Where to get an emulator that is not installed, best first: Play Store app, Play Store web, its website. */
    fun installIntents(definition: PlayerDefinition): List<Intent> {
        val pkg = definition.packages.firstOrNull()
        return listOfNotNull(
            pkg?.let { "market://details?id=$it" },
            pkg?.let { "https://play.google.com/store/apps/details?id=$it" },
            definition.website,
        ).map { Intent(Intent.ACTION_VIEW, Uri.parse(it)) }
    }

    fun setPlatformPlayer(entry: PlatformEntry, playerId: PlayerId?, coreId: String?) = viewModelScope.launch {
        library.updatePlatformSettings(entry.settings.copy(playerId = playerId, coreId = coreId))
    }

    suspend fun playerOptions(entry: PlatformEntry): List<PlayerStatus> =
        play.optionsFor(entry.platform).map { PlayerStatus(it.definition, it.installedPackage) }

    fun playerName(id: PlayerId): String? = play.playerName(id)

    private val _players = MutableStateFlow<List<PlayerStatus>?>(null)
    /** Settings > Emulators; null until the first lookup finishes. */
    val players: StateFlow<List<PlayerStatus>?> = _players.asStateFlow()

    fun refreshPlayers() = viewModelScope.launch {
        _players.value = play.allPlayers().map { PlayerStatus(it.definition, it.installedPackage) }
    }

    /** A custom players.json is installed; it applies after the next start. */
    val customPlayers: StateFlow<Boolean> = userPlayers.present

    private val _playersImport = MutableStateFlow<String?>(null)
    /** Result of the last players.json import, shown once; null when there is nothing to say. */
    val playersImport: StateFlow<String?> = _playersImport.asStateFlow()

    fun importPlayers(uri: Uri) = viewModelScope.launch {
        _playersImport.value = userPlayers.import(uri).fold(
            onSuccess = { n -> if (n == 1) "1 emulator added. Restart Vela to use it." else "$n emulators added. Restart Vela to use them." },
            onFailure = { "That file is not a valid players.json: ${it.message}" },
        )
    }

    fun dismissPlayersImport() { _playersImport.value = null }
    fun removeCustomPlayers() = userPlayers.remove()

    // ---- Scraping -----------------------------------------------------------------------------

    fun providers(): List<MetadataProviderInfo> = scrape.providers()
    fun scrapeMissing() = scrape.scrapeMissingInBackground()
    fun cancelScrape() = scrape.cancel()

    // ---- Storage ------------------------------------------------------------------------------

    fun refreshStorageStats() = viewModelScope.launch { _artworkBytes.value = scrape.artworkBytes() }

    // ---- Launcher -----------------------------------------------------------------------------

    fun isDefaultLauncher(): Boolean = homeRole.isDefaultLauncher()
    fun requestHomeRoleIntent(): Intent = homeRole.requestIntent()
    fun homeSettingsIntent(): Intent = homeRole.homeSettingsIntent()
    fun androidSettingsIntent(): Intent = homeRole.androidSettingsIntent()

    fun themeById(id: String): ThemeSpec = themes.byId(id)

    /** The active theme wearing its chosen scheme: what every "Theme default" in Settings refers to. */
    fun baseTheme(settings: AppSettings): ThemeSpec = themes.resolve(settings.themeId, settings.themeSchemeId)

    /** Null picks the theme as shipped. The look's tweaks stay: a scheme is part of the theme, not a new one. */
    fun selectScheme(id: String?) = update { it.copy(themeId = baseTheme(it).id, themeSchemeId = id) }
    fun reloadThemes() = themes.reload()
    fun importTheme(uri: Uri) = viewModelScope.launch {
        themes.import(uri)
            .onSuccess { spec -> settingsRepository.update { it.copy(themeId = spec.id) } }
    }
    /** Changes the user's tweaks layered over the theme (Settings > Appearance). */
    fun updateAppearance(transform: (AppearanceOverrides) -> AppearanceOverrides) = update { it.copy(appearance = transform(it.appearance)) }
    /** A theme shows as designed: picking one drops the tweaks and layout picks made over the previous one. */
    fun selectTheme(id: String) = update { it.asDesigned().copy(themeId = id, themeSchemeId = null) }
    fun resetAppearance() = update { it.asDesigned() }
    fun resetLayout() = update { it.withThemeLayout() }

    private fun AppSettings.asDesigned() = withThemeLayout().copy(appearance = AppearanceOverrides(), gridColumns = 0)
    private fun AppSettings.withThemeLayout() = copy(homeLayout = HomeLayout.THEME, libraryLayout = LibraryLayout.THEME, gameListView = LibraryView.THEME, tabBar = TabBarMode.THEME)
    fun resetCustomTheme() = viewModelScope.launch { themes.clearCustom() }

    val appVersion: String get() = homeRole.appVersion
}
