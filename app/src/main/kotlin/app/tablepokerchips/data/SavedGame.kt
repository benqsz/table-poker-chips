package app.tablepokerchips.data

import app.tablepokerchips.engine.Action
import app.tablepokerchips.engine.Engine
import app.tablepokerchips.engine.GameState
import app.tablepokerchips.engine.Phase
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/** A game as it is kept on the device: where it stands, and the way back. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class SavedGame(
    val id: String,
    val createdAt: Long,
    val updatedAt: Long,
    val state: GameState,
    /**
     * Earlier states, oldest first: the one before every action, and before every deal the moment between
     * two hands it was dealt from. Undo takes them back off the end.
     */
    val history: List<GameState> = emptyList(),
    /** Time spent at the table, which drives blind levels that go by the clock. */
    val playMillis: Long = 0,
    val finished: Boolean = false,
    @EncodeDefault val version: Int = FORMAT,
) {
    /** The moment between two hands that the current hand was dealt from, while nobody has acted in it yet. */
    val dealtFrom: GameState?
        get() =
            history.lastOrNull()?.takeIf {
                state.phase != Phase.BETWEEN_HANDS && it.phase == Phase.BETWEEN_HANDS && it.handNumber == state.handNumber - 1
            }

    /** Where undo goes back to, passing over the moments a hand was dealt from; -1 when there is nowhere to go. */
    val undoIndex: Int
        get() = if (history.lastOrNull()?.dealable == true) history.lastIndex - 1 else history.lastIndex

    /**
     * Where undoing a whole hand goes: back to the deal of the current hand, or, when nothing has
     * happened in it yet, to the deal of the previous one. -1 when there is nowhere to go.
     */
    val undoHandIndex: Int
        get() = dealIndex(if (dealtFrom != null) state.handNumber - 1 else state.handNumber)

    val undoHandNumber: Int? get() = history.getOrNull(undoHandIndex)?.handNumber

    /**
     * Applies [action] and keeps the state before it. A hand that ends deals the next one straight away,
     * so one undo takes back both. Someone buying in before anybody has acted in a hand is dealt into it:
     * the hand is dealt again. Throws [IllegalArgumentException] when the rules refuse [action].
     */
    fun play(action: Action): SavedGame {
        val from = dealtFrom
        val redeal = from != null && (action is Action.BuyIn || action is Action.AddPlayer)
        val after = Engine.apply(if (redeal) from else state, action)
        val next = if (after.dealable) Engine.apply(after, Action.StartHand(playMillis)) else after
        val kept = history + state + listOfNotNull(after.takeIf { next !== it })
        return copy(state = next, history = trimmed(kept))
    }

    fun undone(): SavedGame? = goBack(undoIndex)

    fun handUndone(): SavedGame? = goBack(undoHandIndex)

    /** Ends the game. A hand nobody has acted in is taken back, so that the results miss no blinds. */
    fun ended(): SavedGame = dealtFrom?.let { copy(state = it, history = history.dropLast(1), finished = true) } ?: copy(finished = true)

    /** Carries on an ended game, dealing the hand that ending it took back. */
    fun resumed(): SavedGame {
        val open = if (finished) copy(finished = false) else this
        return if (state.dealable) open.play(Action.StartHand(playMillis)) else open
    }

    private fun goBack(index: Int): SavedGame? = if (index < 0) null else copy(state = history[index], history = history.take(index))

    /** The latest deal of [hand]: a state of that hand straight after the moment it was dealt from. */
    private fun dealIndex(hand: Int): Int =
        (history.lastIndex downTo 1).firstOrNull { index ->
            val before = history[index - 1]
            history[index].handNumber == hand &&
                history[index].phase != Phase.BETWEEN_HANDS &&
                before.phase == Phase.BETWEEN_HANDS &&
                before.handNumber == hand - 1
        } ?: -1

    /** Between two hands with players to deal to: never left like that, as the next hand is dealt at once. */
    private val GameState.dealable: Boolean get() = phase == Phase.BETWEEN_HANDS && playersWithChips >= 2

    /** Drops the oldest states, cutting between two hands so that no hand is kept in part. */
    private fun trimmed(states: List<GameState>): List<GameState> {
        if (states.size <= MAX_HISTORY) return states
        val cut = (states.size - MAX_HISTORY until states.size).firstOrNull { states[it].phase == Phase.BETWEEN_HANDS }
        return if (cut != null) states.drop(cut) else states.takeLast(MAX_HISTORY)
    }

    companion object {
        /** Raised when a change to the saved state needs older files read differently. */
        const val FORMAT = 1

        /** States kept for undo. A hand rarely takes more than thirty, so this reaches several hands back. */
        const val MAX_HISTORY = 200
    }
}
