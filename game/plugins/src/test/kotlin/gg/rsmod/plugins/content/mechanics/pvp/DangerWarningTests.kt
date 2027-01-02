package gg.rsmod.plugins.content.mechanics.pvp

import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Player
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DangerWarningTests {
    /** Grand Exchange home square (guarded) and the Wilderness just north of Edgeville (dangerous). */
    private val safe = Tile(3165, 3487, 0)
    private val dangerous = Tile(3100, 3530, 0)

    private var cycle = 1000

    private fun player(enabled: Boolean = true): Player {
        val world = mockk<World>(relaxed = true)
        every { world.currentCycle } answers { cycle }
        val p = mockk<Player>(relaxed = true)
        every { p.attr } returns AttributeMap()
        every { p.world } returns world
        every { p.entityType } returns EntityType.CLIENT
        every { p.initiated } returns true
        if (enabled) DangerWarning.setActive(p, true)
        return p
    }

    @Test
    fun `the test tiles really are safe and dangerous`() {
        assertFalse(AreaState.isDangerous(safe))
        assertTrue(AreaState.isDangerous(dangerous))
    }

    @Test
    fun `safe to dangerous warns when enabled, every other direction does not`() {
        val p = player()
        assertTrue(DangerWarning.needsWarning(p, safe, dangerous))
        assertFalse(DangerWarning.needsWarning(p, dangerous, safe))
        assertFalse(DangerWarning.needsWarning(p, dangerous, dangerous))
        assertFalse(DangerWarning.needsWarning(p, safe, safe))
    }

    @Test
    fun `warning stays off by default`() {
        assertFalse(DangerWarning.needsWarning(player(enabled = false), safe, dangerous))
    }

    @Test
    fun `a confirmation lets exactly one crossing through`() {
        val p = player()
        DangerWarning.allowNextCrossing(p)
        assertFalse(DangerWarning.needsWarning(p, safe, dangerous))
        assertTrue(DangerWarning.needsWarning(p, safe, dangerous))
    }

    @Test
    fun `an expired confirmation does not let a later crossing through`() {
        val p = player()
        DangerWarning.allowNextCrossing(p)
        cycle += DangerWarning.BYPASS_TICKS + 1
        assertTrue(DangerWarning.needsWarning(p, safe, dangerous))
    }

    @Test
    fun `don't show again switches it off, the Doomsayer turns it back on for good`() {
        val p = player()
        DangerWarning.setActive(p, false)
        assertFalse(DangerWarning.needsWarning(p, safe, dangerous))
        DangerWarning.setActive(p, true)
        assertTrue(DangerWarning.needsWarning(p, safe, dangerous))
    }

    @Test
    fun `a quest trip asks only from safe to dangerous, until its own switch is off`() {
        val p = player(enabled = false)
        assertTrue(DangerWarning.asksQuestTravel(p, safe, dangerous), "on by default, apart from the general warning")
        assertFalse(DangerWarning.asksQuestTravel(p, dangerous, dangerous), "already in a Dangerous area")
        assertFalse(DangerWarning.asksQuestTravel(p, dangerous, safe))
        DangerWarning.setQuestActive(p, false)
        assertFalse(DangerWarning.asksQuestTravel(p, safe, dangerous))
        DangerWarning.setActive(p, true)
        assertTrue(DangerWarning.asksQuestTravel(p, safe, dangerous), "`warnings` and the Doomsayer bring it back")
    }

    @Test
    fun `no deposit box and no banking from afar in a dangerous area`() {
        val p = player()
        every { p.tile } returns dangerous
        assertTrue(BankSecurity.denyRemoteBanking(p))
        every { p.tile } returns safe
        assertFalse(BankSecurity.denyRemoteBanking(p))
    }

    @Test
    fun `bots and players still logging in are never held back`() {
        val bot = player()
        every { bot.entityType } returns EntityType.PLAYER
        assertFalse(DangerWarning.needsWarning(bot, safe, dangerous))
        val loggingIn = player()
        every { loggingIn.initiated } returns false
        assertFalse(DangerWarning.needsWarning(loggingIn, safe, dangerous))
    }
}
