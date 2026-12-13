package gg.rsmod.plugins.content.mechanics.pvp

import gg.rsmod.game.GameContext
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.TimerMap
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** DMM-OSRS-GELIJK/40: attacking a player needs 100,000 GP at risk (OSRS Wiki Deadman Mode, 2 September 2026). */
class AttackRiskTests {
    private val wild = Tile(3140, 3640, 0)
    private val definitions = gg.rsmod.game.fs.DefinitionSet()

    @Test
    fun `below 100k an unprovoked attack is refused, from 100k on it is allowed`() {
        val attacker = player()
        val target = player()
        assertTrue(AttackRisk.blocks(attacker, target) { 0L })
        assertTrue(AttackRisk.blocks(attacker, target) { 99_999L })
        assertFalse(AttackRisk.blocks(attacker, target) { 100_000L })
    }

    @Test
    fun `an attacked player may always hit back, a third player is still refused`() {
        val naked = player()
        val aggressor = player()
        PvpSkull.markAggression(attacker = aggressor, victim = naked)
        assertFalse(AttackRisk.blocks(naked, aggressor) { 0L })
        assertTrue(AttackRisk.blocks(naked, player()) { 0L })
    }

    @Test
    fun `a fight that has begun goes on when eating brings the value below the limit`() {
        val attacker = player()
        val target = player()
        PvpSkull.markAggression(attacker = attacker, victim = target)
        assertFalse(AttackRisk.blocks(attacker, target) { 99_000L })
    }

    @Test
    fun `where another rule already forbids the attack that rule keeps its own message`() {
        val lumbridge = Tile(3222, 3218, 0)
        assertTrue(GuardedZones.contains(lumbridge))
        assertFalse(AttackRisk.blocks(player(lumbridge), player(lumbridge)) { 0L })
        assertFalse(AttackRisk.blocks(player(), player(level = 40)) { 0L })
    }

    private fun player(tile: Tile = wild, level: Int = 100): Player {
        val gameContext = mockk<GameContext>(relaxed = true)
        every { gameContext.home } returns wild
        val world = mockk<World>(relaxed = true)
        every { world.gameContext } returns gameContext
        val player = mockk<Player>(relaxed = true)
        every { player.world } returns world
        every { player.tile } returns tile
        every { player.entityType } returns EntityType.PLAYER
        every { player.isOnline } returns true
        every { player.invisible } returns false
        every { player.lock } returns LockState.NONE
        every { player.combatLevel } returns level
        every { player.inventory } returns ItemContainer(definitions, INVENTORY_KEY)
        every { player.equipment } returns ItemContainer(definitions, EQUIPMENT_KEY)
        every { player.attr } returns AttributeMap()
        every { player.timers } returns TimerMap()
        return player
    }
}
