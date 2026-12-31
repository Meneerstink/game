package gg.rsmod.plugins.content.mechanics.pvp

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.content.mechanics.pvp.ValidPkKill.Verdict
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import gg.rsmod.plugins.content.quests.tab.DeadmanTasks
import io.mockk.every
import io.mockk.mockk
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** TESTPLAN-3012 part 100: the streak of both players, the points it pays, and the leaderboard over a restart. */
class KillstreaksTests {
    private val file: File = Files.createTempDirectory("killstreaks-test").resolve("killstreak_leaderboard.txt").toFile()

    @BeforeTest
    fun ownFile() = Killstreaks.restartWith(file)

    @AfterTest
    fun forget() = Killstreaks.restartWith(File(file.parentFile, "unused.txt"))

    @Test
    fun `a valid kill adds one, the victim's streak ends and both keep their best`() {
        val killer = player("streak_killer")
        val victim = player("streak_victim", streak = 7, best = 9)
        Killstreaks.onJudgedKill(killer, victim, Verdict.VALID)
        assertEquals(1, killer.attr[CURRENT_KILLSTREAK_ATTR])
        assertEquals(1, killer.attr[BEST_KILLSTREAK_ATTR])
        assertEquals(0, victim.attr[CURRENT_KILLSTREAK_ATTR], "the victim starts over")
        assertEquals(9, victim.attr[BEST_KILLSTREAK_ATTR], "his best stays")

        val seasoned = player("streak_seasoned", streak = 2, best = 20)
        Killstreaks.onJudgedKill(seasoned, player("streak_other"), Verdict.VALID)
        assertEquals(3, seasoned.attr[CURRENT_KILLSTREAK_ATTR])
        assertEquals(20, seasoned.attr[BEST_KILLSTREAK_ATTR], "a lower streak never replaces the best")
    }

    @Test
    fun `a refused kill ends the victim's streak but pays the killer nothing`() {
        for (verdict in Verdict.values().filter { !it.valid }) {
            val killer = player("refused_killer", streak = 4, best = 4)
            val victim = player("refused_victim", streak = 3, best = 3)
            Killstreaks.onJudgedKill(killer, victim, verdict)
            assertEquals(0, victim.attr[CURRENT_KILLSTREAK_ATTR], "$verdict")
            assertEquals(4, killer.attr[CURRENT_KILLSTREAK_ATTR], "$verdict: no kill counted")
            assertNull(killer.attr[POINTS], "$verdict: no Deadman Points")
        }
        assertEquals(emptyList(), Killstreaks.top(10), "nor a place on the leaderboard")
    }

    @Test
    fun `ten Deadman Points a kill, one more per five on the streak, ten extra at most`() {
        fun paid(newStreak: Int): Int {
            val killer = player("paid_$newStreak", streak = newStreak - 1, best = 1_000)
            Killstreaks.onJudgedKill(killer, player("paid_victim"), Verdict.VALID)
            assertEquals(newStreak, killer.attr[CURRENT_KILLSTREAK_ATTR])
            return killer.attr[POINTS] ?: 0
        }
        assertEquals(listOf(10, 10, 11, 11, 12, 19, 20, 20), listOf(1, 4, 5, 9, 10, 49, 50, 500).map(::paid))
    }

    @Test
    fun `the leaderboard ranks the best streaks and survives a restart`() {
        val names = listOf("board_a" to 3, "board_b" to 12, "board_c" to 7)
        for ((name, streak) in names) {
            Killstreaks.onJudgedKill(player(name, streak = streak - 1, best = streak - 1), player("board_victim"), Verdict.VALID)
        }
        // A streak below his best changes nothing on the board.
        Killstreaks.onJudgedKill(player("board_b", streak = 1, best = 12), player("board_victim"), Verdict.VALID)
        val expected = listOf("board_b" to 12, "board_c" to 7, "board_a" to 3)
        assertEquals(expected, Killstreaks.top(10))
        assertEquals(expected.take(2), Killstreaks.top(2))

        Killstreaks.restartWith(file)
        assertEquals(expected, Killstreaks.top(10), "read back from the file")
    }

    private fun player(name: String, streak: Int? = null, best: Int? = null): Player {
        val p = mockk<Player>(relaxed = true)
        every { p.username } returns name
        every { p.attr } returns AttributeMap()
        every { p.timers } returns TimerMap()
        every { p.tile } returns Tile(3200, 3700, 0)
        streak?.let { p.attr[CURRENT_KILLSTREAK_ATTR] = it }
        best?.let { p.attr[BEST_KILLSTREAK_ATTR] = it }
        // The Deadman Tasks pay points of their own: every task of these accounts is already done, so only the kill itself pays.
        p.attr[DeadmanTasks.DONE] = DeadmanTasks.TASKS.joinToString(";") { it.id }
        p.attr[DeadmanTasks.BONUSES] = DeadmanTasks.Tier.values().joinToString(";") { it.name }
        return p
    }

    private companion object {
        val POINTS = StoreCatalogue.Currency.DEADMAN.attr
    }
}
