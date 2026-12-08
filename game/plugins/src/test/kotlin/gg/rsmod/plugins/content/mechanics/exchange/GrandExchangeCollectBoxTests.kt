package gg.rsmod.plugins.content.mechanics.exchange

import gg.rsmod.game.fs.def.ItemDef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * INTERFACES-OSRS-GROOTTE/06: the OSRS Collection Box (402 port) - component numbering (OsrsUiWindowsPortTests checks the port
 * side), [proc,ge_status_drawbar] 812 and [proc,ge_collect_drawitem] 792 ops.
 */
class GrandExchangeCollectBoxTests {
    private fun offer(total: Int, filled: Int, status: OfferStatus = OfferStatus.ACTIVE) =
        GrandExchangeOffer(1, "a", OfferType.BUY, 4151, 100, total, filled, status)

    @Test
    fun `item components map back to slot and index for the six GE boxes only`() {
        assertEquals(29, GrandExchangeCollectBox.itemComponent(0, 0))
        assertEquals(30, GrandExchangeCollectBox.itemComponent(0, 1))
        assertEquals(26 + 23 * 5 + 4, GrandExchangeCollectBox.itemComponent(5, 1))
        for (slot in 0 until GrandExchangeService.SLOTS) for (index in 0..1) {
            assertEquals(slot to index, GrandExchangeCollectBox.itemAt(GrandExchangeCollectBox.itemComponent(slot, index)))
        }
        assertNull(GrandExchangeCollectBox.itemAt(26 + 23 * 6 + 3)) // OSRS panel 7: no GE box behind it
        assertNull(GrandExchangeCollectBox.itemAt(26 + 15)) // the bar
        assertNull(GrandExchangeCollectBox.itemAt(25))
        assertEquals(211, GrandExchangeCollectBox.BUTTON_TEXT_INV)
        assertEquals(213, GrandExchangeCollectBox.BUTTON_TEXT_BANK)
    }

    @Test
    fun `status bar follows ge_status_drawbar`() {
        assertEquals(0 to 0xd88020, GrandExchangeCollectBox.barOf(offer(10, 0)))
        assertEquals(19 to 0xd88020, GrandExchangeCollectBox.barOf(offer(10, 5)))
        assertEquals(38 to 0x005f00, GrandExchangeCollectBox.barOf(offer(10, 10, OfferStatus.COMPLETED)))
        assertEquals(38 to 0x8f0000, GrandExchangeCollectBox.barOf(offer(10, 3, OfferStatus.CANCELLED)))
        assertEquals(38 to 0x005f00, GrandExchangeCollectBox.barOf(offer(10, 10, OfferStatus.CANCELLED)))
        assertEquals(37 to 0xd88020, GrandExchangeCollectBox.barOf(offer(Int.MAX_VALUE, Int.MAX_VALUE - 1)))
    }

    @Test
    fun `collect ops follow ge_collect_drawitem`() {
        val whip = ItemDef(4151).also { it.noteLinkId = 4152 }
        assertEquals(listOf("Collect-item", "Collect-note", "Bank", ""), GrandExchangeCollectBox.opsOf(whip, 1))
        assertEquals(listOf("Collect-notes", "Collect-items", "Bank", ""), GrandExchangeCollectBox.opsOf(whip, 5))
        val coins = ItemDef(995).also { it.stacks = true }
        assertEquals(listOf("", "Collect", "Bank", ""), GrandExchangeCollectBox.opsOf(coins, 1000))
        assertEquals(listOf("", "Collect", "Bank", ""), GrandExchangeCollectBox.opsOf(null, 1))
    }
}
