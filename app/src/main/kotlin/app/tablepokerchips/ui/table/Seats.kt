package app.tablepokerchips.ui.table

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tablepokerchips.engine.GameState
import app.tablepokerchips.engine.Move
import app.tablepokerchips.engine.Phase
import app.tablepokerchips.engine.Player
import app.tablepokerchips.engine.Street
import app.tablepokerchips.ui.components.CenteredText
import app.tablepokerchips.ui.components.chips
import app.tablepokerchips.ui.theme.LocalTableColors
import app.tablepokerchips.ui.theme.TableColors

/** The middle of the felt: the board, the pot, and between hands what happened. */
@Composable
fun TableCenter(
    state: GameState,
    modifier: Modifier = Modifier,
) {
    val table = LocalTableColors.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.phase == Phase.BETWEEN_HANDS) {
            val message = state.players.singleOrNull { it.stack > 0 }?.let { "${it.name} has all the chips" } ?: state.lastEvent.orEmpty()
            Text(message, color = table.onFelt, fontWeight = FontWeight.Bold, fontSize = 18.sp, textAlign = TextAlign.Center)
            return@Column
        }

        val dealt =
            when {
                state.phase == Phase.SHOWDOWN -> 5
                state.street == Street.PREFLOP -> 0
                state.street == Street.FLOP -> 3
                state.street == Street.TURN -> 4
                else -> 5
            }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(5) { card ->
                Box(
                    Modifier
                        .size(width = 17.dp, height = 24.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (card < dealt) table.onFelt else table.feltLine),
                )
            }
        }
        Text(
            state.potTotal.chips(),
            color = table.onFelt,
            fontSize = 30.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(table.feltLine).padding(horizontal = 22.dp, vertical = 2.dp),
        )
        // Until the first move of a hand, who won the previous one.
        if (state.street == Street.PREFLOP && state.streetJustStarted && state.handNumber > 1) {
            state.lastEvent?.let {
                Text(it, color = table.onFelt.copy(alpha = 0.8f), fontSize = 13.sp, textAlign = TextAlign.Center, maxLines = 2)
            }
        }
    }
}

/** Chips a player has put in during this betting round, lying in front of their seat. */
@Composable
fun BetChip(
    amount: Long,
    modifier: Modifier = Modifier,
) {
    val table = LocalTableColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .clip(RoundedCornerShape(50))
                .background(Color.Black.copy(alpha = 0.35f))
                .padding(start = 3.dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
    ) {
        Box(
            Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(table.betChip)
                .border(2.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
        )
        Text(amount.chips(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(start = 5.dp))
    }
}

private data class Badge(
    val text: String,
    val background: Color,
    val content: Color,
)

private fun badgeFor(
    state: GameState,
    player: Player,
    chosen: Boolean,
    table: TableColors,
): Badge? {
    val neutral = Badge("", table.neutralBadge, table.onNeutralBadge)
    if (state.phase == Phase.BETWEEN_HANDS) return if (player.stack == 0L) neutral.copy(text = "OUT") else null
    return when {
        chosen -> Badge("WINNER", table.highlight, Color.Black)
        !player.inHand -> neutral.copy(text = if (player.stack > 0) "NEXT HAND" else "OUT")
        player.folded -> Badge("FOLD", table.fold, table.onFold)
        player.allIn -> Badge("ALL-IN", table.raise, table.onRaise)
        else -> player.lastMove?.let { badgeFor(it, table) }
    }
}

private fun badgeFor(
    move: Move,
    table: TableColors,
): Badge =
    when (move) {
        Move.SMALL_BLIND -> Badge("SMALL BLIND", table.neutralBadge, table.onNeutralBadge)
        Move.BIG_BLIND -> Badge("BIG BLIND", table.neutralBadge, table.onNeutralBadge)
        Move.CHECK -> Badge("CHECK", table.check, table.onCheck)
        Move.CALL -> Badge("CALL", table.call, table.onCall)
        Move.BET -> Badge("BET", table.raise, table.onRaise)
        Move.RAISE -> Badge("RAISE", table.raise, table.onRaise)
        Move.ALL_IN -> Badge("ALL-IN", table.raise, table.onRaise)
        Move.FOLD -> Badge("FOLD", table.fold, table.onFold)
    }

@Composable
fun SeatCard(
    state: GameState,
    player: Player,
    chosen: Boolean,
    selectable: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val table = LocalTableColors.current
    val dimmed = if (state.phase == Phase.BETWEEN_HANDS) player.stack == 0L else !player.live
    val badge = badgeFor(state, player, chosen, table)
    val shape = RoundedCornerShape(14.dp)
    val border =
        when {
            state.toAct == player.id || chosen -> Modifier.border(3.dp, table.highlight, shape)
            selectable -> Modifier.border(2.dp, table.highlight.copy(alpha = 0.45f), shape)
            else -> Modifier
        }

    Box(modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            modifier =
                Modifier
                    .fillMaxSize()
                    .alpha(if (dimmed) 0.45f else 1f)
                    .clip(shape)
                    .background(table.seat)
                    .then(border)
                    .then(if (selectable) Modifier.clickable(onClick = onClick) else Modifier)
                    .padding(horizontal = 5.dp, vertical = 4.dp),
        ) {
            Text(
                player.name,
                color = table.onSeat.copy(alpha = 0.85f),
                style = CenteredText.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                player.stack.chips(),
                color = table.onSeat,
                style = CenteredText.copy(fontSize = 20.sp, fontWeight = FontWeight.ExtraBold),
                maxLines = 1,
                modifier = Modifier.fillMaxWidth(),
            )
            if (badge != null) {
                Text(
                    badge.text,
                    color = badge.content,
                    style = CenteredText.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(badge.background)
                            .padding(vertical = 3.dp),
                )
            }
        }
        if (state.phase != Phase.BETWEEN_HANDS && state.button == player.id) DealerButton(Modifier.align(Alignment.TopStart))
    }
}

@Composable
private fun DealerButton(modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .offset((-7).dp, (-7).dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(1.5.dp, Color.Black.copy(alpha = 0.6f), CircleShape),
    ) {
        Text("D", color = Color.Black, style = CenteredText.copy(fontSize = 12.sp, fontWeight = FontWeight.ExtraBold))
    }
}
