package gg.rsmod.plugins.content.skills.crafting.jewellery

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.skills.crafting.MouldItems
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** INTERFACES-OSRS-GROOTTE/30: the OSRS crafting_gold 446 slots and the [proc,skillmain_setup] quantity buttons. */
class GoldJewelleryUiTests {
    @Test
    fun `every OSRS slot makes the product of its row and gem, zenyte none`() {
        val s = GoldJewelleryUi.SLOTS
        assertEquals(33, s.size)
        assertEquals(Items.GOLD_RING, s.getValue(8)!!.resultItem)
        assertEquals(Items.ONYX_RING_6575, s.getValue(14)!!.resultItem)
        assertNull(s.getValue(15)) // zenyte ring
        assertEquals(Items.RING_OF_SLAYING_8, s.getValue(16)!!.resultItem)
        assertEquals(Items.SAPPHIRE_NECKLACE, s.getValue(24)!!.resultItem)
        assertEquals(Items.DRAGONSTONE_AMMY, s.getValue(42)!!.resultItem)
        assertEquals(Items.GOLD_BRACELET, s.getValue(50)!!.resultItem)
        assertEquals(Items.ONYX_BRACELET, s.getValue(57)!!.resultItem)
        listOf(15, 30, 44, 58).forEach { assertNull(s.getValue(it), "zenyte slot $it") }
        GoldJewelleryUi.ROWS.forEach { row -> row.slots.mapNotNull { s.getValue(it) }.forEach { assertEquals(row.mould, it.mould) } }
        assertEquals(MouldItems.BRACELET, GoldJewelleryUi.rowOf(52).mould)
    }

    @Test
    fun `quantity buttons follow skillmain_setup`() {
        fun shown(bars: Int, q: Int) = GoldJewelleryUi.buttons(bars, q).map { (c, label, sel) -> "$c:$label${if (sel) "*" else ""}" }
        assertEquals(listOf("60:1*", "61:5", "62:10", "63:X", "64:All"), shown(28, 1))
        assertEquals(listOf("60:1", "61:5", "62:10", "63:X", "64:All*"), shown(28, 28))
        assertEquals(listOf("60:1", "61:5", "62:10", "63:?*", "64:All"), shown(28, 0))
        assertEquals(listOf("60:1", "61:5", "62:10", "63:X", "64:All", "65:7*"), shown(28, 7))
        // 4 bars: no 5 and 10; 10 chosen -> All pressed
        assertEquals(listOf("60:1", "63:X", "64:All*"), shown(4, 10))
        // 1 bar: only All
        assertEquals(listOf("64:All*"), shown(1, 1))
        assertEquals(listOf("64:All*"), shown(0, 5))
    }
}
