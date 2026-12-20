package app.tablepokerchips.ui.table

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import app.tablepokerchips.engine.Action
import app.tablepokerchips.engine.Engine
import app.tablepokerchips.engine.GameState
import app.tablepokerchips.ui.components.MAX_NAME_LENGTH
import app.tablepokerchips.ui.components.NumberField
import app.tablepokerchips.ui.components.defaultName
import app.tablepokerchips.ui.components.takeGraphemes

private const val NEW_PLAYER = -1

/** Chips for a player who has lost all of theirs, or a new player sitting down. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuyInDialog(
    state: GameState,
    onBuyIn: (Action) -> Unit,
    onDismiss: () -> Unit,
) {
    val busted = state.players.filter { it.busted }
    val roomForNew = state.players.size < Engine.MAX_PLAYERS
    var seat by rememberSaveable { mutableIntStateOf(busted.firstOrNull()?.id ?: NEW_PLAYER) }
    var name by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf(state.config.startingChips.toString()) }
    val amount = text.toLongOrNull() ?: 0
    val newName = defaultName(state.players.size)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buy in") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    busted.forEach { player ->
                        FilterChip(selected = seat == player.id, onClick = { seat = player.id }, label = { Text(player.name) })
                    }
                    if (roomForNew) {
                        FilterChip(selected = seat == NEW_PLAYER, onClick = { seat = NEW_PLAYER }, label = { Text("New player") })
                    }
                }
                if (seat == NEW_PLAYER) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.takeGraphemes(MAX_NAME_LENGTH) },
                        placeholder = { Text(newName) },
                        singleLine = true,
                    )
                }
                NumberField(value = text, onValueChange = { text = it }, label = "Chips", isError = amount < 1)
            }
        },
        confirmButton = {
            TextButton(
                enabled = amount >= 1 && (seat != NEW_PLAYER || roomForNew),
                onClick = {
                    val action =
                        if (seat ==
                            NEW_PLAYER
                        ) {
                            Action.AddPlayer(name.trim().ifEmpty { newName }, amount)
                        } else {
                            Action.BuyIn(seat, amount)
                        }
                    onBuyIn(action)
                    onDismiss()
                },
            ) { Text("Buy in") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
