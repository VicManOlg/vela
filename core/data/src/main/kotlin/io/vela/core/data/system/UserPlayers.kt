package io.vela.core.data.system

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import io.vela.core.catalog.PlayerCatalog
import io.vela.core.common.DispatcherProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The user's own `players.json` (same schema as the bundled catalog), kept in the app's files
 * directory. It is merged into [PlayerCatalog] when the app starts, so an import asks for a
 * restart instead of pretending to apply at once.
 */
@Singleton
class UserPlayers @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: DispatcherProvider,
) {
    private val file: File get() = fileIn(context)

    private val _present = MutableStateFlow(file.exists())
    /** Whether a custom players.json is installed (applied after the next start). */
    val present: StateFlow<Boolean> = _present.asStateFlow()

    /** Copies [uri] in after checking it parses; returns how many players it defines. */
    suspend fun import(uri: Uri): Result<Int> = withContext(dispatchers.io) {
        runCatching {
            val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Could not read the file")
            val count = PlayerCatalog(json).players.size - PlayerCatalog().players.size
            file.parentFile?.mkdirs()
            file.writeText(json)
            _present.value = true
            count.coerceAtLeast(0)
        }.onFailure { Timber.w(it, "players.json import rejected") }
    }

    fun remove() {
        file.delete()
        _present.value = false
    }

    companion object {
        private const val NAME = "players.json"

        fun fileIn(context: Context): File = File(context.filesDir, NAME)

        /** The stored JSON, or null when there is none or it no longer parses (then the catalog is built in only). */
        fun read(context: Context): String? {
            val f = fileIn(context)
            if (!f.exists()) return null
            return runCatching { f.readText().also { PlayerCatalog(it) } }
                .onFailure { Timber.w(it, "Ignoring unreadable players.json") }
                .getOrNull()
        }
    }
}
