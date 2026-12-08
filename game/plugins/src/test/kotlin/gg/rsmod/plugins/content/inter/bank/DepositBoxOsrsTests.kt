package gg.rsmod.plugins.content.inter.bank

import gg.rsmod.game.tools.importer.OsrsUiWindowsPort
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * INTERFACES-OSRS-GROOTTE/11: the OSRS deposit box (192 port) - the item ops per %depositbox_mode ([proc,bank_depositbox_drawslot]
 * 172), the amount of each op, and the worn slots of enum_2737 / enum_904. OsrsUiWindowsPortTests checks the port side.
 */
class DepositBoxOsrsTests {
    @Test
    fun `item ops put the chosen quantity first like bank_depositbox_drawslot`() {
        assertEquals(listOf("Deposit-1", "Deposit-5", "Deposit-10", "Deposit-X", "Deposit-All"), DepositBoxOsrs.gridOps(DepositBoxOsrs.MODE_ONE, 0))
        assertEquals(listOf("Deposit-5", "Deposit-1", "Deposit-10", "Deposit-X", "Deposit-All"), DepositBoxOsrs.gridOps(DepositBoxOsrs.MODE_FIVE, 0))
        assertEquals(listOf("Deposit-10", "Deposit-1", "Deposit-5", "Deposit-X", "Deposit-All"), DepositBoxOsrs.gridOps(DepositBoxOsrs.MODE_TEN, 0))
        assertEquals(listOf("Deposit-All", "Deposit-1", "Deposit-5", "Deposit-10", "Deposit-X"), DepositBoxOsrs.gridOps(DepositBoxOsrs.MODE_ALL, 0))
        // X: "Deposit-<max(1, n)>" first, then all five.
        assertEquals(listOf("Deposit-25", "Deposit-1", "Deposit-5", "Deposit-10", "Deposit-X", "Deposit-All"), DepositBoxOsrs.gridOps(DepositBoxOsrs.MODE_X, 25))
        assertEquals("Deposit-1", DepositBoxOsrs.gridOps(DepositBoxOsrs.MODE_X, 0).first())
    }

    @Test
    fun `op amounts are capped at what is carried and X asks`() {
        assertEquals(1, DepositBoxOsrs.amountOf("Deposit-1", 7))
        assertEquals(5, DepositBoxOsrs.amountOf("Deposit-5", 7))
        assertEquals(7, DepositBoxOsrs.amountOf("Deposit-10", 7))
        assertEquals(7, DepositBoxOsrs.amountOf("Deposit-All", 7))
        assertEquals(3, DepositBoxOsrs.amountOf("Deposit-25", 3))
        assertNull(DepositBoxOsrs.amountOf("Deposit-X", 7))
    }

    @Test
    fun `quantity buttons map to the OSRS modes and the worn slots to enum_2737`() {
        assertEquals(mapOf(35 to 0, 36 to 1, 37 to 4, 38 to 3, 39 to 2), OsrsUiWindowsPort.DEPOSIT_QUANTITY.toMap())
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 7, 9, 10, 12, 13), OsrsUiWindowsPort.DEPOSIT_WORN.keys.toList())
        assertEquals((10..20).toList(), OsrsUiWindowsPort.DEPOSIT_WORN.values.toList())
        assertEquals(6, DepositBoxOsrs.optionOf(BankOptions.OP6))
        assertEquals(10, DepositBoxOsrs.optionOf(BankOptions.OP10))
    }
}
