package gg.rsmod.plugins.content.inter.bank

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * SPELER-20261205-2/05+/08 (owner 07-12: "OSRS-paneel nabouwen"): the OSRS bank menu (bankmain 12:60; toggles in the order of
 * OSRS script 1428) with the three toggles that exist here - Inventory item options, 'Deposit inventory' button,
 * 'Deposit worn items' button.
 */
class BankSettingsMenuTests {
    @Test
    fun `the menu button toggles the menu with op1`() {
        assertEquals(BankOptions.ButtonPress.MENU to 0, BankOptions.pressed(BankOptions.MENU_FIRST_CHILD + 1, BankOptions.OP1))
        assertNull(BankOptions.pressed(BankOptions.MENU_FIRST_CHILD + 1, BankOptions.OP2))
        assertNull(BankOptions.pressed(BankOptions.MENU_FIRST_CHILD, BankOptions.OP1), "the background graphic is no button")
    }

    @Test
    fun `each menu row label maps to its own toggle, in OSRS script 1428 order`() {
        BankOptions.MenuRow.values().forEachIndexed { index, _ ->
            val label = BankOptions.MENU_ROW_FIRST_CHILD + index * 2 + 1
            assertEquals(BankOptions.ButtonPress.MENU_ROW to index, BankOptions.pressed(label, BankOptions.OP1))
        }
        assertEquals(
            listOf("Inventory item options", "'Deposit inventory' button", "'Deposit worn items' button"),
            BankOptions.MenuRow.values().map { it.text },
        )
        assertNull(BankOptions.pressed(BankOptions.MENU_ROW_FIRST_CHILD + BankOptions.MENU_ROWS * 2 + 1, BankOptions.OP1))
    }

    @Test
    fun `open menu shows every toggle with its state, closed menu sends the rows empty`() {
        val open = BankOptions.menuButtons(open = true, inventoryItemOptions = false, depositInventory = true, depositWorn = true)
        assertEquals(1 + BankOptions.MENU_ROWS, open.size)
        assertEquals("Inventory item options: Off", open[1].label)
        assertEquals("Enable", open[1].op1)
        assertEquals("'Deposit inventory' button: On", open[2].label)
        assertEquals("Disable", open[2].op1)
        assertEquals("Close settings", open[0].op1)

        val closed = BankOptions.menuButtons(open = false, inventoryItemOptions = true, depositInventory = true, depositWorn = true)
        assertEquals("Show settings", closed[0].op1)
        assertTrue(closed.drop(1).all { it.width == 0 && it.height == 0 && it.label.isEmpty() && it.op1.isEmpty() })
    }

    @Test
    fun `menu children never overlap the quantity and placeholder buttons`() {
        val used = BankOptions.buttons(BankOptions.MODE_ONE, false).flatMap { listOf(it.firstChild, it.labelChild) }.toSet()
        val menu = BankOptions.menuButtons(true, true, true, true).flatMap { listOf(it.firstChild, it.labelChild) }.toSet()
        assertTrue(used.intersect(menu).isEmpty(), "shared children: ${used.intersect(menu)}")
    }
}
