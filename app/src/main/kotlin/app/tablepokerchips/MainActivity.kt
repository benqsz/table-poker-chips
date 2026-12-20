package app.tablepokerchips

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tablepokerchips.ui.AboutScreen
import app.tablepokerchips.ui.HomeScreen
import app.tablepokerchips.ui.ResultsScreen
import app.tablepokerchips.ui.SetupScreen
import app.tablepokerchips.ui.table.TableActions
import app.tablepokerchips.ui.table.TableScreen
import app.tablepokerchips.ui.theme.PokerTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Always dark, so the system bars need light icons.
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent {
            val ui by vm.ui.collectAsStateWithLifecycle()

            PokerTheme {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    Box(Modifier.safeDrawingPadding()) {
                        App(ui)
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        vm.flush()
    }

    @Composable
    private fun App(ui: UiState) {
        val game = ui.current
        val home = { vm.show(Screen.HOME) }
        when {
            ui.screen == Screen.SETUP -> {
                BackHandler(onBack = home)
                SetupScreen(
                    savedGames = ui.games.size,
                    maxSavedGames = AppViewModel.MAX_SAVED_GAMES,
                    onStart = vm::newGame,
                    onBack = home,
                )
            }

            ui.screen == Screen.TABLE && game != null -> {
                BackHandler(onBack = home)
                val actions =
                    remember {
                        TableActions(
                            act = vm::act,
                            undo = vm::undo,
                            undoHand = vm::undoHand,
                            tick = vm::tick,
                            showResults = { vm.show(Screen.RESULTS) },
                            endGame = vm::endGame,
                            exit = home,
                        )
                    }
                TableScreen(game = game, actions = actions)
            }

            ui.screen == Screen.ABOUT -> {
                BackHandler(onBack = home)
                AboutScreen(onBack = home)
            }

            ui.screen == Screen.RESULTS && game != null -> {
                BackHandler(onBack = home)
                ResultsScreen(game = game, onBack = home, onResume = { vm.resume(game.id) })
            }

            // Also where a screen that needs a game lands when there is none, as after deleting it.
            else -> {
                HomeScreen(
                    games = ui.games,
                    onNewGame = { vm.show(Screen.SETUP) },
                    onResume = { vm.resume(it.id) },
                    onResults = { vm.open(it.id, Screen.RESULTS) },
                    onDelete = { vm.delete(it.id) },
                    onAbout = { vm.show(Screen.ABOUT) },
                )
            }
        }
    }
}
