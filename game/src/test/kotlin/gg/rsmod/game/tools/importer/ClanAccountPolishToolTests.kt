package gg.rsmod.game.tools.importer

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** TAB-SUMMONING-CLANCHAT punten 21-25 (owner 10-12 22:1x): the byte patches of [ClanAccountPolishTool]. */
class ClanAccountPolishToolTests {
    /** An unnamed legacy if3 graphic: 255, type 5, clientcode, x y w h, 4 modes, parent, flags, graphic, angle, flags, trans, outline, shadow, 2 flips, colour. */
    private fun graphic(x: Int, flipFirst: Int, flipSecond: Int): ByteArray {
        val b = ByteArray(38)
        b[0] = 255.toByte()
        b[1] = 5
        b[4] = (x shr 8).toByte()
        b[5] = x.toByte()
        b[32] = flipFirst.toByte()
        b[33] = flipSecond.toByte()
        return b
    }

    @Test
    fun `the OSRS left-right flip moves to the 667 client's second flip byte`() {
        val fixed = ClanAccountPolishTool.moveFlip(graphic(0, 1, 0), "t")
        assertEquals(0, fixed[32].toInt())
        assertEquals(1, fixed[33].toInt())
        assertArrayEquals("idempotent", fixed, ClanAccountPolishTool.moveFlip(fixed, "t"))
    }

    @Test
    fun `x is only changed from the expected old value`() {
        val moved = ClanAccountPolishTool.setX(graphic(74, 0, 0), "t", 74, ClanAccountPolishTool.DIVIDER_X)
        assertEquals(ClanAccountPolishTool.DIVIDER_X, moved[5].toInt())
        assertArrayEquals("idempotent", moved, ClanAccountPolishTool.setX(moved, "t", 74, ClanAccountPolishTool.DIVIDER_X))
        val refused = runCatching { ClanAccountPolishTool.setX(graphic(60, 0, 0), "t", 74, 22) }
        assertTrue("an unexpected x must be refused", refused.isFailure)
    }

    @Test
    fun `tab 8 and tab 10 swap panes and the new sprites follow GPT-B's 9574`() {
        assertEquals(listOf(746 shl 16 or 107, 548 shl 16 or 221), ClanAccountPolishTool.TAB8_PANES)
        assertEquals(listOf(746 shl 16 or 100, 548 shl 16 or 214), ClanAccountPolishTool.TAB10_PANES)
        assertTrue(ClanAccountPolishTool.TAB_SPRITES.values.all { it > 9574 })
        assertEquals("W345 Deadman", ClanAccountPolishTool.WORLD_LABEL)
    }
}
