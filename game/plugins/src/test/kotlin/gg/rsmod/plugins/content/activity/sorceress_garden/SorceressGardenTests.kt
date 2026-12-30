package gg.rsmod.plugins.content.activity.sorceress_garden

import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.ItemTransaction
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.alkharid.SqirkJuiceTrade
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals

/** Audit 30-12: the garden's gates, herbs and juice, next to the OSRS Wiki. */
class SorceressGardenTests {
    @Test fun `a gate opens both ways and never lands you on an elemental's round`() {
        GardenSeason.values().forEach { season ->
            assertEquals(1, season.inside.getDistance(season.outside), season.name)
            assertEquals(season.inside, SorceressGardenHandler.otherSide(season.outside, season), season.name)
            assertEquals(season.outside, SorceressGardenHandler.otherSide(season.inside, season), season.name)
        }
    }

    @Test fun `every herb table adds up and holds irit once`() {
        GardenSeason.values().forEach { season ->
            assertEquals(season.herbTableTotal, season.herbTable.sumOf { it.second }, season.name)
            assertEquals(season.herbTable.size, season.herbTable.map { it.first }.toSet().size, season.name)
        }
    }

    @Test fun `Osman takes every glass of juice and pays for what he took`() {
        val held = mapOf(Items.WINTER_SQIRKJUICE to 2, Items.SUMMER_SQIRKJUICE to 3)
        val bag = mockk<ItemContainer>(relaxed = true)
        val player = mockk<Player>(relaxed = true)
        every { player.inventory } returns bag
        every { bag.getItemCount(any()) } answers { held[firstArg()] ?: 0 }
        every { bag.remove(any<Int>(), any(), any(), any()) } answers { ItemTransaction(secondArg(), secondArg(), emptyList()) }
        assertEquals(2 * 350.0 + 3 * 3000.0, SqirkJuiceTrade.handIn(player))
        verify(exactly = 0) { bag.remove(Items.SPRING_SQIRKJUICE, any(), any(), any()) }
    }
}
