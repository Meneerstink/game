package gg.rsmod.plugins.content.skills.crafting.jewellery

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.skills.crafting.MouldItems
import kotlin.test.Test
import kotlin.test.assertEquals

/** INTERFACES-OSRS-GROOTTE/30: the OSRS crafting_gold 446 slots and the [proc,skillmain_setup] quantity buttons. */
class GoldJewelleryUiTests {
    @Test
    fun `every OSRS slot makes the product of its row and gem, zenyte too`() {
        val s = GoldJewelleryUi.SLOTS
        assertEquals(33, s.size)
        assertEquals(Items.GOLD_RING, s.getValue(8)!!.resultItem)
        assertEquals(Items.ONYX_RING_6575, s.getValue(14)!!.resultItem)
        assertEquals(Items.RING_OF_SLAYING_8, s.getValue(16)!!.resultItem)
        assertEquals(Items.SAPPHIRE_NECKLACE, s.getValue(24)!!.resultItem)
        assertEquals(Items.DRAGONSTONE_AMMY, s.getValue(42)!!.resultItem)
        assertEquals(Items.GOLD_BRACELET, s.getValue(50)!!.resultItem)
        assertEquals(Items.ONYX_BRACELET, s.getValue(57)!!.resultItem)
        // AUDIT-2612, OSRS Wiki: zenyte ring 89, necklace 92, amulet 98, bracelet 95 Crafting.
        val zenyte = listOf(15 to 25694, 30 to 25692, 44 to 25696, 58 to 25690).map { (slot, item) -> s.getValue(slot)!!.also { assertEquals(item, it.resultItem) } }
        assertEquals(listOf(89, 92, 98, 95), zenyte.map { it.levelRequired })
        assertEquals(listOf(150.0, 165.0, 200.0, 180.0), zenyte.map { it.experience })
        zenyte.forEach { assertEquals(JewelleryData.ZENYTE, JewelleryData.getJewelleryDataFromItem(it)) }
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
