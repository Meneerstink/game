package gg.rsmod.plugins.content.inter.ge

import gg.rsmod.game.tools.importer.OsrsUiWindowsPort
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** INTERFACES-OSRS-GROOTTE/07: the OSRS Item Sets window (451 port) - every GE set has a slot, [proc,script8024] layout. */
class GeItemSetsOsrsTests {
    @Test
    fun `every set has a static slot and maps back`() {
        assertTrue(GeItemSet.values().size <= OsrsUiWindowsPort.ITEMSET_SLOTS, "${GeItemSet.values().size} sets > ${OsrsUiWindowsPort.ITEMSET_SLOTS} slots")
        GeItemSet.values().forEachIndexed { i, set -> assertEquals(set, GeItemSetsOsrs.setAt(GeItemSetsOsrs.component(i))) }
        assertNull(GeItemSetsOsrs.setAt(20))
        assertNull(GeItemSetsOsrs.setAt(GeItemSetsOsrs.component(GeItemSet.values().size)))
        assertEquals(150, GeItemSetsOsrs.FILTER_TEXT)
    }

    @Test
    fun `shown sets are laid out eight per row`() {
        assertEquals(0 to 0, GeItemSetsOsrs.position(0))
        assertEquals(46 * 7 to 0, GeItemSetsOsrs.position(7))
        assertEquals(0 to 48, GeItemSetsOsrs.position(8))
        assertEquals(46 * 2 to 48 * 3, GeItemSetsOsrs.position(26))
    }
}
