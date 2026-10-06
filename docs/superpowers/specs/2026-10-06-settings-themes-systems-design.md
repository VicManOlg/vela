# Settings, themes and systems: coherence redesign

Date: 2026-10-06. Status: approved by the owner ("dale"), decisions taken as recommended.

## Problem

Vela's Settings, themes and system configuration grew by accretion. Audited on the owner's
Odin 3 (release 0.4.4, real library) and in code:

- 14 bundled themes are three generations, not a family. Only `vela-night` carries the design
  language (fonts, focus ring gap, radii, glow, artwork tint). Day/Ember/Mono are palettes of the
  same structure. Users can mix any theme palette with any Home/Systems/Library layout, which is
  how the owner's device ended up as Arcade + Tiles + Book + Showcase + hidden tabs.
- Appearance has ~44 rows mixing theme overrides, layout choices and interface preferences.
  "Reset look to theme" skips the layout rows.
- Dead or misleading rows: Preferred access, Download videos, Add your own emulators, Button map
  rows, About. Stored fields with no UI (dead zone, repeat timings, play-time cap, scrape
  language, custom system name).
- Systems: hiding is buried in the emulator dialog; a system with 0 games can never be shown;
  Home and Library filter systems with two different predicates; no order or rename.
- Emulators: the per-game "hold to remember" never saves (`remember` is always false); no way back
  to the system default; missing emulators have no install link.
- Device bugs: duplicate "Settings" buttons on Tiles Home; focus restored off-screen after a
  game; first D-pad press after launch only seats focus; the Tiles title does not follow tab
  buttons; "A Play" hint on tab buttons.

Performance is not the issue: Settings scroll on the Odin measured 0 janky frames, p99 7 ms.

## Reference patterns (ES-DE, Daijishō, Beacon, Pegasus)

1. The theme declares what it offers (variants, colour schemes); Settings exposes only that.
2. A system's configuration lives on the system (one page), not scattered in global lists.
3. Emulator per system, override per game, same vocabulary in both places, install link when
   missing, and a way back to the default.
4. Data sources and folders are never in the same group as appearance.

## Decisions

- **Systems visibility** is per system, three states: AUTO (shown when it has games), ALWAYS,
  NEVER. NEVER replaces today's `enabled = false`.
- **Themes** shrink to a family of structural themes that all inherit Night's tokens, plus
  colour schemes declared by each theme. Day/Ember/Mono become colour schemes of Night.
  Arcade+Pixel and Azure+Wave merge. Target: 7 to 8 structural themes.
- **Changing theme resets layout picks** (Home layout, Systems view, Library view, Tab bar) to
  THEME, so a theme shows as designed. Appearance overrides are reset too (today's behaviour of
  keeping them stays only for colour swatches the user set explicitly? No: one reset, everything).

## Phases

### Phase 1: cleanup and bugs (no schema changes)

- Remove rows: Preferred access, Download videos. Fields stay in `AppSettings`.
- Replace "Add your own" with "Import players.json" through a file picker (stores
  `userPlayersJson`) and wire `PlayerCatalog` / `PlatformCatalog` to the stored JSON; if wiring
  is not feasible in this phase, remove the row and its false instructions.
- Button map: correct texts, rows informational (not focusable).
- About opens the GitHub releases page.
- Game menu "Launch with": long-press confirm saves the per-game choice; "Use system default"
  entry clears it.
- Odin bugs listed above.

### Phase 2: systems

- `platform_settings` gains `visibility` and `sortOrder`; database v5 with AutoMigration.
- `LibraryRepository.observeVisiblePlatforms()` is the one predicate; Home and Library use it.
- Settings > Systems: one list, per-system page (Show, Emulator, Core, Rename, Move up/down).
  Not-installed emulators offer Play Store / website.
- Emulators section becomes informational (state, used by N systems) or folds into Systems.

### Phase 3: settings taxonomy

Sections: Library, Systems, Metadata (credentials only for the chosen provider), Theme (picker +
theme-declared options), Layout (Home layout, Home sections, Systems view, Library view, Tab
bar), Interface (one size slider, clock, battery, hints, sounds, reduce motion), Controller,
Advanced (storage, cache clear, launcher, about). One "Reset theme" covers Theme + Layout.

### Phase 4: theme family

`ThemeSpec.colorSchemes`; Night's tokens become defaults for every bundled theme; merged themes;
picker shows theme × scheme with the tagline. `ThemeLayoutsTest` checks every enum value is used.

## Testing

Unit tests for the repository predicate, the resolver's per-game override path, migrations
(exported schema), theme layout coverage. Device check on the Odin with screenshots per phase.
