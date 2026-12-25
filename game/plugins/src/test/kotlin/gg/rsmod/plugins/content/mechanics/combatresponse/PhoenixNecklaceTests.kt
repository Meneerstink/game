package gg.rsmod.plugins.content.mechanics.combatresponse

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.activity.toa.ToaConsumables
import gg.rsmod.plugins.content.mechanics.restoration.RestorationRates
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.mockk.verify
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Audit 25-12: the Phoenix necklace and the Regen bracelet did nothing. OSRS Wiki pages of both items. */
class PhoenixNecklaceTests {
    private var diet = false

    @BeforeTest
    fun noDiet() {
        mockkObject(ToaConsumables)
        every { ToaConsumables.onADiet(any()) } answers { diet }
    }

    @AfterTest
    fun undo() = unmockkObject(ToaConsumables)

    @Test
    fun `the numbers of the wiki`() {
        assertTrue(PhoenixNecklace.belowThreshold(19, 99))
        assertFalse(PhoenixNecklace.belowThreshold(20, 99))
        assertTrue(PhoenixNecklace.belowThreshold(20, 100), "20 percent or below")
        assertEquals(29, PhoenixNecklace.healAmount(99))
        assertEquals(3, PhoenixNecklace.healAmount(10))
    }

    @Test
    fun `it heals once, clears the pending hits and is destroyed`() {
        val player = player(current = 15)
        PhoenixNecklace.onHitTaken(player)
        verify(exactly = 1) { player.alterLifepoints(29, 0) }
        verify(exactly = 1) { player.clearHits() }
        assertNull(player.equipment[EquipmentType.AMULET.id])
        PhoenixNecklace.onHitTaken(player)
        verify(exactly = 1) { player.alterLifepoints(any(), any()) }
    }

    @Test
    fun `above a fifth, dead, or on a diet it stays whole`() {
        for ((hp, onDiet) in listOf(20 to false, 0 to false, 15 to true)) {
            diet = onDiet
            val player = player(current = hp)
            PhoenixNecklace.onHitTaken(player)
            verify(exactly = 0) { player.alterLifepoints(any(), any()) }
            assertNotNull(player.equipment[EquipmentType.AMULET.id])
        }
    }

    @Test
    fun `the regen bracelet doubles the amount`() {
        val player = player(current = 50)
        assertEquals(1, RestorationRates.lifePointAmount(player))
        player.equipment[EquipmentType.GLOVES.id] = Item(Items.REGEN_BRACELET)
        assertEquals(2, RestorationRates.lifePointAmount(player))
    }

    private fun player(current: Int): Player {
        val player = mockk<Player>(relaxed = true)
        val equipment = ItemContainer(DefinitionSet(), EQUIPMENT_KEY)
        equipment[EquipmentType.AMULET.id] = Item(Items.PHOENIX_NECKLACE)
        every { player.equipment } returns equipment
        every { player.attr } returns AttributeMap()
        every { player.timers } returns TimerMap()
        every { player.getCurrentLifepoints() } returns current
        every { player.getMaximumLifepoints() } returns 99
        every { player.skills.getMaxLevel(Skills.CONSTITUTION) } returns 99
        return player
    }
}
