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
}
