package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.api.cfg.Items
import io.mockk.every
import io.mockk.mockk
import kotlin.math.floor
import kotlin.test.Test
import kotlin.test.assertEquals

/** OSRS Wiki "Soulreaper axe": Soul Stacks and Behead. */
class SoulreaperAxeTests {
    private fun player(weapon: Int): Player {
        val player = mockk<Player>(relaxed = true)
        every { player.attr } returns AttributeMap()
        every { player.timers } returns TimerMap()
        every { player.equipment } returns ItemContainer(DefinitionSet(), EQUIPMENT_KEY).also { it[3] = Item(weapon) }
        return player
    }

    @Test
    fun `every swing adds a stack up to five, each worth 6 percent Strength`() {
        val p = player(OsrsMeleeWeapons.SOULREAPER_AXE)
        assertEquals(0, SoulreaperAxe.strengthBonus(p, 99))
        val bonus = (1..7).map { SoulreaperAxe.afterSwing(p); SoulreaperAxe.strengthBonus(p, 99) }
        assertEquals(listOf(5, 11, 17, 23, 29, 29, 29), bonus)
        assertEquals(SoulreaperAxe.DECAY_TICKS, p.timers[SoulreaperAxe.DECAY_TIMER])
    }

    @Test
    fun `without swinging the stacks go one by one`() {
        val p = player(OsrsMeleeWeapons.SOULREAPER_AXE)
        repeat(3) { SoulreaperAxe.afterSwing(p) }
        assertEquals(listOf(2, 1, 0, 0), (1..4).map { SoulreaperAxe.decay(p); SoulreaperAxe.stacks(p) })
    }

    @Test
    fun `another weapon neither gains nor uses stacks`() {
        val p = player(Items.ABYSSAL_WHIP)
        SoulreaperAxe.afterSwing(p)
        assertEquals(0, SoulreaperAxe.stacks(p))
        p.attr[SoulreaperAxe.STACKS] = 5
        assertEquals(0, SoulreaperAxe.strengthBonus(p, 99))
    }

    @Test
    fun `Behead uses all stacks - 60 percent accuracy, 30 percent damage and a 30 percent minimum at five`() {
        val p = player(OsrsMeleeWeapons.SOULREAPER_AXE)
        repeat(5) { SoulreaperAxe.afterSwing(p) }
        assertEquals(5, SoulreaperAxe.consume(p))
        assertEquals(0, SoulreaperAxe.stacks(p))
        assertEquals(1.6, SoulreaperAxe.beheadAccuracy(5))
        assertEquals(1.3, SoulreaperAxe.beheadDamage(5))
        assertEquals(30.0, floor(130 * SoulreaperAxe.beheadMinimum(5) + 1e-9))
    }
}
