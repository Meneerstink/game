package gg.rsmod.plugins.content.cmd

import gg.rsmod.plugins.api.cfg.Items
import kotlin.test.Test
import kotlin.test.assertEquals

class OptionProbeVerdictTests {
    private val before = mapOf(Items.ACCURSED_SCEPTRE_AU to 1L)
    private val parts = mapOf(Items.THAMMARONS_SCEPTRE_AU to 1L, Items.SKULL_OF_VETION to 1L)

    @Test
    fun `exact dismantle with no house profit is not a dupe`() {
        assertEquals("OK", classify(parts, -1))
    }

    @Test
    fun `profitable dismantle or any surplus above the recipe is a dupe`() {
        assertEquals("DUPE", classify(parts, 1))
        assertEquals("DUPE", classify(parts + before, -1))
        assertEquals("DUPE", classify(parts + (Items.SKULL_OF_VETION to 2L), -1))
    }

    private fun classify(after: Map<Int, Long>, profit: Long): String =
        OptionProbeVerdict.classify(true, before, after, "Dismantle", true, 1_751_503, 1_928_484, profit)
}
