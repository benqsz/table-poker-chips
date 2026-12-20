package app.tablepokerchips.engine

import java.util.Locale
import kotlin.math.min

fun formatChips(value: Long): String = String.format(Locale.US, "%,d", value)

/**
 * The rules of No-Limit Texas Hold'em for chips alone: whose turn it is, what they may do,
 * and where the chips go. It never sees a card; the players say who won.
 *
 * Every function is pure: [apply] returns a new state and leaves the old one as it was,
 * which is what makes undo a matter of keeping the old states.
 */
object Engine {
    const val MIN_PLAYERS = 2
    const val MAX_PLAYERS = 10

    private const val MAX_LEVEL = 60

    fun newGame(
        config: GameConfig,
        names: List<String>,
    ): GameState {
        require(names.size in MIN_PLAYERS..MAX_PLAYERS) { "2 to 10 players" }
        require(
            (listOf(BlindLevel(config.smallBlind, config.bigBlind)) + config.laterLevels).all {
                it.smallBlind > 0 &&
                    it.bigBlind >= it.smallBlind
            },
        ) { "Blinds must be positive, big blind not below small blind" }
        require(config.startingChips > 0) { "Starting chips must be positive" }
        return GameState(
            config = config,
            players =
                names.mapIndexed { seat, name ->
                    Player(id = seat, name = name, stack = config.startingChips, boughtIn = config.startingChips)
                },
            smallBlind = config.smallBlind,
            bigBlind = config.bigBlind,
        )
    }

    /** Applies [action]; throws [IllegalArgumentException] when the rules do not allow it in [state]. */
    fun apply(
        state: GameState,
        action: Action,
    ): GameState =
        when (action) {
            is Action.StartHand -> startHand(state, action.playMillis)
            is Action.AwardPot -> awardPot(state, action.winners)
            is Action.BuyIn -> buyIn(state, action.seat, action.amount)
            is Action.AddPlayer -> addPlayer(state, action.name, action.amount)
            Action.Fold, Action.Check, Action.Call, is Action.BetTo -> act(state, action)
        }

    fun legalActions(state: GameState): LegalActions? {
        if (state.phase != Phase.BETTING || state.toAct < 0) return null
        val player = state.players[state.toAct]
        val maxTotal = player.streetBet + player.stack
        // A raise needs someone left who could answer it, and the betting to be open to this player:
        // after acting, they may raise again only once the bet has grown by a full raise since.
        val someoneToAnswer = state.players.any { it.id != player.id && it.canAct }
        // With nobody else able to put in more, a call only matches what the others did put in,
        // which is less than the current bet when the big blind was short.
        val toMatch =
            if (someoneToAnswer) {
                state.currentBet
            } else {
                min(state.currentBet, state.players.filter { it.live && it.id != player.id }.maxOf { it.streetBet })
            }
        val owed = (toMatch - player.streetBet).coerceAtLeast(0)
        val bettingOpen = player.actedAtBet == null || state.currentBet - player.actedAtBet >= state.minRaise
        return LegalActions(
            seat = state.toAct,
            toCall = min(owed, player.stack),
            canCheck = owed == 0L,
            callIsAllIn = owed > 0 && owed >= player.stack,
            canRaise = maxTotal > state.currentBet && someoneToAnswer && bettingOpen,
            minTotal = min(state.currentBet + state.minRaise, maxTotal),
            maxTotal = maxTotal,
        )
    }

    /** The blind level a hand starts at. */
    fun levelFor(
        config: GameConfig,
        handNumber: Int,
        playMillis: Long,
    ): Int {
        val every = config.blindEvery.coerceAtLeast(1)
        val level =
            when (config.blindMode) {
                BlindMode.OFF -> 0
                BlindMode.HANDS -> (handNumber - 1) / every
                BlindMode.MINUTES -> (playMillis / (every * 60_000L)).toInt()
            }
        return level.coerceIn(0, MAX_LEVEL)
    }

    /** Small and big blind at [level]: the first level, then the later ones in order, the last of them staying. */
    fun blindsAt(
        config: GameConfig,
        level: Int,
    ): Pair<Long, Long> {
        val set = config.laterLevels.getOrNull(min(level, config.laterLevels.size) - 1) ?: BlindLevel(config.smallBlind, config.bigBlind)
        return set.smallBlind to set.bigBlind
    }

    /** Splits what the players have put in into the main pot and side pots, main pot first. */
    fun computePots(players: List<Player>): List<Pot> {
        val levels =
            players
                .filter { it.live && it.handBet > 0 }
                .map { it.handBet }
                .distinct()
                .sorted()
        if (levels.isEmpty()) return emptyList()
        var previous = 0L
        val pots =
            levels.map { level ->
                val amount = players.filter { it.inHand }.sumOf { min(it.handBet, level) - min(it.handBet, previous) }
                val eligible = players.filter { it.live && it.handBet >= level }.map { it.id }
                previous = level
                Pot(amount, eligible)
            }
        // Chips a folded player put in above every remaining bet belong to the last pot.
        val leftover = players.filter { it.inHand }.sumOf { it.handBet } - pots.sumOf { it.amount }
        return if (leftover > 0) pots.dropLast(1) + pots.last().let { it.copy(amount = it.amount + leftover) } else pots
    }

    private fun startHand(
        state: GameState,
        playMillis: Long,
    ): GameState {
        require(state.phase == Phase.BETWEEN_HANDS) { "A hand is in progress" }
        val seated = state.playersWithChips
        require(seated >= 2) { "Two players with chips are needed" }

        val handNumber = state.handNumber + 1
        val level = levelFor(state.config, handNumber, playMillis)
        val (small, big) = blindsAt(state.config, level)
        // The button moves to the next seat that still has chips; in the first hand that is seat 0.
        val button = state.nextSeat(state.button) { it.stack > 0 }

        var hand =
            state.copy(
                players =
                    state.players.map {
                        it.copy(inHand = it.stack > 0, folded = false, streetBet = 0, handBet = 0, actedAtBet = null, lastMove = null)
                    },
                smallBlind = small,
                bigBlind = big,
                blindLevel = level,
                phase = Phase.BETTING,
                street = Street.PREFLOP,
                handNumber = handNumber,
                button = button,
                currentBet = big,
                minRaise = big,
                pots = emptyList(),
                results = emptyList(),
            )
        // Heads-up the button posts the small blind and acts first before the flop.
        val smallSeat = if (seated == 2) button else hand.nextSeat(button) { it.inHand }
        val bigSeat = hand.nextSeat(smallSeat) { it.inHand }
        hand =
            hand
                .update(smallSeat) { it.pay(small).copy(lastMove = Move.SMALL_BLIND) }
                .update(bigSeat) { it.pay(big).copy(lastMove = Move.BIG_BLIND) }
                // The last event stays the result of the previous hand until someone acts.
                .copy(smallBlindSeat = smallSeat, bigBlindSeat = bigSeat)
        return proceed(hand, bigSeat)
    }

    private fun act(
        state: GameState,
        action: Action,
    ): GameState {
        val legal = requireNotNull(legalActions(state)) { "Nobody is to act" }
        val seat = legal.seat
        val player = state.players[seat]
        val next =
            when (action) {
                Action.Fold -> {
                    state.update(seat) { it.copy(folded = true, lastMove = Move.FOLD) }.copy(lastEvent = "${player.name} folds")
                }

                Action.Check -> {
                    require(legal.canCheck) { "There is a bet to call" }
                    state
                        .update(seat) { it.copy(actedAtBet = state.currentBet, lastMove = Move.CHECK) }
                        .copy(lastEvent = "${player.name} checks")
                }

                Action.Call -> {
                    require(!legal.canCheck) { "Nothing to call" }
                    val event =
                        if (legal.callIsAllIn) {
                            "${player.name} calls all-in (${formatChips(legal.toCall)})"
                        } else {
                            "${player.name} calls ${formatChips(legal.toCall)}"
                        }
                    state
                        .update(seat) {
                            it
                                .pay(
                                    legal.toCall,
                                ).copy(actedAtBet = state.currentBet, lastMove = if (legal.callIsAllIn) Move.ALL_IN else Move.CALL)
                        }.copy(lastEvent = event)
                }

                is Action.BetTo -> {
                    val total = action.total
                    require(legal.canRaise) { "Raising is not open" }
                    require(total > state.currentBet && total in legal.minTotal..legal.maxTotal) { "Bet out of range" }
                    // An all-in below the minimum raises the bet without reopening the betting
                    // for those who have already acted.
                    val fullRaise = total >= state.currentBet + state.minRaise
                    val verb = if (state.currentBet == 0L) "bets" else "raises to"
                    val allIn = if (total == legal.maxTotal) " (all-in)" else ""
                    val move =
                        when {
                            total == legal.maxTotal -> Move.ALL_IN
                            state.currentBet == 0L -> Move.BET
                            else -> Move.RAISE
                        }
                    state
                        .update(seat) { it.pay(total - it.streetBet).copy(actedAtBet = total, lastMove = move) }
                        .copy(
                            currentBet = total,
                            minRaise = if (fullRaise) total - state.currentBet else state.minRaise,
                            lastEvent = "${player.name} $verb ${formatChips(total)}$allIn",
                        )
                }

                else -> {
                    throw IllegalArgumentException("Not a betting action")
                }
            }
        return proceed(next, seat)
    }

    /** After [lastSeat] acted: passes the turn on, or closes the betting round, or ends the hand. */
    private fun proceed(
        state: GameState,
        lastSeat: Int,
    ): GameState {
        if (state.players.count { it.live } == 1) return finishUncontested(state)
        val next = nextToAct(state, lastSeat)
        return if (next >= 0) state.copy(toAct = next) else endBettingRound(state)
    }

    private fun nextToAct(
        state: GameState,
        from: Int,
    ): Int {
        val able = state.players.filter { it.canAct }
        if (able.isEmpty()) return -1
        if (able.size == 1) {
            // Everyone else is all-in. The last player with chips has a decision only if one of them bet more.
            val alone = able.single()
            val toMatch = state.players.filter { it.live && it.id != alone.id }.maxOf { it.streetBet }
            if (alone.streetBet >= toMatch) return -1
        }
        return state.nextSeat(from) { it.canAct && (it.actedAtBet == null || it.streetBet < state.currentBet) }
    }

    private fun endBettingRound(state: GameState): GameState {
        val settled = refundUncalled(state)
        // With at most one player able to bet there is no betting left: the board is dealt out.
        if (settled.street == Street.RIVER || settled.players.count { it.canAct } <= 1) return toShowdown(settled)
        val street = Street.entries[settled.street.ordinal + 1]
        val next =
            settled.copy(
                players = settled.players.map { it.copy(streetBet = 0, actedAtBet = null, lastMove = null) },
                street = street,
                currentBet = 0,
                minRaise = settled.bigBlind,
            )
        return next.copy(toAct = next.nextSeat(next.button) { it.canAct })
    }

    /** Gives back the part of the highest bet that nobody matched. */
    private fun refundUncalled(state: GameState): GameState {
        val bets = state.players.filter { it.inHand }.sortedByDescending { it.streetBet }
        if (bets.size < 2) return state
        val top = bets[0]
        val excess = top.streetBet - bets[1].streetBet
        if (excess <= 0 || top.folded) return state
        return state.update(top.id) {
            it.copy(stack = it.stack + excess, streetBet = it.streetBet - excess, handBet = it.handBet - excess)
        }
    }

    private fun toShowdown(state: GameState): GameState {
        var showdown = state.copy(phase = Phase.SHOWDOWN, toAct = -1, pots = computePots(state.players))
        // A pot only one player can win needs no question asked.
        while (showdown.pots.isNotEmpty() &&
            showdown.pots
                .first()
                .eligible.size == 1
        ) {
            showdown = give(showdown, showdown.pots.first().eligible)
        }
        return if (showdown.pots.isEmpty()) finishHand(showdown) else showdown
    }

    private fun awardPot(
        state: GameState,
        winners: List<Int>,
    ): GameState {
        require(state.phase == Phase.SHOWDOWN && state.pots.isNotEmpty()) { "No pot to award" }
        val chosen = winners.distinct()
        require(
            chosen.isNotEmpty() &&
                state.pots
                    .first()
                    .eligible
                    .containsAll(chosen),
        ) { "Winners must be in the pot" }
        var next = give(state, chosen)
        // Pots are nested: whoever has the best hand among more players also has it among fewer.
        // So the winners of one pot take every further pot they are in, and only a pot none of
        // them is in needs asking about.
        while (next.pots.isNotEmpty()) {
            val alsoIn = chosen.filter { it in next.pots.first().eligible }
            val only =
                next.pots
                    .first()
                    .eligible
                    .singleOrNull()
            next =
                when {
                    alsoIn.isNotEmpty() -> give(next, alsoIn)
                    only != null -> give(next, listOf(only))
                    else -> break
                }
        }
        return if (next.pots.isEmpty()) finishHand(next) else next
    }

    /** Hands the first waiting pot to [winners], in equal shares. */
    private fun give(
        state: GameState,
        winners: List<Int>,
    ): GameState {
        val pot = state.pots.first()
        val share = pot.amount / winners.size
        // Chips that do not divide go one each to the winners closest to the left of the button.
        val seats = state.players.size
        val byPosition = winners.sortedBy { (it - state.button - 1).mod(seats) }
        val odd = (pot.amount % winners.size).toInt()
        val extra = byPosition.take(odd).toSet()
        return state.copy(
            players =
                state.players.map {
                    if (it.id in winners) it.copy(stack = it.stack + share + if (it.id in extra) 1 else 0) else it
                },
            pots = state.pots.drop(1),
            results = state.results + PotResult(pot.amount, byPosition),
        )
    }

    /** Everyone but one player folded: that player takes everything without showing cards. */
    private fun finishUncontested(state: GameState): GameState {
        // The part of the winner's bet nobody called is theirs again, not part of what they won.
        val settled = refundUncalled(state)
        val winner = settled.players.single { it.live }
        val total = settled.players.sumOf { it.handBet }
        return finishHand(
            settled
                .update(winner.id) { it.copy(stack = it.stack + total) }
                .copy(results = listOf(PotResult(total, listOf(winner.id)))),
        )
    }

    private fun finishHand(state: GameState): GameState =
        state.copy(
            players =
                state.players.map {
                    it.copy(
                        inHand = false,
                        folded = false,
                        streetBet = 0,
                        handBet = 0,
                        actedAtBet = null,
                        lastMove = null,
                    )
                },
            phase = Phase.BETWEEN_HANDS,
            toAct = -1,
            currentBet = 0,
            pots = emptyList(),
            lastEvent = describe(state.players, state.results),
        )

    /** Someone out of chips can buy back in, or a new player can sit down while there is a free seat. */
    fun canBuyIn(state: GameState): Boolean = state.players.any { it.busted } || state.players.size < MAX_PLAYERS

    private fun buyIn(
        state: GameState,
        seat: Int,
        amount: Long,
    ): GameState {
        require(seat in state.players.indices && amount > 0) { "Bad buy-in" }
        val player = state.players[seat]
        require(player.busted) { "Only a player out of chips can buy in" }
        return state
            .update(seat) { it.copy(stack = amount, boughtIn = it.boughtIn + amount, rebuys = it.rebuys + 1) }
            .copy(lastEvent = "${player.name} buys in for ${formatChips(amount)}")
    }

    private fun addPlayer(
        state: GameState,
        name: String,
        amount: Long,
    ): GameState {
        require(state.players.size < MAX_PLAYERS && amount > 0 && name.isNotBlank()) { "Bad new player" }
        val seat = state.players.size
        return state.copy(
            players = state.players + Player(id = seat, name = name.trim(), stack = amount, boughtIn = amount),
            lastEvent = "${name.trim()} joins with ${formatChips(amount)}",
        )
    }

    /** "Ann wins 300" or "Ann & Bob split 300", one line per pot; pots won by the same players are added up. */
    fun describe(
        players: List<Player>,
        results: List<PotResult>,
    ): String =
        results
            .groupBy { it.winners.sorted() }
            .map { (winners, pots) ->
                val names = winners.joinToString(" & ") { players[it].name }
                val amount = formatChips(pots.sumOf { it.amount })
                if (winners.size == 1) "$names wins $amount" else "$names split $amount"
            }.joinToString("\n")

    private fun Player.pay(amount: Long): Player {
        val paid = min(amount, stack)
        return copy(stack = stack - paid, streetBet = streetBet + paid, handBet = handBet + paid)
    }

    /** The first seat after [from], going round the table, that satisfies [predicate]; -1 if none does. */
    private fun GameState.nextSeat(
        from: Int,
        predicate: (Player) -> Boolean,
    ): Int {
        val seats = players.size
        for (step in 1..seats) {
            val seat = (from + step).mod(seats)
            if (predicate(players[seat])) return seat
        }
        return -1
    }

    private fun GameState.update(
        seat: Int,
        change: (Player) -> Player,
    ): GameState = copy(players = players.mapIndexed { index, player -> if (index == seat) change(player) else player })
}
