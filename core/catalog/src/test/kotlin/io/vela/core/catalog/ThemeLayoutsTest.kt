package io.vela.core.catalog

import com.google.common.truth.Truth.assertThat
import io.vela.core.model.HomeLayout
import io.vela.core.model.LibraryLayout
import io.vela.core.model.LibraryView
import io.vela.core.model.withScheme
import org.junit.Test

/** Every bundled theme decodes, and the structure keys it names exist in the app. */
class ThemeLayoutsTest {

    private val themes = ThemeCatalog().themes

    @Test
    fun `nine structural themes with unique ids, names and a description each`() {
        assertThat(themes).hasSize(9)
        assertThat(themes.map { it.id }.toSet()).hasSize(9)
        assertThat(themes.map { it.name }.toSet()).hasSize(9)
        themes.forEach { assertThat(it.description).isNotEmpty() }
    }

    @Test
    fun `every theme carries the family tokens`() {
        themes.forEach { t ->
            assertThat(t.shapes.focusRingGap).isGreaterThan(0f)
            assertThat(t.shapes.panelRadius).isNotNull()
            assertThat(t.shapes.buttonRadius).isNotNull()
            assertThat(t.shapes.tagRadius).isNotNull()
            assertThat(t.typography.bodyFamily).isEqualTo("atkinson")
        }
    }

    @Test
    fun `schemes have unique ids and the first one is the theme itself`() {
        themes.filter { it.schemes.isNotEmpty() }.forEach { t ->
            assertThat(t.schemes.map { it.id }.toSet()).hasSize(t.schemes.size)
            assertThat(t.schemes.first().colors).isEqualTo(t.colors)
            assertThat(t.withScheme(null)).isEqualTo(t)
            assertThat(t.withScheme("nope")).isEqualTo(t)
            assertThat(t.withScheme(t.schemes.last().id).colors).isEqualTo(t.schemes.last().colors)
        }
        assertThat(themes.first { it.id == "vela-night" }.schemes.map { it.id }).containsExactly("night", "day", "ember", "mono").inOrder()
    }

    @Test
    fun `themes folded into schemes still resolve from old settings`() {
        val catalog = ThemeCatalog()
        val ember = catalog.resolve("vela-ember", null)
        assertThat(ember.id).isEqualTo("vela-night")
        assertThat(ember.colors.accent).isEqualTo("#FFFFB347")
        assertThat(catalog.resolve("vela-pixel", null).id).isEqualTo("vela-arcade")
        assertThat(catalog.resolve("vela-azure", null).colors.accent).isEqualTo("#FF3D8BFF")
        assertThat(catalog.byId("vela-mono").id).isEqualTo("vela-night")
        assertThat(catalog.resolve("vela-wave", "azure").colors.accent).isEqualTo("#FF3D8BFF")
    }

    @Test
    fun `layout keys named by themes map to real layouts`() {
        val homeKeys = HomeLayout.entries.filter { it != HomeLayout.THEME }.map { it.name.lowercase() }
        val libraryKeys = LibraryLayout.entries.filter { it != LibraryLayout.THEME }.map { it.name.lowercase() }
        val viewKeys = LibraryView.entries.filter { it != LibraryView.THEME }.map { it.name.lowercase() }
        themes.forEach { t ->
            t.layout.homeLayout?.let { assertThat(homeKeys).contains(it) }
            t.layout.libraryLayout?.let { assertThat(libraryKeys).contains(it) }
            t.layout.libraryView?.let { assertThat(viewKeys).contains(it) }
            assertThat(listOf("focused", "always", "never")).contains(t.layout.cardLabels)
            assertThat(listOf("artwork", "hero", "stage", "system", "platform", "static")).contains(t.background.mode)
            assertThat(listOf("systematic", "flatui", "monochrome", "none")).contains(t.platformIcons.set)
        }
    }

    @Test
    fun `every layout value is used by at least one bundled theme`() {
        // A missing key means the default (Rails, Stage, Grid), as the screens resolve it.
        val homes = themes.map { (it.layout.homeLayout ?: "rails").uppercase() }.toSet()
        val systems = themes.map { LibraryLayout.fromKey(it.layout.libraryLayout).name }.toSet()
        val views = themes.map { LibraryView.fromKey(it.layout.libraryView).name }.toSet()
        assertThat(homes).containsExactlyElementsIn(HomeLayout.entries.filter { it != HomeLayout.THEME }.map { it.name })
        assertThat(systems).containsExactlyElementsIn(LibraryLayout.entries.filter { it != LibraryLayout.THEME }.map { it.name })
        assertThat(views).containsExactlyElementsIn(LibraryView.entries.filter { it != LibraryView.THEME }.map { it.name })
    }

    @Test
    fun `fromKey is case-insensitive and falls back`() {
        assertThat(LibraryLayout.fromKey("Wheel")).isEqualTo(LibraryLayout.WHEEL)
        assertThat(LibraryLayout.fromKey(null)).isEqualTo(LibraryLayout.STAGE)
        assertThat(LibraryLayout.fromKey("theme")).isEqualTo(LibraryLayout.STAGE)
        assertThat(LibraryView.fromKey("details")).isEqualTo(LibraryView.DETAILS)
        assertThat(LibraryView.fromKey("nope")).isEqualTo(LibraryView.GRID)
    }
}
