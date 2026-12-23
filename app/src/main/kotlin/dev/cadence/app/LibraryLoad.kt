package dev.cadence.app

import android.content.Context
import dev.cadence.core.Builtin
import dev.cadence.core.Catalog
import dev.cadence.core.Exercise
import dev.cadence.core.LibraryIndex

/**
 * The bundled library, read once at startup.
 *
 * 897 records and about nine megabytes of frames, so it is parsed off the main
 * thread. If the asset is missing the app falls back to the catalogue the core
 * module ships rather than starting empty.
 */
object Library {

    fun load(context: Context): List<Exercise> {
        val shipped = runCatching {
            context.assets.open("library.json").bufferedReader().use { it.readText() }
        }.getOrNull()
        val parsed = if (shipped != null) Catalog.parse(shipped) else emptyList()
        val records = if (parsed.isNotEmpty()) parsed else Catalog.bundled()
        return Builtin.merge(records)
    }

    fun index(records: List<Exercise>): LibraryIndex = LibraryIndex(records)
}
