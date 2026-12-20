package app.tablepokerchips.ui.table

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.tablepokerchips.data.SavedGame
import app.tablepokerchips.engine.Action
import app.tablepokerchips.engine.BlindMode
import app.tablepokerchips.engine.Engine
import app.tablepokerchips.engine.Phase
import app.tablepokerchips.engine.Street
import app.tablepokerchips.ui.components.ConfirmDialog
import app.tablepokerchips.ui.components.MenuButton
import app.tablepokerchips.ui.components.stateListSaver
import kotlinx.coroutines.delay

class TableActions(
    val act: (Action) -> Unit,
    val undo: () -> Unit,
    val undoHand: () -> Unit,
    val tick: (Long) -> Unit,
    val showResults: () -> Unit,
    val endGame: () -> Unit,
    val exit: () -> Unit,
)

private enum class TableDialog { BUY_IN, UNDO_HAND, END_GAME }

@Composable
fun TableScreen(
    game: SavedGame,
    actions: TableActions,
) {
    val state = game.state
    var dialog by rememberSaveable { mutableStateOf<TableDialog?>(null) }
    var raising by rememberSaveable { mutableStateOf(false) }
    // Winners picked for the pot being decided; empty again for every pot.
    val chosen = rememberSaveable(state.handNumber, state.phase, state.pots.size, saver = stateListSaver()) { mutableStateListOf<Int>() }
    val legal = Engine.legalActions(state)

    KeepScreenOn()
    // Time counts towards the blinds only while a hand is being played.
    if (state.config.blindMode == BlindMode.MINUTES && state.phase != Phase.BETWEEN_HANDS) PlayClock(actions.tick)

    Column(Modifier.fillMaxSize()) {
        TopBar(game = game, actions = actions, onDialog = { dialog = it })

        val eligible =
            if (state.phase == Phase.SHOWDOWN) {
                state.pots
                    .firstOrNull()
                    ?.eligible
                    .orEmpty()
            } else {
                emptyList()
            }
        PokerTableLayout(
            seats = state.players.size,
            seatSize = seatSize(state.players.size),
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            center = { TableCenter(state) },
            bet = { seat ->
                val player = state.players[seat]
                if (state.phase == Phase.BETTING && player.streetBet > 0) BetChip(player.streetBet)
            },
            seat = { seat ->
                SeatCard(
                    state = state,
                    player = state.players[seat],
                    chosen = seat in chosen,
                    selectable = seat in eligible,
                    onClick = { chosen.toggle(seat) },
                )
            },
        )

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                when {
                    legal != null -> {
                        ActionBar(state = state, legal = legal, onAction = actions.act, onRaise = { raising = true })
                    }

                    state.phase == Phase.SHOWDOWN -> {
                        ShowdownBar(
                            state = state,
                            chosen = chosen,
                            onAward = { actions.act(Action.AwardPot(it)) },
                        )
                    }

                    else -> {
                        GameOverBar(onResults = actions.showResults)
                    }
                }
            }
        }
    }

    if (raising && legal != null && legal.canRaise) {
        RaiseSheet(
            state = state,
            legal = legal,
            onConfirm = {
                raising = false
                actions.act(Action.BetTo(it))
            },
            onDismiss = { raising = false },
        )
    }

    when (dialog) {
        TableDialog.BUY_IN -> {
            BuyInDialog(state = state, onBuyIn = actions.act, onDismiss = { dialog = null })
        }

        TableDialog.UNDO_HAND -> {
            ConfirmDialog(
                title = "Undo hand?",
                text = "Back to the deal of hand #${game.undoHandNumber ?: 1}.",
                confirmLabel = "Undo hand",
                onConfirm = actions.undoHand,
                onDismiss = { dialog = null },
            )
        }

        TableDialog.END_GAME -> {
            ConfirmDialog(
                title = "End game?",
                text = "It stays saved and can be resumed.",
                confirmLabel = "End game",
                onConfirm = actions.endGame,
                onDismiss = { dialog = null },
            )
        }

        null -> {}
    }
}

private fun seatSize(players: Int): DpSize =
    when {
        players <= 6 -> DpSize(108.dp, 80.dp)
        players <= 8 -> DpSize(100.dp, 76.dp)
        else -> DpSize(92.dp, 72.dp)
    }

/** The phone lies on the table for the whole game, so the screen stays on. */
@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

/** Counts the seconds the table is on screen, for blinds that go up by the clock. */
@Composable
private fun PlayClock(onTick: (Long) -> Unit) {
    val owner = LocalLifecycleOwner.current
    val tick by rememberUpdatedState(onTick)
    LaunchedEffect(owner) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(1000)
                tick(1000)
            }
        }
    }
}

@Composable
private fun TopBar(
    game: SavedGame,
    actions: TableActions,
    onDialog: (TableDialog) -> Unit,
) {
    val state = game.state
    var menuOpen by remember { mutableStateOf(false) }
    val title =
        when (state.phase) {
            Phase.BETWEEN_HANDS -> "Game over"
            Phase.BETTING -> state.street.label()
            Phase.SHOWDOWN -> "Showdown"
        }

    Box(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 10.dp)) {
        Text(title, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.align(Alignment.Center))
        Box(Modifier.align(Alignment.CenterEnd)) {
            MenuButton(onClick = { menuOpen = true })
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                val closing: (() -> Unit) -> () -> Unit = { action ->
                    {
                        menuOpen = false
                        action()
                    }
                }
                MenuItem("Undo", closing(actions.undo), enabled = game.history.isNotEmpty())
                MenuItem("Undo hand", closing { onDialog(TableDialog.UNDO_HAND) }, enabled = game.undoHandIndex >= 0)
                MenuItem("Buy in", closing { onDialog(TableDialog.BUY_IN) }, enabled = Engine.canBuyIn(state))
                MenuItem("End game", closing { onDialog(TableDialog.END_GAME) })
                MenuItem("Main menu", closing(actions.exit))
            }
        }
    }
}

@Composable
private fun MenuItem(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    DropdownMenuItem(text = { Text(label) }, onClick = onClick, enabled = enabled)
}

private fun Street.label(): String =
    when (this) {
        Street.PREFLOP -> "Preflop"
        Street.FLOP -> "Flop"
        Street.TURN -> "Turn"
        Street.RIVER -> "River"
    }
