package gg.rsmod.plugins.content.mechanics.objteleports

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Owner 31-12-2026: npcs of minigames he did not choose keep their option and say that it is not open yet. */
class UnavailableNpcsTests {
    @Test
    fun `the minigames he named and the gardeners without a patch answer in their own words`() {
        listOf(5029, 5030, 2266, 6070, 4360, 15817).forEach { assertEquals("This minigame is not open yet.", UnavailableNpcs.messageFor(it)) }
        assertEquals("This farming patch is not available yet.", UnavailableNpcs.messageFor(15862))
        assertEquals("This is not available yet.", UnavailableNpcs.messageFor(5049))
    }

    @Test
    fun `no npc stands in two groups and none has an empty list`() {
        assertEquals(40, UnavailableNpcs.OPTIONS.size)
        UnavailableNpcs.OPTIONS.forEach { (npc, options) -> assertTrue(options.isNotEmpty() && options.distinct().size == options.size, "npc $npc") }
    }
}
