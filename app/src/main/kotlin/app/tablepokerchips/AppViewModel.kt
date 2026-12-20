package app.tablepokerchips

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.tablepokerchips.data.GameStore
import app.tablepokerchips.data.SavedGame
import app.tablepokerchips.engine.Action
import app.tablepokerchips.engine.Engine
import app.tablepokerchips.engine.GameConfig
import app.tablepokerchips.export.ResultsExport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class Screen { HOME, SETUP, TABLE, RESULTS, ABOUT }

data class UiState(
    val screen: Screen = Screen.HOME,
    /** Saved games, most recently played first; never more than [AppViewModel.MAX_SAVED_GAMES]. */
    val games: List<SavedGame> = emptyList(),
    val currentId: String? = null,
) {
    val current: SavedGame? get() = games.firstOrNull { it.id == currentId }
}

class AppViewModel(
    app: Application,
) : AndroidViewModel(app) {
    private val store = GameStore(File(app.filesDir, "games"))
    private val cacheDir = app.cacheDir

    private val state = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = state.asStateFlow()

    init {
        viewModelScope.launch {
            val loaded =
                withContext(diskDispatcher) {
                    // Pictures from an earlier run have been shared long since.
                    ResultsExport.deleteImages(cacheDir)
                    store.loadAll()
                }
            // A game started while the saved ones were loading is kept, and counts towards the limit.
            var dropped = emptyList<SavedGame>()
            state.update { ui ->
                val all = (ui.games + loaded.filter { saved -> ui.games.none { it.id == saved.id } }).sortedByDescending { it.updatedAt }
                dropped = all.drop(MAX_SAVED_GAMES)
                ui.copy(games = all.take(MAX_SAVED_GAMES))
            }
            dropped.forEach { remove(it.id) }
        }
    }

    fun show(screen: Screen) {
        leaveTable()
        state.update { it.copy(screen = screen) }
    }

    fun open(
        id: String,
        screen: Screen,
    ) {
        leaveTable()
        state.update { it.copy(currentId = id, screen = screen) }
    }

    /** Starts a game and opens the table; the oldest saved game makes room when there are too many. */
    fun newGame(
        config: GameConfig,
        names: List<String>,
    ) {
        leaveTable()
        val now = System.currentTimeMillis()
        val game =
            SavedGame(id = UUID.randomUUID().toString(), createdAt = now, updatedAt = now, state = Engine.newGame(config, names))
                .play(Action.StartHand())
        val games = listOf(game) + state.value.games
        games.drop(MAX_SAVED_GAMES).forEach { remove(it.id) }
        state.update { it.copy(games = games.take(MAX_SAVED_GAMES), currentId = game.id, screen = Screen.TABLE) }
        write(game)
    }

    fun delete(id: String) {
        state.update { ui -> ui.copy(games = ui.games.filterNot { it.id == id }, currentId = ui.currentId.takeUnless { it == id }) }
        remove(id)
    }

    /** Moves the rules refuse are dropped. */
    fun act(action: Action) {
        val game = state.value.current ?: return
        val next =
            try {
                game.play(action)
            } catch (refused: IllegalArgumentException) {
                Log.w(TAG, "Refused $action", refused)
                return
            }
        commit(next)
    }

    fun undo() {
        state.value.current
            ?.undone()
            ?.let(::commit)
    }

    fun undoHand() {
        state.value.current
            ?.handUndone()
            ?.let(::commit)
    }

    fun endGame() {
        val game = state.value.current ?: return
        commit(game.ended())
        state.update { it.copy(screen = Screen.RESULTS) }
    }

    /** Opens the table of [id], carrying on a game that was ended. */
    fun resume(id: String) {
        open(id, Screen.TABLE)
        val game = state.value.current ?: return
        val resumed = game.resumed()
        if (resumed !== game) commit(resumed)
    }

    /** Time at the table is kept in memory; it reaches the disk with the next action, or when the table or the app is left. */
    fun tick(millis: Long) {
        val game = state.value.current ?: return
        replace(game.copy(playMillis = game.playMillis + millis))
    }

    fun flush() {
        state.value.current?.let(::write)
    }

    private fun leaveTable() {
        if (state.value.screen == Screen.TABLE) flush()
    }

    private fun commit(game: SavedGame) {
        val updated = game.copy(updatedAt = System.currentTimeMillis())
        replace(updated)
        write(updated)
    }

    private fun replace(game: SavedGame) =
        state.update { ui -> ui.copy(games = ui.games.map { if (it.id == game.id) game else it }.sortedByDescending { it.updatedAt }) }

    // A failed write must not end the game: the state stays in memory and the next action tries again.
    private fun write(game: SavedGame) {
        disk.launch {
            runCatching { store.save(game) }.onFailure { Log.w(TAG, "Saving game ${game.id} failed", it) }
        }
    }

    private fun remove(id: String) {
        disk.launch {
            runCatching {
                store.delete(id)
                ResultsExport.deleteImages(cacheDir, id)
            }.onFailure { Log.w(TAG, "Deleting game $id failed", it) }
        }
    }

    companion object {
        const val MAX_SAVED_GAMES = 5
        private const val TAG = "AppViewModel"

        // One file operation at a time, in the order asked for. The scope outlives the view model,
        // so that a save asked for as the app closes is not cancelled along with it.
        private val diskDispatcher = Dispatchers.IO.limitedParallelism(1)
        private val disk = CoroutineScope(SupervisorJob() + diskDispatcher)
    }
}
