package app.tablepokerchips.engine

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class EngineTest {
    private fun game(
        players: Int,
        stacks: List<Long>? = null,
        config: GameConfig = GameConfig(startingChips = 1000, smallBlind = 5, bigBlind = 10),
    ): GameState {
        val game = Engine.newGame(config, (1..players).map { "P$it" })
        if (stacks == null) return game
        return game.copy(players = game.players.mapIndexed { seat, player -> player.copy(stack = stacks[seat], boughtIn = stacks[seat]) })
    }

    private fun GameState.play(vararg actions: Action): GameState = actions.fold(this) { state, action -> Engine.apply(state, action) }

    private fun GameState.stacks(): List<Long> = players.map { it.stack }

    private val deal = Action.StartHand()

    @Test
    fun `three players - blinds are posted left of the button and the next seat acts first`() {
        val hand = game(3).play(deal)

        assertEquals(0, hand.button)
        assertEquals(1, hand.smallBlindSeat)
        assertEquals(2, hand.bigBlindSeat)
        assertEquals(0, hand.toAct)
        assertEquals(listOf(1000L, 995L, 990L), hand.stacks())
        assertEquals(15, hand.potTotal)
        assertEquals(10, hand.currentBet)
    }

    @Test
    fun `heads-up - the button is the small blind, acts first before the flop and last after it`() {
        val hand = game(2).play(deal)

        assertEquals(0, hand.button)
        assertEquals(0, hand.smallBlindSeat)
        assertEquals(1, hand.bigBlindSeat)
        assertEquals(0, hand.toAct)

        val flop = hand.play(Action.Call, Action.Check)

        assertEquals(Street.FLOP, flop.street)
        assertEquals(1, flop.toAct)
    }

    @Test
    fun `everyone folds - the big blind takes the pot and the button moves on`() {
        val over = game(3).play(deal, Action.Fold, Action.Fold)

        assertEquals(Phase.BETWEEN_HANDS, over.phase)
        assertEquals(listOf(1000L, 995L, 1005L), over.stacks())
        assertEquals(listOf(PotResult(10, listOf(2))), over.results)

        val next = over.play(deal)

        assertEquals(1, next.button)
        assertEquals(2, next.smallBlindSeat)
        assertEquals(0, next.bigBlindSeat)
        assertEquals(1, next.toAct)
    }

    @Test
    fun `when everyone folds to a raise the winner takes back the uncalled part`() {
        val over = game(3).play(deal, Action.BetTo(1000), Action.Fold, Action.Fold)

        assertEquals(listOf(PotResult(25, listOf(0))), over.results)
        assertEquals(listOf(1015L, 995L, 990L), over.stacks())
        assertEquals("P1 wins 25", over.lastEvent)
    }

    @Test
    fun `big blind has the option to check or raise when everyone just called`() {
        val limped = game(3).play(deal, Action.Call, Action.Call)

        assertEquals(Street.PREFLOP, limped.street)
        assertEquals(2, limped.toAct)
        val legal = assertNotNull(Engine.legalActions(limped))
        assertTrue(legal.canCheck)
        assertTrue(legal.canRaise)

        val flop = limped.play(Action.Check)

        assertEquals(Street.FLOP, flop.street)
        assertEquals(0, flop.currentBet)
        // First to act after the flop is the first player left of the button.
        assertEquals(1, flop.toAct)
    }

    @Test
    fun `a raise must add at least the size of the previous raise`() {
        val hand = game(3).play(deal)

        assertFailsWith<IllegalArgumentException> { hand.play(Action.BetTo(15)) }

        val raised = hand.play(Action.BetTo(20))
        assertEquals(30, assertNotNull(Engine.legalActions(raised)).minTotal)

        val reraised = raised.play(Action.BetTo(50))
        assertEquals(80, assertNotNull(Engine.legalActions(reraised)).minTotal)
    }

    @Test
    fun `an all-in below the minimum raise does not reopen the betting`() {
        // Seat 1 has 45 in total: 5 in the small blind and 40 behind.
        val hand = game(3, stacks = listOf(1000, 45, 1000)).play(deal, Action.BetTo(30))

        val shortLegal = assertNotNull(Engine.legalActions(hand))
        assertEquals(45, shortLegal.minTotal)
        assertEquals(45, shortLegal.maxTotal)

        // The big blind has not acted yet, so it may still raise; here it just calls.
        val afterShove = hand.play(Action.BetTo(45))
        assertTrue(assertNotNull(Engine.legalActions(afterShove)).canRaise)

        val backToRaiser = afterShove.play(Action.Call)
        val legal = assertNotNull(Engine.legalActions(backToRaiser))
        assertEquals(0, legal.seat)
        assertEquals(15, legal.toCall)
        assertFalse(legal.canRaise)
        assertFailsWith<IllegalArgumentException> { backToRaiser.play(Action.BetTo(100)) }

        val flop = backToRaiser.play(Action.Call)
        assertEquals(Street.FLOP, flop.street)
        assertEquals(135, flop.potTotal)
    }

    @Test
    fun `a full raise reopens the betting for players who already acted`() {
        val hand = game(3).play(deal, Action.BetTo(30), Action.Call, Action.BetTo(100))

        val legal = assertNotNull(Engine.legalActions(hand))
        assertEquals(0, legal.seat)
        assertTrue(legal.canRaise)
        assertEquals(170, legal.minTotal)
    }

    @Test
    fun `all-ins of different sizes make a main pot and a side pot`() {
        val showdown =
            game(3, stacks = listOf(100, 300, 500)).play(deal, Action.BetTo(100), Action.BetTo(300), Action.Call)

        assertEquals(Phase.SHOWDOWN, showdown.phase)
        assertEquals(listOf(Pot(300, listOf(0, 1, 2)), Pot(400, listOf(1, 2))), showdown.pots)

        // The short stack wins only the main pot; the side pot is still open.
        val mainAwarded = showdown.play(Action.AwardPot(listOf(0)))
        assertEquals(Phase.SHOWDOWN, mainAwarded.phase)
        assertEquals(listOf(Pot(400, listOf(1, 2))), mainAwarded.pots)

        val over = mainAwarded.play(Action.AwardPot(listOf(2)))
        assertEquals(Phase.BETWEEN_HANDS, over.phase)
        assertEquals(listOf(300L, 0L, 600L), over.stacks())
    }

    @Test
    fun `the winner of the main pot also takes the side pots they are in`() {
        val showdown =
            game(3, stacks = listOf(100, 300, 500)).play(deal, Action.BetTo(100), Action.BetTo(300), Action.Call)

        val over = showdown.play(Action.AwardPot(listOf(1)))

        assertEquals(Phase.BETWEEN_HANDS, over.phase)
        assertEquals(listOf(0L, 700L, 200L), over.stacks())
        assertEquals("P2 wins 700", over.lastEvent)
    }

    @Test
    fun `a split pot gives the odd chip to the winner left of the button`() {
        val checks = Array(6) { Action.Check }
        val showdown = game(3).play(deal, Action.Call, Action.Fold, Action.Check, *checks)

        assertEquals(Phase.SHOWDOWN, showdown.phase)
        assertEquals(listOf(Pot(25, listOf(0, 2))), showdown.pots)

        val over = showdown.play(Action.AwardPot(listOf(0, 2)))

        assertEquals(listOf(1002L, 995L, 1003L), over.stacks())
        assertEquals("P1 & P3 split 25", over.lastEvent)
    }

    @Test
    fun `the unmatched part of an all-in comes back`() {
        val showdown = game(2, stacks = listOf(1000, 200)).play(deal, Action.BetTo(1000), Action.Call)

        assertEquals(Phase.SHOWDOWN, showdown.phase)
        assertEquals(800, showdown.players[0].stack)
        assertEquals(listOf(Pot(400, listOf(0, 1))), showdown.pots)

        assertEquals(listOf(800L, 400L), showdown.play(Action.AwardPot(listOf(1))).stacks())
    }

    @Test
    fun `a big blind too short to post goes straight to showdown`() {
        val showdown = game(2, stacks = listOf(1000, 3)).play(deal)

        assertEquals(Phase.SHOWDOWN, showdown.phase)
        assertEquals(997, showdown.players[0].stack)
        assertEquals(listOf(Pot(6, listOf(0, 1))), showdown.pots)
    }

    @Test
    fun `calling an all-in closes the betting when nobody else has chips`() {
        // Seat 1 goes all-in for 200; seat 0 can only call or fold, not raise.
        val hand = game(2, stacks = listOf(1000, 200)).play(deal, Action.Call, Action.BetTo(200))

        val legal = assertNotNull(Engine.legalActions(hand))
        assertEquals(0, legal.seat)
        assertEquals(190, legal.toCall)
        assertFalse(legal.canRaise)

        assertEquals(Phase.SHOWDOWN, hand.play(Action.Call).phase)
    }

    @Test
    fun `players without chips sit out and can buy back in during a hand they are not in`() {
        val start = game(3, stacks = listOf(1000, 0, 1000))
        val hand = start.play(deal)

        assertFalse(hand.players[1].inHand)
        assertEquals(0, hand.button)
        assertEquals(0, hand.smallBlindSeat)
        assertEquals(2, hand.bigBlindSeat)
        val rebought = hand.play(Action.BuyIn(1, 750))

        assertEquals(750, rebought.players[1].stack)
        assertEquals(750, rebought.players[1].boughtIn)
        assertEquals(1, rebought.players[1].rebuys)
        assertFalse(rebought.players[1].inHand)
        assertTrue(rebought.play(Action.Fold, deal).players[1].inHand)
    }

    @Test
    fun `only a player out of chips can buy in`() {
        val hand = game(3, stacks = listOf(1000, 100, 1000)).play(deal, Action.BetTo(100), Action.Fold)

        // Still has chips, after folding or not.
        assertFailsWith<IllegalArgumentException> { hand.play(Action.BuyIn(1, 500)) }
        assertFailsWith<IllegalArgumentException> { hand.play(Action.BuyIn(0, 500)) }

        // All-in with no chips left, but still in the hand.
        val allIn = game(2, stacks = listOf(1000, 100)).play(deal, Action.BetTo(100))
        assertFailsWith<IllegalArgumentException> { allIn.play(Action.Call, Action.BuyIn(1, 500)) }
    }

    @Test
    fun `a new player sits down at the end of the table and plays from the next hand`() {
        val hand = game(2).play(deal, Action.AddPlayer("Zoe", 500))

        assertEquals(3, hand.players.size)
        assertEquals(Player(id = 2, name = "Zoe", stack = 500, boughtIn = 500), hand.players[2])
        assertFalse(hand.players[2].inHand)

        val next = hand.play(Action.Fold, deal)
        assertTrue(next.players[2].inHand)
    }

    @Test
    fun `blinds follow the levels set up for the game and stay at the last one`() {
        val config =
            GameConfig(
                1000,
                5,
                10,
                blindMode = BlindMode.HANDS,
                blindEvery = 1,
                laterLevels = listOf(BlindLevel(15, 30), BlindLevel(25, 50)),
            )

        assertEquals(5L to 10L, Engine.blindsAt(config, 0))
        assertEquals(15L to 30L, Engine.blindsAt(config, 1))
        assertEquals(25L to 50L, Engine.blindsAt(config, 2))
        assertEquals(25L to 50L, Engine.blindsAt(config, 7))

        val third = game(2, config = config).play(deal, Action.Fold, deal, Action.Fold, deal)
        assertEquals(50, third.bigBlind)
    }

    @Test
    fun `blinds go up every few hands`() {
        val config = GameConfig(1000, 5, 10, blindMode = BlindMode.HANDS, blindEvery = 2, laterLevels = listOf(BlindLevel(10, 20)))
        val second = game(2, config = config).play(deal, Action.Fold, deal)

        assertEquals(10, second.bigBlind)

        val third = second.play(Action.Fold, deal)

        assertEquals(1, third.blindLevel)
        assertEquals(10, third.smallBlind)
        assertEquals(20, third.bigBlind)
        assertEquals(20, third.currentBet)
    }

    @Test
    fun `blinds go up with the time played`() {
        val config =
            GameConfig(
                1000,
                5,
                10,
                blindMode = BlindMode.MINUTES,
                blindEvery = 10,
                laterLevels = listOf(BlindLevel(10, 20), BlindLevel(20, 40)),
            )

        val hand = game(2, config = config).play(Action.StartHand(playMillis = 25 * 60_000L))

        assertEquals(2, hand.blindLevel)
        assertEquals(20, hand.smallBlind)
        assertEquals(40, hand.bigBlind)
    }

    @Test
    fun `with a single level the blinds never change`() {
        val config = GameConfig(1000, 5, 10, blindMode = BlindMode.HANDS, blindEvery = 1)

        assertEquals(5L to 10L, Engine.blindsAt(config, 30))
        assertEquals(10, game(2, config = config).play(deal, Action.Fold, deal, Action.Fold, deal).bigBlind)
    }

    @Test
    fun `a call matches only what a short all-in big blind put in`() {
        // The button posts 5 of its 8; the big blind is all-in for 7 instead of 10.
        val hand = game(2, stacks = listOf(8, 7)).play(deal)
        val legal = assertNotNull(Engine.legalActions(hand))

        assertEquals(2, legal.toCall)
        assertFalse(legal.callIsAllIn)

        val showdown = hand.play(Action.Call)
        assertEquals(1, showdown.players[0].stack)
        assertEquals(listOf(Pot(14, listOf(0, 1))), showdown.pots)
    }

    @Test
    fun `a fold is the first decision of a betting round`() {
        val hand = game(4).play(deal)
        assertTrue(hand.streetJustStarted)

        assertFalse(hand.play(Action.Fold).streetJustStarted)
    }

    @Test
    fun `no sequence of legal actions creates or loses chips`() {
        val random = Random(7)
        repeat(300) { round ->
            val seats = 2 + random.nextInt(9)
            val config =
                GameConfig(
                    startingChips = 50L + random.nextInt(2000),
                    smallBlind = 1L + random.nextInt(10),
                    bigBlind = 10L + random.nextInt(20),
                    blindMode = BlindMode.entries[round % 3],
                    blindEvery = 1 + random.nextInt(3),
                )
            var state = Engine.newGame(config, (1..seats).map { "P$it" })
            var total = state.players.sumOf { it.stack }
            repeat(400) {
                val action =
                    when {
                        // Now and then someone out of chips buys in, or someone new sits down, whatever is going on.
                        random.nextInt(25) == 0 && (state.players.any { it.busted } || state.players.size < Engine.MAX_PLAYERS) -> {
                            val amount = 1L + random.nextInt(3000)
                            total += amount
                            val busted = state.players.filter { it.busted }
                            if (busted.isNotEmpty()) Action.BuyIn(busted.random(random).id, amount) else Action.AddPlayer("New", amount)
                        }

                        state.phase == Phase.BETWEEN_HANDS -> {
                            if (state.playersWithChips < 2) {
                                val amount = 1L + random.nextInt(3000)
                                total += amount
                                Action.BuyIn(
                                    state.players
                                        .filter { it.busted }
                                        .random(random)
                                        .id,
                                    amount,
                                )
                            } else {
                                Action.StartHand(playMillis = random.nextLong(3_600_000))
                            }
                        }

                        state.phase == Phase.BETTING -> {
                            val legal = assertNotNull(Engine.legalActions(state))
                            assertTrue(state.players[legal.seat].canAct, "the player to act must be able to")
                            val roll = random.nextInt(10)
                            when {
                                roll == 0 -> Action.Fold
                                roll < 4 && legal.canRaise -> Action.BetTo(random.nextLong(legal.minTotal, legal.maxTotal + 1))
                                legal.canCheck -> Action.Check
                                else -> Action.Call
                            }
                        }

                        else -> {
                            val eligible = state.pots.first().eligible
                            assertTrue(eligible.size >= 2, "a pot with one contender is awarded without asking")
                            Action.AwardPot(eligible.shuffled(random).take(1 + random.nextInt(eligible.size)))
                        }
                    }
                state = Engine.apply(state, action)
                assertEquals(total, state.players.sumOf { it.stack } + state.potTotal, "chips after $action")
                assertTrue(state.players.all { it.stack >= 0 && it.handBet >= 0 }, "no negative chips")
            }
        }
    }
}
