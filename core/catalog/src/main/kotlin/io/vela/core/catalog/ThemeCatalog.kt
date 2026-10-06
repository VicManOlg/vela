package io.vela.core.catalog

import io.vela.core.common.VelaJson
import io.vela.core.model.ThemeSpec
import io.vela.core.model.withScheme

/** Bundled themes (`catalog/themes/<name>.json`) plus user themes decoded from JSON strings. */
class ThemeCatalog(userThemes: List<String> = emptyList()) {

    val themes: List<ThemeSpec>

    init {
        val user = userThemes.mapNotNull { runCatching { VelaJson.decodeFromString(ThemeSpec.serializer(), it) }.getOrNull() }
        themes = (builtIn.associateBy { it.id } + user.associateBy { it.id }).values.toList()
    }

    fun byId(id: String): ThemeSpec = themes.firstOrNull { it.id == id } ?: legacy[id]?.let { (theme, _) -> byId(theme) } ?: themes.first()

    /**
     * The theme to show for a stored choice: the theme wearing [schemeId], or, for an id that
     * became a scheme of another theme in 0.5 (Day, Ember, Mono, Azure, Pixel), that theme and scheme.
     */
    fun resolve(themeId: String, schemeId: String?): ThemeSpec {
        val (theme, scheme) = legacy[themeId]?.takeIf { themes.none { t -> t.id == themeId } } ?: (themeId to schemeId)
        return byId(theme).withScheme(scheme)
    }

    val default: ThemeSpec get() = byId(DEFAULT_ID)

    companion object {
        const val DEFAULT_ID = "vela-night"
        private val BUILT_IN = listOf(
            "vela-night", "vela-joy", "vela-emerald", "vela-wave", "vela-deck", "vela-sakura", "vela-paper", "vela-arcade", "vela-book",
        )

        /** Themes that were folded into another theme's colour schemes; old settings still resolve. */
        val legacy: Map<String, Pair<String, String>> = mapOf(
            "vela-day" to ("vela-night" to "day"),
            "vela-ember" to ("vela-night" to "ember"),
            "vela-mono" to ("vela-night" to "mono"),
            "vela-azure" to ("vela-wave" to "azure"),
            "vela-pixel" to ("vela-arcade" to "pixel"),
        )

        /**
         * Parsed once per process. A catalog is rebuilt on every change to the user's themes (the
         * editor saves on each tweak), and the first one is built during startup injection.
         */
        private val builtIn: List<ThemeSpec> by lazy {
            BUILT_IN.map { CatalogResources.read("catalog/themes/$it.json", ThemeSpec.serializer()) }
        }
    }
}
