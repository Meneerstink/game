package gg.rsmod.plugins.content.items.jewellery

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.EQUIPMENT_KEY
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Audit 25-12: a teleport jewel that is gone when the menu is answered gives no charge back. */
class JewelleryChargeTests {
    private val definitions = mockk<DefinitionSet>().also { every { it.get(ItemDef::class.java, any()) } answers { ItemDef(secondArg()) } }
    private val inventory = ItemContainer(definitions, INVENTORY_KEY)
    private val equipment = ItemContainer(definitions, EQUIPMENT_KEY)
    private val player =
        mockk<Player>(relaxed = true).also {
            every { it.inventory } returns inventory
            every { it.equipment } returns equipment
        }

    @Test
    fun `a jewel put away while its menu is open gives nothing`() {
        assertFalse(JewelleryCharge.spend(player, Items.AMULET_OF_GLORY_4, Items.AMULET_OF_GLORY_3, null))
        assertEquals(0, inventory.getItemCount(Items.AMULET_OF_GLORY_3))
    }

    @Test
    fun `a carried jewel loses one charge in its own slot`() {
        inventory[5] = Item(Items.AMULET_OF_GLORY_4)
        assertTrue(JewelleryCharge.spend(player, Items.AMULET_OF_GLORY_4, Items.AMULET_OF_GLORY_3, null))
        assertEquals(Items.AMULET_OF_GLORY_3, inventory[5]?.id)
    }

    @Test
    fun `another amulet that is worn now stays as it is`() {
        equipment[EquipmentType.AMULET.id] = Item(Items.AMULET_OF_FURY)
        assertFalse(JewelleryCharge.spend(player, Items.AMULET_OF_GLORY_4, Items.AMULET_OF_GLORY_3, EquipmentType.AMULET))
        assertEquals(Items.AMULET_OF_FURY, equipment[EquipmentType.AMULET.id]?.id)
    }

    @Test
    fun `the last charge of a worn jewel leaves the slot empty`() {
        equipment[EquipmentType.AMULET.id] = Item(Items.BURNING_AMULET_1)
        assertTrue(JewelleryCharge.spend(player, Items.BURNING_AMULET_1, -1, EquipmentType.AMULET))
        assertNull(equipment[EquipmentType.AMULET.id])
    }
}
