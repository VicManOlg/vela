package io.vela.core.model

import kotlinx.serialization.Serializable

/**
 * Serializable theme description. The UI layer maps this to Compose values; nothing visual is
 * hardcoded in screens. Ships as JSON (`themes/<name>.json`) and can be overridden by user files.
 * Colours are ARGB hex strings like `#FF0E1424` to keep the JSON readable.
 */
@Serializable
data class ThemeSpec(
    val id: String,
    val name: String,
    val author: String = "",
    val colors: ThemeColors = ThemeColors(),
    val typography: ThemeTypography = ThemeTypography(),
    val shapes: ThemeShapes = ThemeShapes(),
    val layout: ThemeLayout = ThemeLayout(),
    val motion: ThemeMotion = ThemeMotion(),
    val background: ThemeBackground = ThemeBackground(),
    val effects: ThemeEffects = ThemeEffects(),
    val platformIcons: ThemePlatformIcons = ThemePlatformIcons(),
    /** One line under the name in the picker: what this theme is about. */
    val description: String = "",
    /**
     * Palettes the theme offers, like ES-DE colour schemes; the first is the one it ships with.
     * A scheme swaps colours (and, when it says so, the background scene, effects and icon set)
     * while the structure, type and shapes stay the theme's. Empty: the theme is its own palette.
     */
    val schemes: List<ThemeScheme> = emptyList(),
)

@Serializable
data class ThemeScheme(
    val id: String,
    val name: String,
    val colors: ThemeColors,
    val background: ThemeBackground? = null,
    val effects: ThemeEffects? = null,
    val platformIcons: ThemePlatformIcons? = null,
)

/** The theme wearing one of its schemes; an unknown or null id keeps the theme as shipped. */
fun ThemeSpec.withScheme(id: String?): ThemeSpec {
    val s = schemes.firstOrNull { it.id == id } ?: return this
    return copy(
        colors = s.colors,
        background = s.background ?: background,
        effects = s.effects ?: effects,
        platformIcons = s.platformIcons ?: platformIcons,
    )
}

@Serializable
data class ThemeColors(
    val background: String = "#FF07090F",
    val surface: String = "#FF10141F",
    val surfaceElevated: String = "#FF1A2030",
    val accent: String = "#FF7FD7FF",
    val accentSecondary: String = "#FF3D7BFF",
    val onBackground: String = "#FFF2F5FA",
    val onSurface: String = "#FFE6EAF2",
    val muted: String = "#FF8A94A8",
    val focusRing: String = "#FFFFFFFF",
    val danger: String = "#FFFF5C6C",
    val success: String = "#FF5CE0A8",
    /** Scrim drawn over the dynamic background so text stays readable. */
    val scrim: String = "#99050710",
    /** Halo under the focused item; null follows the accent (or the artwork, with dynamicAccent). */
    val focusGlow: String? = null,
)

@Serializable
data class ThemeTypography(
    /** Font family key resolved by the UI (`outfit`, `manrope`, `system`). */
    val displayFamily: String = "outfit",
    val bodyFamily: String = "manrope",
    val displaySize: Float = 42f,
    val titleSize: Float = 24f,
    val headlineSize: Float = 18f,
    val bodySize: Float = 15f,
    val labelSize: Float = 12f,
    val letterSpacingDisplay: Float = -0.02f,
    /** Metadata lines ("SNES · 1995") in spaced capitals with dots, instead of plain words. */
    val allCapsLabels: Boolean = false,
)

@Serializable
data class ThemeShapes(
    val cardRadius: Float = 14f,
    val tileRadius: Float = 18f,
    val chipRadius: Float = 999f,
    val focusBorderWidth: Float = 3f,
    /** Menus and glass panels; null = tileRadius + 4. */
    val panelRadius: Float? = null,
    /** Buttons and the search field; null = chipRadius (pills). */
    val buttonRadius: Float? = null,
    /** Metadata tags ("1995", "RPG"); null = chipRadius. */
    val tagRadius: Float? = null,
    /** Space between an item and its focus ring; 0 draws the ring on the item's edge. */
    val focusRingGap: Float = 0f,
)

@Serializable
data class ThemeLayout(
    /** Portrait box-art card width in dp at 1x. */
    val cardWidth: Float = 150f,
    /** Width/height of portrait box art. */
    val boxArtAspect: Float = 0.72f,
    val heroAspect: Float = 1.78f,
    val railSpacing: Float = 12f,
    val sectionSpacing: Float = 28f,
    val screenPadding: Float = 40f,
    val gridColumns: Int = 6,
    val showButtonHints: Boolean = true,
    val showClock: Boolean = true,
    val showBattery: Boolean = true,
    /** Home arrangement the theme suggests: `rails`, `spotlight`, `tiles`, `strip`, `dashboard`, `carousel`. Users can override in Settings. */
    val homeLayout: String? = null,
    /** Library systems view the theme suggests: `stage`, `showcase`, `grid`, `wheel`, `mosaic`, `columns`. */
    val libraryLayout: String? = null,
    /** Game list view the theme suggests: `grid`, `compact`, `list`, `showcase`, `hero`, `wall`, `details`. */
    val libraryView: String? = null,
    /** False hides the tab bar on Home (a slim status row replaces it); other tabs keep it. */
    val showTabs: Boolean = true,
    /** When game cards print their title over the art: `focused`, `always` or `never`. */
    val cardLabels: String = "focused",
)

@Serializable
data class ThemeMotion(
    val focusScale: Float = 1.08f,
    val focusDurationMs: Int = 180,
    val transitionDurationMs: Int = 320,
    val backgroundCrossfadeMs: Int = 600,
    val parallax: Boolean = true,
    val reduceMotion: Boolean = false,
)

@Serializable
data class ThemeBackground(
    /** `artwork` (focused game, blurred), `hero` (focused game, sharp with slow drift), `platform` (colour gradient), `static`. */
    val mode: String = "artwork",
    val blurRadius: Float = 40f,
    val dim: Float = 0.55f,
    val saturation: Float = 1.1f,
    val staticColor: String? = null,
)

/**
 * System icons drawn on platform tiles. They are downloaded once per set from the RetroArch assets
 * repository (CC BY 4.0, https://github.com/libretro/retroarch-assets) using the platform's
 * `iconName`/`libretroName`, and kept under `files/platform-icons/<set>/`.
 */
@Serializable
data class ThemePlatformIcons(
    /** `systematic` (console illustrations), `flatui` (flat colour), `monochrome` (white glyphs) or `none`. */
    val set: String = "systematic",
    /** Tint the icon with the theme's onBackground colour; meant for `monochrome`. */
    val tint: Boolean = false,
    val alpha: Float = 1f,
    /** Download URL; `{set}` and `{name}` are replaced, URL-encoded. */
    val urlTemplate: String = "https://raw.githubusercontent.com/libretro/retroarch-assets/master/xmb/{set}/png/{name}.png",
)

@Serializable
data class ThemeEffects(
    val glassPanels: Boolean = true,
    val panelAlpha: Float = 0.62f,
    val cardShadow: Boolean = true,
    val focusGlow: Boolean = true,
    val videoPreviews: Boolean = true,
    val videoPreviewDelayMs: Int = 1200,
    /** Glows, rings and progress bars follow the focused game's artwork colour instead of the accent. */
    val dynamicAccent: Boolean = true,
    /**
     * The focused game's colour washes the background and tints the focus halo and shadow; the
     * focus ring keeps the theme colour so it reads on any cover.
     */
    val artworkTint: Boolean = false,
)
