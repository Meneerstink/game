package gg.rsmod.plugins.content.inter.bank

import gg.rsmod.game.action.EquipAction
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.container.key.INVENTORY_KEY
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.plugin.PluginRepository
import gg.rsmod.plugins.api.cfg.Items
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.mockk.verify
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BankEatEquipTests {
    @Test
    fun `side inventory sends Eat and Drink to option one and Wear or Wield to equip`() {
        val definitions = mockk<DefinitionSet>()
        val inventory = ItemContainer(definitions, INVENTORY_KEY)
        val world = mockk<World>()
        val plugins = mockk<PluginRepository>(relaxed = true)
        val player = mockk<Player>()
        every { player.world } returns world
        every { player.inventory } returns inventory
        every { player.attr } returns AttributeMap()
        every { world.definitions } returns definitions
        every { world.plugins } returns plugins

        val cases = listOf(
            Triple(Items.SHARK, "Eat", 0),
            Triple(Items.PRAYER_POTION_4, "Drink", 0),
            Triple(Items.ABYSSAL_WHIP, "Wield", 1),
            Triple(Items.CHRISTMAS_CRACKER, "Use", 0),
        )
        for ((slot, entry) in cases.withIndex()) {
            val (id, option, index) = entry
            val def = ItemDef(id)
            def.inventoryMenu[index] = option
            every { definitions.get(ItemDef::class.java, id) } returns def
            inventory[slot] = Item(id, 1)
        }

        mockkObject(EquipAction)
        try {
            val weapon = inventory[2]!!
            every { EquipAction.equip(player, weapon, 2) } returns EquipAction.Result.PLUGIN
            assertTrue(Bank.useInventoryItem(player, 0, Bank.CONSUME_OPCODE))
            assertTrue(Bank.useInventoryItem(player, 1, Bank.CONSUME_OPCODE))
            assertTrue(Bank.useInventoryItem(player, 2, Bank.EQUIP_OPCODE))
            assertTrue(Bank.useInventoryItem(player, 3, Bank.CONSUME_OPCODE))
            assertFalse(Bank.useInventoryItem(player, 0, 61))
            verify(exactly = 1) { plugins.executeItem(player, Items.SHARK, 1) }
            verify(exactly = 1) { plugins.executeItem(player, Items.PRAYER_POTION_4, 1) }
            verify(exactly = 0) { plugins.executeItem(player, Items.CHRISTMAS_CRACKER, any()) }
            verify(exactly = 1) { EquipAction.equip(player, weapon, 2) }
        } finally {
            unmockkObject(EquipAction)
        }
    }

    @Test
    fun `both native screens enable and route ops seven and eight alongside the 667 deposit ops`() {
        assertEquals(0x25047E or 0x180, Bank.SIDE_INVENTORY_EVENTS)
        assertEquals(1150 or 0x180, Bank.DEPOSIT_BOX_EVENTS)
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/inter/bank/bank.plugin.kts").readText()
        val box = src.substringAfter("on_button(interfaceId = Bank.DEPOSIT_BOX_INTERFACE_ID, component = 17)")
            .substringBefore("Bank.depositBoxAmount(")
        val bank = src.substringAfter("on_button(interfaceId = Bank.INV_INTERFACE_ID, component = Bank.INV_INTERFACE_CHILD)")
            .substringBefore("Bank.bankInventoryDepositAmount(")
        assertTrue("Bank.useInventoryItem(player, slot, opcode)" in box)
        assertTrue("Bank.useInventoryItem(player, slot, opcode)" in bank)
    }
}
