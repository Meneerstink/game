package gg.rsmod.plugins.content.activity.fist_of_guthix

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.giveOrDrop
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.options
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.api.ext.setVarcString
import kotlin.math.abs

/** What one match brings: [rating] is the change, [score] and [opponent] the charges. */
data class FogResult(val won: Boolean, val tokens: Int, val rating: Int, val score: Int, val opponent: Int)

/**
 * Rating, tokens and the scoreboard. RuneScape Wiki: the winner's tokens grow with the charges and the total level, the loser gets one to
 * three "for good effort", equal charges are a loss for both, a forfeiter gets nothing and fewer tokens from the next game. The numbers of
 * the winner and the rating: donor darkanrs `FogResults.kt`.
 */
object FogResults {
    private val RATING = AttributeKey<Int>(persistenceKey = "fist_of_guthix_rating")
    private val WINS = AttributeKey<Int>(persistenceKey = "fist_of_guthix_wins")

    /** Games left with fewer tokens after a forfeit. */
    private val FORFEITER = AttributeKey<Int>(persistenceKey = "fist_of_guthix_forfeiter")

    private const val WIN_TOKENS = 1
    private const val CHARGES_PER_TOKEN = 500
    private const val LEVELS_PER_TOKEN = 250
    private const val MOST_TOKENS = 25
    private const val EFFORT = 500
    private const val EFFORT_STEP = 1500
    private const val MOST_EFFORT_TOKENS = 3
    private const val RATING_CHANGE = 10
    private const val MARGIN_PER_RATING = 500
    private const val MOST_RATING_CHANGE = 20
    private const val FORFEIT_RATING = 20
    private const val MOST_FORFEITS = 3

    private const val GLOVE_WINS = 150
    private const val GLOVE_ODDS = 200
    private const val GLOVE_BEST_ODDS = 25
    private val GLOVES = listOf("Battle-mage gloves" to 21465, "Trickster gloves" to 21470, "Vanguard gloves" to 21475)

    private const val SCOREBOARD = 632
    private const val SCOREBOARD_LINES = 50
    private const val FIRST_LINE_VARC = 224
    private val scoreboard = ArrayDeque<String>()

    fun rating(player: Player): Int = player.attr[RATING] ?: 0

    fun wins(player: Player): Int = player.attr[WINS] ?: 0

    fun tokens(won: Boolean, score: Int, totalLevel: Int): Int =
        when {
            won -> (WIN_TOKENS + score / CHARGES_PER_TOKEN + totalLevel / LEVELS_PER_TOKEN).coerceAtMost(MOST_TOKENS)
            score < EFFORT -> 0
            else -> (1 + score / EFFORT_STEP).coerceAtMost(MOST_EFFORT_TOKENS)
        }

    fun ratingChange(won: Boolean, score: Int, opponent: Int): Int {
        val change = (RATING_CHANGE + abs(score - opponent) / MARGIN_PER_RATING).coerceAtMost(MOST_RATING_CHANGE)
        return if (won) change else -change
    }

    fun of(player: Player, score: Int, opponent: Int, won: Boolean): FogResult {
        val total = (0 until player.skills.maxSkills).filterNot { gg.rsmod.game.model.skill.SkillSet.isRemovedSkill(it) }.sumOf { player.skills.getMaxLevel(it) }
        val tokens = tokens(won, score, total)
        return FogResult(won, if ((player.attr[FORFEITER] ?: 0) > 0) tokens / 2 else tokens, ratingChange(won, score, opponent), score, opponent)
    }

    fun apply(player: Player, result: FogResult) {
        val rating = (rating(player) + result.rating).coerceAtLeast(0)
        player.attr[RATING] = rating
        player.attr[FORFEITER] = ((player.attr[FORFEITER] ?: 0) - 1).coerceAtLeast(0)
        if (result.tokens > 0) giveOrDrop(player, Item(FistOfGuthix.TOKEN, result.tokens))
        val summary =
            when {
                result.won -> "You won with ${result.score} charges to ${result.opponent}!"
                result.score == result.opponent -> "The match is a tie at ${result.score} charges; a tie counts as a loss for both players."
                else -> "You lost with ${result.score} charges to ${result.opponent}."
            }
        player.message("<col=ffff00>$summary</col>")
        player.message("You receive ${result.tokens} Fist of Guthix token${if (result.tokens == 1) "" else "s"}. Your rating is now $rating.")
        if (!result.won) return
        val wins = wins(player) + 1
        player.attr[WINS] = wins
        val odds = gloveOdds(wins) ?: return
        if (player.world.random(odds - 1) == 0) player.queue { offerGloves(player) }
    }

    fun applyForfeit(player: Player) {
        player.attr[RATING] = (rating(player) - FORFEIT_RATING).coerceAtLeast(0)
        player.attr[FORFEITER] = ((player.attr[FORFEITER] ?: 0) + 1).coerceAtMost(MOST_FORFEITS)
        player.message("<col=ffff00>You forfeited the match. You receive no tokens and your rating drops to ${rating(player)}.</col>")
    }

    /** "After approximately 150 wins, players have a chance to be randomly rewarded with their choice" of the hybrid gloves; null before that. */
    fun gloveOdds(wins: Int): Int? = if (wins < GLOVE_WINS) null else (GLOVE_ODDS - (wins - GLOVE_WINS)).coerceAtLeast(GLOVE_BEST_ODDS)

    private suspend fun gg.rsmod.game.model.queue.QueueTask.offerGloves(player: Player) {
        val pick = options(*GLOVES.map { it.first }.toTypedArray(), title = "Choose your reward")
        // Closed without a choice: the first pair, never nothing.
        val (name, item) = GLOVES.getOrElse(pick - 1) { GLOVES.first() }
        giveOrDrop(player, Item(item))
        player.message("The druids reward your prowess with a pair of ${name.lowercase()}.")
    }

    // ---- scoreboard (the Duel Arena's window 632, as Void-634 does) ----

    fun record(first: String, firstScore: Int, second: String, secondScore: Int, winner: String?) {
        scoreboard.addFirst("$first $firstScore - $secondScore $second (${winner?.let { "$it won" } ?: "both lost"})")
        while (scoreboard.size > SCOREBOARD_LINES) scoreboard.removeLast()
    }

    fun openScoreboard(player: Player) {
        val lines = scoreboard.ifEmpty { listOf("No games have taken place yet.") }
        for (i in 0 until SCOREBOARD_LINES) player.setVarcString(FIRST_LINE_VARC + i, lines.getOrElse(i) { "" })
        player.openInterface(SCOREBOARD, InterfaceDestination.MAIN_SCREEN)
        player.setComponentText(SCOREBOARD, 14, "Scoreboard")
        player.setComponentText(SCOREBOARD, 13, "Last fifty games on this world:")
    }
}
