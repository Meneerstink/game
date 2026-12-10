package gg.rsmod.game.tools.importer

import com.fasterxml.jackson.databind.ObjectMapper
import gg.rsmod.game.tools.importer.OsrsGeOffersPort as Layout
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OsrsGeOffersPortTests {
    private val source = ObjectMapper().readTree(File(System.getProperty("rsps.data"), "../docs/GE-OSRS-VOLLEDIG/interfaces.json"))
    private val fonts = mapOf(494 to 1, 495 to 2, 496 to 3, 497 to 4)

    private fun port(group: Int) = OsrsInterfacePortTool.port(group, source[group.toString()], fonts, osrsUi = true).components

    @Test
    fun `all eight slot actions and the form widgets have stable cache addresses`() {
        val main = port(Layout.MAIN_GROUP)
        assertEquals((0 until Layout.COMPONENT_COUNT).toList(), main.map { it.id })
        assertEquals(484 to 304, main[1].let { it.w to it.h })
        assertEquals(listOf("Close"), main[Layout.CLOSE].ops)
        for (slot in 0 until 8) {
            assertEquals(7 + slot, main[Layout.slotBuy(slot)].parent)
            assertEquals(listOf("Buy offer"), main[Layout.slotBuy(slot)].ops)
            assertEquals(listOf("Sell offer"), main[Layout.slotSell(slot)].ops)
            assertEquals(listOf("View offer", "Abort offer"), main[Layout.slotView(slot)].ops)
            assertEquals(Layout.slotView(slot), main[Layout.slotItem(slot)].parent)
        }
        assertEquals(listOf("Confirm"), main[Layout.CONFIRM].ops)
        assertEquals(listOf("Enter quantity"), main[Layout.QUANTITY_X].ops)
        assertEquals(listOf("Guide price"), main[Layout.PRICE_GUIDE].ops)
        assertEquals(listOf("Abort offer"), main[Layout.ABORT].ops)
        for (index in 0..1) {
            assertEquals("Bank", main[Layout.DETAIL_COLLECT_FIRST + index].ops[2])
            assertTrue(main[Layout.DETAIL_COLLECT_FIRST + index].hidden)
        }
        assertTrue(main.all { OsrsInterfacePortTool.encode(it).isNotEmpty() })
    }

    @Test
    fun `side inventory preserves the root that carries the item slots`() {
        val side = port(Layout.SIDE_GROUP)
        assertEquals(2, side.size)
        assertEquals(0, side[Layout.SIDE_ITEMS].type)
        assertEquals(190 to 261, side[Layout.SIDE_ITEMS].let { it.w to it.h })
    }
}
