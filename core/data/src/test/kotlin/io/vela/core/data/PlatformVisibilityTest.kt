package io.vela.core.data

import com.google.common.truth.Truth.assertThat
import io.vela.core.catalog.PlatformCatalog
import io.vela.core.data.repository.PlatformEntry
import io.vela.core.data.repository.isVisible
import io.vela.core.model.PlatformId
import io.vela.core.model.PlatformSettings
import io.vela.core.model.PlatformVisibility
import org.junit.Test

/** The one rule Home and the Library share for which systems appear. */
class PlatformVisibilityTest {

    private val catalog = PlatformCatalog()

    private fun entry(id: String, games: Int, visibility: PlatformVisibility = PlatformVisibility.AUTO) =
        PlatformEntry(catalog[PlatformId(id)]!!, PlatformSettings(PlatformId(id), visibility = visibility), games)

    @Test
    fun `a system with games shows unless hidden`() {
        assertThat(entry("snes", 3).isVisible).isTrue()
        assertThat(entry("snes", 3, PlatformVisibility.NEVER).isVisible).isFalse()
    }

    @Test
    fun `an empty system shows only when the user asks for it always`() {
        assertThat(entry("snes", 0).isVisible).isFalse()
        assertThat(entry("snes", 0, PlatformVisibility.ALWAYS).isVisible).isTrue()
    }

    @Test
    fun `the Android apps entry is never one of the systems`() {
        assertThat(entry("android_apps", 5, PlatformVisibility.ALWAYS).isVisible).isFalse()
    }
}
