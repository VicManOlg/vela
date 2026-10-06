package io.vela.core.data

import android.net.Uri
import com.google.common.truth.Truth.assertThat
import io.vela.core.catalog.PlayerCatalog
import io.vela.core.common.DispatcherProvider
import io.vela.core.data.system.UserPlayers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

@RunWith(RobolectricTestRunner::class)
class UserPlayersTest {

    private val context = RuntimeEnvironment.getApplication()
    private val dispatchers = object : DispatcherProvider {
        override val io = Dispatchers.Unconfined
        override val default = Dispatchers.Unconfined
        override val main = Dispatchers.Unconfined
    }

    private val custom = """
        [{"id": "my-emu", "name": "My Emu", "packages": ["com.example.emu"], "platforms": ["snes"]}]
    """.trimIndent()

    private fun fileWith(text: String): Uri = File(context.cacheDir, "pick.json").apply { writeText(text) }.let(Uri::fromFile)

    @Test
    fun `nothing stored means the built-in catalog alone`() {
        UserPlayers.fileIn(context).delete()
        assertThat(UserPlayers.read(context)).isNull()
    }

    @Test
    fun `import keeps a parsable file, reports the new players and the catalog merges it`() = runTest {
        val players = UserPlayers(context, dispatchers)

        val result = players.import(fileWith(custom))

        assertThat(result.getOrThrow()).isEqualTo(1)
        assertThat(players.present.value).isTrue()
        val merged = PlayerCatalog(UserPlayers.read(context))
        assertThat(merged.players.map { it.name }).contains("My Emu")
        assertThat(merged.players.size).isEqualTo(PlayerCatalog().players.size + 1)

        players.remove()
        assertThat(players.present.value).isFalse()
        assertThat(UserPlayers.read(context)).isNull()
    }

    @Test
    fun `an invalid file is rejected and nothing is stored`() = runTest {
        val players = UserPlayers(context, dispatchers)

        val result = players.import(fileWith("{ not json"))

        assertThat(result.isFailure).isTrue()
        assertThat(players.present.value).isFalse()
        assertThat(UserPlayers.fileIn(context).exists()).isFalse()
    }

    @Test
    fun `a stored file that no longer parses is ignored instead of crashing the start`() {
        UserPlayers.fileIn(context).writeText("[{")
        assertThat(UserPlayers.read(context)).isNull()
        UserPlayers.fileIn(context).delete()
    }
}
