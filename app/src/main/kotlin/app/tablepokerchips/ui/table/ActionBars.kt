package app.tablepokerchips.ui.table

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tablepokerchips.engine.Action
import app.tablepokerchips.engine.GameState
import app.tablepokerchips.engine.LegalActions
import app.tablepokerchips.ui.components.HoldButton
import app.tablepokerchips.ui.components.RoundHoldButton
import app.tablepokerchips.ui.components.RoundTapButton
import app.tablepokerchips.ui.components.chips
import app.tablepokerchips.ui.theme.LocalTableColors

@Composable
fun ActionBar(
    state: GameState,
    legal: LegalActions,
    onAction: (Action) -> Unit,
    onRaise: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val table = LocalTableColors.current
    Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = modifier.fillMaxWidth()) {
        RoundHoldButton(
            label = "FOLD",
            color = table.fold,
            contentColor = table.onFold,
            onConfirm = { onAction(Action.Fold) },
        )
        if (legal.canCheck) {
            RoundHoldButton(
                label = "CHECK",
                color = table.check,
                contentColor = table.onCheck,
                onConfirm = { onAction(Action.Check) },
            )
        } else {
            RoundHoldButton(
                label = if (legal.callIsAllIn) "ALL-IN" else "CALL",
                detail = legal.toCall.chips(),
                color = table.call,
                contentColor = table.onCall,
                onConfirm = { onAction(Action.Call) },
            )
        }
        RoundTapButton(
            label = if (state.currentBet == 0L) "BET" else "RAISE",
            color = table.raise,
            contentColor = table.onRaise,
            enabled = legal.canRaise,
            onClick = onRaise,
        )
    }
}

/** Picking who wins the pot being decided: one player, or several to split it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShowdownBar(
    state: GameState,
    chosen: SnapshotStateList<Int>,
    onAward: (List<Int>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val table = LocalTableColors.current
    val pot = state.pots.first()
    val name =
        when {
            state.results.isEmpty() && state.pots.size == 1 -> "Pot"
            state.results.isEmpty() -> "Main pot"
            else -> "Side pot"
        }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("$name ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(pot.amount.chips(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = table.raise)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pot.eligible.forEach { seat ->
                FilterChip(
                    selected = seat in chosen,
                    onClick = { chosen.toggle(seat) },
                    label = { Text(state.players[seat].name, fontSize = 16.sp, modifier = Modifier.padding(vertical = 8.dp)) },
                )
            }
        }
        HoldButton(
            label =
                when (chosen.size) {
                    0 -> "WINNER?"
                    1 -> "${state.players[chosen.first()].name.uppercase()} WINS"
                    else -> "SPLIT ${chosen.size} WAYS"
                },
            color = table.raise,
            contentColor = table.onRaise,
            enabled = chosen.isNotEmpty(),
            onConfirm = { onAward(chosen.toList()) },
            modifier = Modifier.fillMaxWidth().height(64.dp),
        )
    }
}

/** Picks a seat as a winner of the pot being decided, or takes it back. */
fun SnapshotStateList<Int>.toggle(seat: Int) {
    if (seat in this) remove(seat) else add(seat)
}

@Composable
fun GameOverBar(
    onResults: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(onClick = onResults, modifier = modifier.fillMaxWidth().height(56.dp)) {
        Text("Results", fontWeight = FontWeight.Bold, fontSize = 17.sp)
    }
}
