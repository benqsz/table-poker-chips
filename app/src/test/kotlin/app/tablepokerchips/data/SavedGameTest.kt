package app.tablepokerchips.data

import app.tablepokerchips.engine.Action
import app.tablepokerchips.engine.Engine
import app.tablepokerchips.engine.GameConfig
import app.tablepokerchips.engine.Phase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SavedGameTest {
    private fun newGame(stacks: List<Long> = listOf(1000, 1000, 1000)): SavedGame {
        val start = Engine.newGame(GameConfig(1000, 5, 10), stacks.indices.map { "P$it" })
        val state =
            start.copy(
                players =
                    start.players.mapIndexed {
                        seat,
                        player,
                        ->
                        player.copy(stack = stacks[seat], boughtIn = stacks[seat])
                    },
            )
        return SavedGame(id = "test", createdAt = 0, updatedAt = 0, state = state).play(Action.StartHand())
    }

    private fun SavedGame.play(vararg actions: Action): SavedGame = actions.fold(this) { game, action -> game.play(action) }

    @Test
    fun `a hand that ends deals the next one`() {
        val game = newGame().play(Action.Fold, Action.Fold)

        assertEquals(2, game.state.handNumber)
        assertEquals(Phase.BETTING, game.state.phase)
        assertNotNull(game.dealtFrom)
    }

    @Test
    fun `one undo takes back the move that ended a hand and the deal after it`() {
        val beforeLastFold = newGame().play(Action.Fold)
        val game = beforeLastFold.play(Action.Fold)

        assertEquals(beforeLastFold.state, game.undone()?.state)
    }

    @Test
    fun `nothing to undo at the first deal`() {
        val game = newGame()

        assertNull(game.undone())
        assertNull(game.handUndone())
    }

    @Test
    fun `undo hand in the middle of a hand goes back to its deal`() {
        // Hand 1: two folds; hand 2 is dealt at once, then two calls.
        val game = newGame().play(Action.Fold, Action.Fold, Action.Call, Action.Call)

        assertEquals(2, game.undoHandNumber)
        val target = assertNotNull(game.handUndone()).state
        assertEquals(2, target.handNumber)
        assertEquals(Phase.BETTING, target.phase)
        assertEquals(15, target.potTotal)
        assertEquals(1, target.toAct)
    }

    @Test
    fun `undo hand right after a deal goes back to the deal of the previous hand`() {
        val game = newGame().play(Action.Call, Action.Fold, Action.Fold)

        assertEquals(1, game.undoHandNumber)
        assertEquals(newGame().state, game.handUndone()?.state)
    }

    @Test
    fun `ending the game takes back a hand nobody has acted in`() {
        val ended = newGame().play(Action.Fold, Action.Fold).ended()

        assertTrue(ended.finished)
        assertEquals(Phase.BETWEEN_HANDS, ended.state.phase)
        assertEquals(listOf(1000L, 995, 1005), ended.state.players.map { it.stack })
        assertEquals(0, ended.state.players.sumOf { it.net })
    }

    @Test
    fun `resuming an ended game deals the hand that was taken back`() {
        val ended = newGame().play(Action.Fold, Action.Fold).ended()
        val resumed = ended.resumed()

        assertFalse(resumed.finished)
        assertEquals(2, resumed.state.handNumber)
        assertEquals(Phase.BETTING, resumed.state.phase)
        assertEquals(ended.history.last(), resumed.undone()?.state)
    }

    @Test
    fun `ending the game in the middle of a hand goes back to the last finished one`() {
        val ended = newGame().play(Action.Fold, Action.Fold, Action.Call, Action.Call).ended()

        assertTrue(ended.finished)
        assertEquals(Phase.BETWEEN_HANDS, ended.state.phase)
        assertEquals(1, ended.state.handNumber)
        assertEquals(listOf(1000L, 995, 1005), ended.state.players.map { it.stack })
    }

    @Test
    fun `resuming in the middle of a hand deals that hand afresh`() {
        val playing = newGame().play(Action.Fold, Action.Fold, Action.Call, Action.Call)
        val resumed = playing.resumed()

        assertEquals(2, resumed.state.handNumber)
        assertTrue(resumed.state.streetJustStarted)
        assertEquals(15, resumed.state.potTotal)
        assertEquals(assertNotNull(playing.handUndone()).state, resumed.state)
    }

    @Test
    fun `resuming keeps a buy-in made during the hand that is dealt again`() {
        val busted = newGame(listOf(1000, 1000, 100)).play(Action.BetTo(100), Action.Fold, Action.Call, Action.AwardPot(listOf(0)))
        val resumed = busted.play(Action.Call, Action.BuyIn(2, 500)).resumed()

        assertEquals(2, resumed.state.handNumber)
        assertTrue(resumed.state.players[2].inHand)
        assertEquals(600, resumed.state.players[2].boughtIn)
    }

    @Test
    fun `a player busted in the last hand who buys in before anyone acts is dealt into this hand`() {
        // Seat 2 goes all-in from the big blind and loses, and hand 2 is dealt without them.
        val busted = newGame(listOf(1000, 1000, 100)).play(Action.BetTo(100), Action.Fold, Action.Call, Action.AwardPot(listOf(0)))
        assertEquals(0, busted.state.players[2].stack)
        assertFalse(busted.state.players[2].inHand)

        val bought = busted.play(Action.BuyIn(2, 500))

        assertEquals(2, bought.state.handNumber)
        assertTrue(bought.state.players[2].inHand)
        assertEquals(busted.state, bought.undone()?.state)
    }

    @Test
    fun `a buy-in after someone has acted waits for the next hand`() {
        val busted = newGame(listOf(1000, 1000, 100)).play(Action.BetTo(100), Action.Fold, Action.Call, Action.AwardPot(listOf(0)))
        val bought = busted.play(Action.Call, Action.BuyIn(2, 500))

        assertFalse(bought.state.players[2].inHand)
        assertEquals(500, bought.state.players[2].stack)
    }

    @Test
    fun `results leave out the hand being played`() {
        val game = newGame().play(Action.Fold, Action.Fold, Action.Call, Action.Call)

        assertEquals(1, game.settled.handNumber)
        assertEquals(listOf(1000L, 995, 1005), game.settled.players.map { it.stack })
    }

    @Test
    fun `results count a buy-in made during the hand being played`() {
        val busted = newGame(listOf(1000, 1000, 100)).play(Action.BetTo(100), Action.Fold, Action.Call, Action.AwardPot(listOf(0)))
        val settled = busted.play(Action.Call, Action.BuyIn(2, 500)).settled

        assertEquals(listOf(1105L, 995, 500), settled.players.map { it.stack })
        assertEquals(1, settled.players[2].rebuys)
        assertEquals(0, settled.players.sumOf { it.net })
    }

    @Test
    fun `results count a player who sat down during the hand being played`() {
        val settled = newGame().play(Action.Call, Action.AddPlayer("New", 800)).settled

        assertEquals(listOf(1000L, 1000, 1000, 800), settled.players.map { it.stack })
        assertEquals(0, settled.players.sumOf { it.net })
    }

    @Test
    fun `a hand longer than the history limit keeps its deal, so results and undo hand still work`() {
        // Seat 0 folds, then the blinds raise each other by the minimum, far more times than history keeps.
        var game = newGame(listOf(1_000_000, 1_000_000, 1_000_000)).play(Action.Fold)
        repeat(SavedGame.MAX_HISTORY + 50) { game = game.play(Action.BetTo(20L + 10 * it)) }

        assertEquals(Phase.BETWEEN_HANDS, game.history.first().phase)
        assertEquals(List(3) { 1_000_000L }, game.settled.players.map { it.stack })
        assertEquals(1, assertNotNull(game.handUndone()).state.handNumber)
    }

    @Test
    fun `history is cut between two hands, so undo hand never lands in the middle of one`() {
        // Everyone calls, then checks to the end, and seat 0 wins: 13 actions, so 20 hands are more than history keeps.
        val hand = listOf(Action.Call, Action.Call) + List(10) { Action.Check } + Action.AwardPot(listOf(0))
        var game = newGame()
        repeat(20) { game = game.play(*hand.toTypedArray()) }
        game = game.play(Action.Call, Action.Call)

        assertTrue(game.history.size <= SavedGame.MAX_HISTORY)
        assertEquals(Phase.BETWEEN_HANDS, game.history.first().phase)
        var hands = 0
        while (true) {
            game = game.handUndone() ?: break
            hands++
        }
        assertTrue(hands in 10..15)
        assertTrue(game.state.streetJustStarted)
        assertEquals(15, game.state.potTotal)
    }
}
