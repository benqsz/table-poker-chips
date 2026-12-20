package app.tablepokerchips.data

import android.util.Log
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Saved games as one JSON file each, in the app's private storage. */
class GameStore(
    private val dir: File,
) {
    private val json = Json { ignoreUnknownKeys = true }

    /** Only the format version of a saved game, readable whatever else has changed. */
    @Serializable
    private class Header(
        val version: Int = 0,
    )

    /**
     * Every saved game that can be read, most recently played first. Files that cannot be read are
     * removed, unless a newer version of the app wrote them; so are writes that never finished.
     */
    fun loadAll(): List<SavedGame> {
        val files = dir.listFiles().orEmpty()
        files.filter { it.extension == "tmp" }.forEach { it.delete() }
        return files
            .filter { it.extension == "json" }
            .mapNotNull(::read)
            .sortedByDescending { it.updatedAt }
    }

    private fun read(file: File): SavedGame? {
        val text =
            try {
                file.readText()
            } catch (failure: IOException) {
                Log.w(TAG, "Reading ${file.name} failed", failure)
                return null
            }
        return try {
            json.decodeFromString<SavedGame>(text)
        } catch (failure: IllegalArgumentException) {
            val version = runCatching { json.decodeFromString<Header>(text).version }.getOrDefault(0)
            if (version > SavedGame.FORMAT) {
                Log.w(TAG, "Keeping ${file.name}, saved in the newer format $version", failure)
            } else {
                Log.w(TAG, "Removing ${file.name}, which cannot be read", failure)
                file.delete()
            }
            null
        }
    }

    /** Writes a temporary file and moves it into place, so that a crash mid-write cannot damage the saved game. */
    fun save(game: SavedGame) {
        dir.mkdirs()
        val temporary = File(dir, "${game.id}.tmp")
        temporary.writeText(json.encodeToString(game))
        Files.move(
            temporary.toPath(),
            File(dir, "${game.id}.json").toPath(),
            StandardCopyOption.REPLACE_EXISTING,
            StandardCopyOption.ATOMIC_MOVE,
        )
    }

    fun delete(id: String) {
        File(dir, "$id.json").delete()
        File(dir, "$id.tmp").delete()
    }

    private companion object {
        const val TAG = "GameStore"
    }
}
