package app.tablepokerchips.engine

import kotlinx.serialization.Serializable

@Serializable
enum class Phase { BETWEEN_HANDS, BETTING, SHOWDOWN }

@Serializable
enum class Street { PREFLOP, FLOP, TURN, RIVER }

/** What a player did last in the current betting round, shown next to their name. */
@Serializable
enum class Move { SMALL_BLIND, BIG_BLIND, CHECK, CALL, BET, RAISE, ALL_IN, FOLD }

/** When the blinds go up a level: never, every [GameConfig.blindEvery] hands, or every [GameConfig.blindEvery] minutes of play. */
@Serializable
enum class BlindMode { OFF, HANDS, MINUTES }

@Serializable
data class BlindLevel(
    val smallBlind: Long,
    val bigBlind: Long,
)

@Serializable
data class GameConfig(
    val startingChips: Long,
    /** The blinds of the first level. */
    val smallBlind: Long,
    val bigBlind: Long,
    val blindMode: BlindMode = BlindMode.OFF,
    val blindEvery: Int = 10,
    /** The levels after the first, in order; the last one stays. When empty, the first level stays. */
    val laterLevels: List<BlindLevel> = emptyList(),
)

/** A seat at the table. [id] is the seat's index in [GameState.players] and never changes. */
@Serializable
data class Player(
    val id: Int,
    val name: String,
    val stack: Long,
    /** Everything the player has paid for chips: the first buy-in plus every later one. */
    val boughtIn: Long,
    /** Buy-ins after the first, made after losing every chip. */
    val rebuys: Int = 0,
    val inHand: Boolean = false,
    val folded: Boolean = false,
    /** Chips put in during the current betting round. */
    val streetBet: Long = 0,
    /** Chips put in during the whole hand. */
    val handBet: Long = 0,
    /** The bet to match when the player last acted in this betting round; null until they act. */
    val actedAtBet: Long? = null,
    /** The last move in the current betting round; cleared when the next round starts. */
    val lastMove: Move? = null,
) {
    val live: Boolean get() = inHand && !folded

    /** Still has a decision to make at some point: competing and not all-in. */
    val canAct: Boolean get() = live && stack > 0

    val allIn: Boolean get() = live && stack == 0L

    /** Out of chips and not in the hand being played: may buy in again. */
    val busted: Boolean get() = stack == 0L && !live

    /** What the player is up or down: chips left minus chips paid for. */
    val net: Long get() = stack - boughtIn
}

/** Chips that only the [eligible] seats can win. */
@Serializable
data class Pot(
    val amount: Long,
    val eligible: List<Int>,
)

@Serializable
data class PotResult(
    val amount: Long,
    val winners: List<Int>,
)

@Serializable
data class GameState(
    val config: GameConfig,
    val players: List<Player>,
    val smallBlind: Long,
    val bigBlind: Long,
    val blindLevel: Int = 0,
    val phase: Phase = Phase.BETWEEN_HANDS,
    val street: Street = Street.PREFLOP,
    /** Hands started so far. */
    val handNumber: Int = 0,
    val button: Int = -1,
    val smallBlindSeat: Int = -1,
    val bigBlindSeat: Int = -1,
    /** The seat whose turn it is, or -1 when nobody is to act. */
    val toAct: Int = -1,
    /** The highest bet of the current betting round, which everyone has to match. */
    val currentBet: Long = 0,
    /** The smallest amount a raise must add on top of [currentBet]. */
    val minRaise: Long = 0,
    /** At showdown: the pots still waiting for a winner, main pot first. */
    val pots: List<Pot> = emptyList(),
    /** Who won what in the current hand, or in the last one while between hands. */
    val results: List<PotResult> = emptyList(),
    val lastEvent: String? = null,
) {
    /** Chips in the middle that have not been handed out yet. */
    val potTotal: Long
        get() = if (phase == Phase.SHOWDOWN) pots.sumOf { it.amount } else players.sumOf { it.handBet }

    val playersWithChips: Int get() = players.count { it.stack > 0 }

    /** True until the first decision of a betting round: the moment to deal cards. */
    val streetJustStarted: Boolean
        get() =
            phase == Phase.BETTING &&
                players.none { it.lastMove != null && it.lastMove != Move.SMALL_BLIND && it.lastMove != Move.BIG_BLIND }
}

sealed interface Action {
    /** Deals the next hand. [playMillis] is the time played so far, which sets the blind level in [BlindMode.MINUTES]. */
    data class StartHand(
        val playMillis: Long = 0,
    ) : Action

    data object Fold : Action

    data object Check : Action

    /** Matches the current bet, or goes all-in for less. */
    data object Call : Action

    /** Bets or raises so that the player's bet in this round becomes [total]. */
    data class BetTo(
        val total: Long,
    ) : Action

    /** Gives the first waiting pot to [winners]; more than one seat splits it. */
    data class AwardPot(
        val winners: List<Int>,
    ) : Action

    /** A player who has lost every chip buys [amount] more and plays again from the next hand. */
    data class BuyIn(
        val seat: Int,
        val amount: Long,
    ) : Action

    /** A new player sits down at the end of the table with [amount] chips and plays from the next hand. */
    data class AddPlayer(
        val name: String,
        val amount: Long,
    ) : Action
}

data class LegalActions(
    val seat: Int,
    /** Chips a call costs; less than the full difference when it puts the player all-in. */
    val toCall: Long,
    val canCheck: Boolean,
    val callIsAllIn: Boolean,
    val canRaise: Boolean,
    /** The smallest and largest total bet a bet or raise may reach. Equal when only all-in is left. */
    val minTotal: Long,
    val maxTotal: Long,
)
