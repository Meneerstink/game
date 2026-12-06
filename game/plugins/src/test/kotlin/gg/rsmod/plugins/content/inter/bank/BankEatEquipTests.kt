package gg.rsmod.plugins.content.inter.bank

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import java.io.File

/**
 * SPELER-20261205-2 (owner 05-12 'osrs kan dit wel'; OSRS Wiki Update:Eating in the Bank, Jan 2020): with the bank open the
 * inventory items can be eaten/drunk and worn/wielded. 763:0 ops 7 / 8 carry those (the 78 client fills them from the item's
 * own Eat/Drink and Wear/Wield options), the server sends them down the normal inventory routes.
 */
class BankEatEquipTests {
    @Test
    fun `op7 is eat or drink and op8 is wear or wield, the deposit ops stay deposits`() {
        assertEquals(BankOptions.BankItemAction.CONSUME, BankOptions.bankItemAction(BankOptions.OP7))
        assertEquals(BankOptions.BankItemAction.EQUIP, BankOptions.bankItemAction(BankOptions.OP8))
        for (op in listOf(BankOptions.OP1, BankOptions.OP2, BankOptions.OP3, BankOptions.OP4, BankOptions.OP5, BankOptions.OP6, BankOptions.OP10)) {
            assertNull(BankOptions.bankItemAction(op), "op $op stays a deposit/examine")
            assertTrue(BankOptions.depositAction(op) != null, "op $op still deposits/examines")
        }
    }

    @Test
    fun `the side inventory events allow ops 7 and 8 next to the old ones`() {
        val events = BankOptions.SIDE_INVENTORY_EVENTS
        assertEquals(0x25047E, events and 0x25047E, "old deposit/examine/drag bits kept")
        assertTrue(events and 0x80 != 0, "op7 allowed")
        assertTrue(events and 0x100 != 0, "op8 allowed")
        assertTrue(events and 0x200 != 0, "op9 allowed (SPELER-20261205-2/09 Empty)")
        assertEquals(BankOptions.BankItemAction.EMPTY, BankOptions.bankItemAction(BankOptions.OP9))
    }

    @Test
    fun `the bank plugin routes op7 to the item's first option and op8 to equip`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/inter/bank/bank.plugin.kts").readText()
        val block = src.substringAfter("BankOptions.bankItemAction(opcode)").substringBefore("// E7: OSRS layout")
        assertTrue("executeItem(player, item.id, 1)" in block.substringBefore("EQUIP ->"), "consume = inventory option 1")
        assertTrue("EquipAction.equip(player, item, slot)" in block.substringAfter("EQUIP ->"), "equip = the inventory equip route")
    }

    @Test
    fun `SPELER-20261205-2-07 the deposit box allows ops 7 and 8 and routes them like the bank`() {
        val events = Bank.DEPOSIT_BOX_EVENTS
        assertEquals(1150, events and 1150, "old deposit/examine bits kept")
        assertTrue(events and 0x80 != 0 && events and 0x100 != 0, "op7 / op8 allowed on 11:17")
        val bank = File("src/main/kotlin/gg/rsmod/plugins/content/inter/bank/Bank.kt").readText()
        assertTrue("component = 17, to = 27, setting = DEPOSIT_BOX_EVENTS" in bank, "openDepositBox sends the new events")
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/inter/bank/bank.plugin.kts").readText()
        val box = src.substringAfter("on_button(interfaceId = Bank.DEPOSIT_BOX_INTERFACE_ID, component = 17)").substringBefore("Bank.depositBoxAmount(")
        assertTrue("BankOptions.bankItemAction(opcode)" in box, "deposit box checks eat/equip before depositing")
        assertTrue("executeItem(player, item.id, 1)" in box.substringBefore("EQUIP ->"), "consume = inventory option 1")
        assertTrue("EquipAction.equip(player, item, slot)" in box.substringAfter("EQUIP ->"), "equip = the inventory equip route")
    }
}
