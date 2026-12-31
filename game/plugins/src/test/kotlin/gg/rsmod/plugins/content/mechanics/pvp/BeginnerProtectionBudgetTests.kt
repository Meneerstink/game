package gg.rsmod.plugins.content.mechanics.pvp

import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.attr.LAST_ACTIVE_CYCLE_ATTR
import gg.rsmod.game.model.attr.PROTECTION_FORFEITED_ATTR
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.NEW_PLAYER_PROTECTION_TIMER
import gg.rsmod.game.model.timer.TimerMap
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** TESTPLAN-3012 part 92: the hour of PvP protection counts only time really played, and giving it up is for good. */
class BeginnerProtectionBudgetTests {
    private var cycle = 0
    private val world = mockk<World>(relaxed = true).also { every { it.currentCycle } answers { cycle } }

    @Test
    fun `an active player keeps the protection for exactly 60 minutes`() {
        val player = player()
        BeginnerProtection.grantForFirstLogin(player)
        repeat(5_999) { tick(player, active = true) }
        assertTrue(BeginnerProtection.isProtected(player), "59:59")
        tick(player, active = true)
        assertFalse(BeginnerProtection.isProtected(player), "60 minutes are 6000 cycles of 0.6 seconds")
    }

    @Test
    fun `standing still for more than a minute stops the clock until the player does something`() {
        val player = player()
        BeginnerProtection.grantForFirstLogin(player)
        tick(player, active = true)
        assertEquals(5_999, player.timers[NEW_PLAYER_PROTECTION_TIMER])
        repeat(100) { tick(player, active = false) }
        assertEquals(5_899, player.timers[NEW_PLAYER_PROTECTION_TIMER], "the first minute without a click still counts")
        repeat(1_000) { tick(player, active = false) }
        assertEquals(5_899, player.timers[NEW_PLAYER_PROTECTION_TIMER], "after that nothing is used up")
        tick(player, active = true)
        assertEquals(5_898, player.timers[NEW_PLAYER_PROTECTION_TIMER], "and it runs again at once")
    }

    @Test
    fun `logging out saves what is left, offline time and a death take nothing`() {
        val player = player()
        player.timers[NEW_PLAYER_PROTECTION_TIMER] = 1_234
        val saved = player.timers.toPersistentTimers().single { it.identifier == NEW_PLAYER_PROTECTION_TIMER.persistenceKey }
        assertEquals(1_234, saved.timeLeft)
        assertFalse(saved.tickOffline, "the clock stands still while logged out")
        assertFalse(saved.resetOnDeath)
    }

    @Test
    fun `given up is for good, also after the next login`() {
        val player = player()
        BeginnerProtection.grantForFirstLogin(player)
        BeginnerProtection.forfeit(player)
        assertFalse(BeginnerProtection.isProtected(player))
        assertTrue(player.timers.has(NEW_PLAYER_PROTECTION_TIMER), "even with time left on the clock")
        assertEquals("protection_forfeited", PROTECTION_FORFEITED_ATTR.persistenceKey, "the choice is in the save")
    }

    /** One game cycle: the pawn's timers count down, then the guard gives an idle cycle back. */
    private fun tick(player: Player, active: Boolean) {
        cycle++
        if (active) player.attr[LAST_ACTIVE_CYCLE_ATTR] = cycle
        val left = player.timers[NEW_PLAYER_PROTECTION_TIMER] - 1
        if (left > 0) player.timers[NEW_PLAYER_PROTECTION_TIMER] = left else player.timers.remove(NEW_PLAYER_PROTECTION_TIMER)
        BeginnerProtection.tickAfkGuard(player, world)
    }

    private fun player(): Player {
        val p = mockk<Player>(relaxed = true)
        every { p.timers } returns TimerMap()
        every { p.attr } returns AttributeMap()
        return p
    }
}
