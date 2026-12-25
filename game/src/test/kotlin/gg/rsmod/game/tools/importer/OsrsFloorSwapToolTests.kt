package gg.rsmod.game.tools.importer

import kotlin.test.*

class OsrsFloorSwapToolTests {
    @Test fun `only tiles on a wrong texture get their OSRS floor's replacement`() {
        assertEquals(52, OsrsFloorSwapTool.swap(37, 17), "the black floor of Lizardman Canyon")
        assertEquals(213, OsrsFloorSwapTool.swap(52, 17), "the wooden floor")
        assertNull(OsrsFloorSwapTool.swap(37, -1), "already plain black")
        assertNull(OsrsFloorSwapTool.swap(37, null), "no floor of ours")
        assertNull(OsrsFloorSwapTool.swap(0, 17), "no floor in OSRS")
        assertFailsWith<IllegalArgumentException> { OsrsFloorSwapTool.swap(201, 493) }
    }

    @Test
    fun `the sea around Zul-Andra is plain sea and the swamp stays swamp`() {
        assertEquals(112, OsrsFloorSwapTool.sea(osrsStored = 6, ourStored = 85))
        assertNull(OsrsFloorSwapTool.sea(osrsStored = 85, ourStored = 85), "swamp water in OSRS too")
        assertNull(OsrsFloorSwapTool.sea(osrsStored = 6, ourStored = 112), "already the sea")
    }
}
