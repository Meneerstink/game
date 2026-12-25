package gg.rsmod.plugins.content.quests.impl

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals

/** Audit 25-12: Drezel counts rune and pure essence together and takes no more than he needs. */
class PriestInPerilEssenceTests {
    private val definitions = mockk<DefinitionSet>().also { every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) } }
    private val inventory = ItemContainer(definitions, INVENTORY_KEY)
    private val player = mockk<Player>(relaxed = true).also { every { it.inventory } returns inventory }

    @Test
    fun `rune and pure essence brought together both count`() {
        inventory.add(Items.RUNE_ESSENCE, 12)
        inventory.add(Items.PURE_ESSENCE, 8)
        assertEquals(20, PriestInPeril.takeEssence(player, 50))
        assertEquals(0, inventory.getItemCount(Items.RUNE_ESSENCE) + inventory.getItemCount(Items.PURE_ESSENCE))
    }

    @Test
    fun `nothing more than needed is taken`() {
        inventory.add(Items.RUNE_ESSENCE, 5)
        inventory.add(Items.PURE_ESSENCE, 10)
        assertEquals(7, PriestInPeril.takeEssence(player, 7))
        assertEquals(8, inventory.getItemCount(Items.PURE_ESSENCE))
        assertEquals(0, PriestInPeril.takeEssence(player, 0))
        assertEquals(8, inventory.getItemCount(Items.PURE_ESSENCE))
    }
}
