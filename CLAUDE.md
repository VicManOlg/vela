# Vela — working notes for Claude

Vela is a console-style Android frontend for emulators and games (Kotlin, Jetpack Compose, Hilt,
Room, DataStore, Paging, Coil 3, OkHttp, kotlinx.serialization). Package `io.vela`, app id
`io.vela.frontend` (debug and perf builds: `io.vela.frontend.debug`). Landscape only, controller
first, touch supported everywhere. Public repo: https://github.com/VicManOlg/vela (GPL-3.0).

## Architecture rules

- Feature modules (`feature/*`) depend only on `core/data`, `core/ui`, `core/model`, `core/common`
  (enforced by `AndroidFeatureConventionPlugin`). They read settings through `AppSettingsRepository`;
  a type a feature needs from another core module belongs in `core/model`.
- Anything specific to an emulator, a system or a theme is **data, never code**:
  `core/catalog/src/main/resources/catalog/platforms.json`, `players.json`, `themes/*.json`.
  Adding an emulator means adding a JSON entry with its intent recipe (activity, action, extras,
  `{rom.uri}` / `{rom.path}` / `{rom.stem}` / `{package}` variables).
- The database is real user data (favourites, ratings, play time). Never rely on destructive
  migration: bump the version and add a `Migration` or an `AutoMigration`. Schemas are exported to
  `core/database/schemas`.
- Settings are one JSON document in DataStore (`AppSettings`); add fields with defaults, never
  rename or remove serialized names. Enum lists that may gain values use lenient serializers.
- Themes decide structure, not just colour: `ThemeLayout.homeLayout`, `libraryLayout`, `libraryView`,
  `showTabs`, `boxArtAspect`, `cardLabels`. User settings (`HomeLayout`, `LibraryLayout`,
  `gameListView`, `TabBarMode`) default to THEME; `AppSettings.libraryView` is the pre-0.3.1 field
  (every old install stored GRID there) and is no longer read. Systems views live in
  `feature/library` (`SystemStage.kt`, `PlatformsScreen.kt`, `SystemViews.kt`), game views in
  `GameGridScreen.kt` + `GameViews.kt`; a new enum value needs its `when` branch there and a
  bundled theme that uses it (`ThemeLayoutsTest` checks every value is used).
- Nine structural themes, one family: every bundled theme sets `description`, the family tokens
  (`focusRingGap`, `panelRadius`, `buttonRadius`, `tagRadius`) and Atkinson as body font
  (`ThemeLayoutsTest` enforces it). Palettes are `ThemeSpec.schemes` (ES-DE style colour schemes;
  the first is the theme as shipped); the user picks one with `AppSettings.themeSchemeId`.
  Day/Ember/Mono are schemes of Night, Azure of Wave, Pixel of Arcade; their old ids resolve
  through `ThemeCatalog.legacy` / `resolve(themeId, schemeId)`. Picking a theme resets the
  Appearance overrides and the Layout picks (`SettingsViewModel.selectTheme`): a theme shows as
  designed, and "Reset to theme" undoes both.
- The user's look tweaks live in `AppSettings.appearance` (`AppearanceOverrides`, every field
  nullable = "theme's value") and are applied once, in `AppViewModel.theme`, through
  `ThemeSpec.applying`. Screens keep reading `VelaTheme`; never apply overrides elsewhere. A new
  tunable means: a field in `ThemeSpec` (so themes can set it), a nullable field in
  `AppearanceOverrides`, one line in `applying`, one row in `AppearanceSection.kt`.
  Settings rows need stable `item(key = …)`; an inserted row without one steals the focus.
- Settings sections (`SettingsSection`): Library, Systems, Emulators, Metadata, Theme (picker,
  scheme, overrides, theme files), Layout (Home/systems/library views, tab bar), Interface (size,
  status row, sound, motion), Controller, Android apps, Advanced (home app, storage, about). Theme
  overrides go in Theme, plain preferences in Interface; never mix them. Metadata shows only the
  chosen provider's account rows. A row that does nothing does not exist: either wire it or drop
  it (reference text is one focusable card, like Controller > Button map).
- Systems: `platform_settings.visibility` (AUTO / ALWAYS / NEVER) and `sortOrder`;
  `PlatformEntry.isVisible` in `LibraryRepository` is the one rule Home and the Library share
  (`observeVisiblePlatforms()`); never filter systems elsewhere. Settings > Systems lists the shown
  ones in the user's order, then the rest; a system's page has Show, Emulator, Core, Rename, Move.
  Emulators that are not installed open their store page (`installIntents`). The user's own
  `players.json` lives in `filesDir` (`UserPlayers`) and merges into `PlayerCatalog` at start.
- Compose: animated values are read in `graphicsLayer` / `draw` lambdas, not in composition.
  `clickable` alone is not focusable on touch devices; use `velaFocusable` (sounds, ring, glow).
  Touch-only targets use `pointerInput` tap gestures. Dialogs consume gamepad buttons.
- A list that sets an initial focus (`rememberAutoFocus`, `Rail(autoFocus = true)`) takes a
  `rememberFocusMemory()` and builds its items with `rememberedItems` / `rememberedItemsIndexed`,
  or the focus goes back to the first item after a tab switch or a screen on top
  (`focusRestorer` alone does not survive the tab leaving composition).
- ViewModel tests use fakes of repository interfaces (`CollectionRepository` is the model) and
  `MainDispatcherRule`; pass its dispatcher to `runTest` and create the ViewModel lazily.
- Visual direction "Farol de puerto" lives in `vela-night.json` (navy, lantern-amber focus as the
  only warm colour, Archivo + Atkinson Hyperlegible Next). Text never shrinks below the floors in
  `resolveTheme` (body 16, labels 14, captions 13 sp); metadata lines go through `metaLine()`.
  Theme tokens: `focusGlow`, `focusRingGap` (ring outside artwork), `buttonRadius`, `tagRadius`,
  `panelRadius`; leaving them out keeps a theme's old look.
- Motion uses `VelaSprings` (the M3 Expressive springs: `spatialFast/spatial/spatialSlow` move,
  `effects*` fade and recolour); Material 1.4 has no `MotionScheme`. Every new animation checks
  `VelaTheme.motion.reduceMotion`. Pages swapped in place use `pageEntrance(key)`, dialogs
  `panelEntrance()` + `animatedScrim()`.
- `artworkTint` (theme effect + override): the focused game's colour comes down as
  `LocalStageTint`, a `State<Color>` read only in draw/layer lambdas, and only by the focused item.
  Background mode `stage` = sharp scene on the right over the same art decoded at 24 px.
- Covers fly between screens with `Modifier.sharedCover(gameId, shape)` (no-op without the
  `SharedTransitionLayout` in `VelaApp`). Only one element per game per screen: row thumbnails
  and hero scenes never take it. Inside `AnimatedContent`, wrap `aspectRatio` children in a Box.
- Quick apps (utilities pinned to Home) are rows of the `android_apps` platform, never a settings
  list. Every Home layout shows them through `quickAppItems` (chips, round buttons, ghost tiles)
  and keeps them out of its game lists; adding, removing and the icons go through the shared
  `AppPickerDialog`, used by Home, the Android screen and Settings alike.
- The focused artwork is a lit lantern: `velaFocusable` draws the ring plus an outer halo
  (`focusGlow`), and `focusBleed()` is the room it needs. A scrolling list of focusable art goes
  inside `FocusScrollMargin { }` so the focused item never sits against the viewport edge.
- Reading screens quieten the backdrop with `Modifier.quietBackdrop()`, applied on the route's
  root Column in `VelaApp` (hint bar included), never inside a screen: that leaves a seam.
- In the cover views (Grid, Compact, Wall) the focused game owns `GridHeader` (system as overline,
  game title in display, `gameFacts` below); views that already name the game keep the list title.
  The details cover takes the system's `boxArtAspect`.
- Touch-only targets (hints, dialog scrims, tappable labels) get `focusProperties { canFocus = false }`:
  outside touch mode a plain `clickable` becomes focusable and focus disappears into it.
- A carousel that tracks its own selection (`BookSystems`) follows the finger too: when a dragged
  scroll settles, the centred item becomes the selection and takes focus. Dialogs use `DialogPanel`
  (opacity floor `DialogPanelAlpha`), never a bare `GlassPanel`: glass themes let the screen behind
  show through the text. Home layouts leave room for the hint bar and size their art from the
  height that is left (`BoxWithConstraints`), so nothing falls off a short screen.
- A focused item never lies over its neighbours: `velaFocusable` caps its scale to the gap it sits
  in, less the ring (`LocalFocusRoom`; default = a rail with `railSpacing`). Every grid, and every
  row whose gap is not `railSpacing`, wraps itself in `FocusRoom(horizontal, vertical)`; a grid's
  vertical room also turns the lift off. `resolveTheme` keeps `railSpacing` wide enough for the
  ring. The bring-into-view margin (`FocusScrollMargin`) is provided once in `VelaApp` for all lists.
- Keyboard letter shortcuts (X/Y/Q/E) exist only in debuggable builds.

## Build, test, install

```bash
./gradlew :app:assembleDebug            # debuggable, slow (interpreter); for Android Studio
./gradlew :app:assemblePerf             # R8, not debuggable, same package/signature as debug: day-to-day testing
./gradlew :app:assembleRelease          # signed with vela-release.keystore (untracked), io.vela.frontend
./gradlew testDebugUnitTest :core:catalog:test
adb install -r app/build/outputs/apk/perf/app-perf.apk
adb shell cmd package compile -m speed -f io.vela.frontend.debug   # full speed from the first frame
```

Android 14+ waits on `adb install -r` while the app is in the foreground: `am force-stop` first.
Perf/release builds do not log (Timber is planted only in debug).

## Devices

- Emulator AVD `Medium_Phone` (`emulator-5554`), landscape 2400x1080. Launch it **from bash, by full
  path, detached**: `nohup /c/Users/vicma/AppData/Local/Android/Sdk/emulator/emulator.exe -avd
  Medium_Phone -no-window -gpu swiftshader_indirect -no-snapshot-load -no-snapshot-save
  -no-boot-anim > log 2>&1 & disown`. After a hang, kill `qemu-system-x86_64-headless.exe` and
  `rm -rf ~/.android/avd/Medium_Phone.avd/*.lock`. Never `adb kill-server` with the emulator up.
  Gboard stylus overlay: `adb shell settings put secure stylus_handwriting_enabled 0`.
- Git Bash mangles adb arguments that look like paths: prefix commands with `MSYS_NO_PATHCONV=1`
  and give `adb push` Windows-style local paths (`C:/...`).
- Test ROMs are empty placeholder files under `/sdcard/ROMs/<system>/`; the scanner only needs names.
- Samsung Galaxy A54 (serial `RZCW320TXYE`, Android 16) runs the perf build with real data.
- Odin 3 (serial `3bbfa807`, Android 15, 1920x1080) runs the **release** build with the owner's real
  library. Before `adb install -r`, pull the installed APK to `dist/backup/`. Blind `input keyevent`
  runs there have launched games and toggled a ROM folder: screenshot before every A or B, wait
  ~6 s after launch (the first D-pad press only seats focus on an empty list), and tap the screen
  if the OLED "anti-image-retention" overlay eats input. `svc power stayon usb` keeps it awake.
- Frame cost is measured from `dumpsys gfxinfo <pkg> framestats` (SyncQueued - HandleInputStart);
  the emulator's total frame time is dominated by its software GPU and is not meaningful.

## Secrets (untracked, back them up)

`secrets.properties` at the root: `screenscraper.devid/devpassword`, `steamgriddb.apikey`
(compiled in as the default key), `release.storeFile/storePassword/keyAlias/keyPassword`.
`vela-release.keystore` signs releases; losing it breaks updates for every installed copy.

## Releasing

Bump `versionCode` and `versionName` in `app/build.gradle.kts`, then
`./gradlew :app:assembleRelease` and
`gh release create vX.Y.Z vela-X.Y.Z.apk --title "Vela X.Y.Z" --notes "..."`
(`gh` is at `C:/Program Files/GitHub CLI/gh.exe`). Obtainium follows the repository URL.

## Reporting

The owner works in Spanish and expects short HECHO / SIGUIENTE / DECISIONES reports, real
commits, screenshots as proof, and as few questions as possible.
