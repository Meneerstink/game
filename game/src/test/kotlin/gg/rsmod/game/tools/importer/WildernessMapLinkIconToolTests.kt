package gg.rsmod.game.tools.importer

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * WILDY-BAZEN-1512/08: the Wilderness map links get the OSRS Open Map icons (OSRS areas 13/14 = sprites 1534/1535, cache 2686).
 * Element bytes below are the 667 link elements 1044 (surface) and 66 (dungeon) as read from the live cache on 18-12-2026.
 */
class WildernessMapLinkIconToolTests {
    private fun hex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    private val surface = hex("0106ec0206ee1303b508010a4f70656e000703114d61700000")
    private val dungeon = hex("0106ed0206ef1303b408010a4f70656e00114d61700000")

    private fun u2(b: ByteArray, i: Int) = ((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF)

    @Test
    fun `surface link draws OSRS 1534 import on op1 and op2, rest untouched`() {
        val out = WildernessMapLinkIconTool.patched(surface, WildernessMapLinkIconTool.spriteFor(true))
        assertEquals(WildernessMapLinkIconTool.SURFACE_SPRITE, u2(out, 1))
        assertEquals(WildernessMapLinkIconTool.SURFACE_SPRITE, u2(out, 4))
        assertArrayEquals(surface.copyOfRange(6, surface.size), out.copyOfRange(6, out.size))
    }

    @Test
    fun `dungeon link draws OSRS 1535 import`() {
        val out = WildernessMapLinkIconTool.patched(dungeon, WildernessMapLinkIconTool.spriteFor(false))
        assertEquals(WildernessMapLinkIconTool.DUNGEON_SPRITE, u2(out, 1))
        assertEquals(WildernessMapLinkIconTool.DUNGEON_SPRITE, u2(out, 4))
        assertArrayEquals(dungeon.copyOfRange(6, dungeon.size), out.copyOfRange(6, out.size))
    }

    @Test
    fun `patch is idempotent`() {
        val once = WildernessMapLinkIconTool.patched(surface, 17970)
        assertArrayEquals(once, WildernessMapLinkIconTool.patched(once, 17970))
    }

    @Test
    fun `every escape caves link is in the patched set`() {
        val escape = WildernessMapOsrsTool.LINKS.filter { it.note.contains("Escape Caves") }.map { it.element }
        assertEquals(listOf(1132, 1133, 1134, 1135, 1141, 1142, 1143, 1144, 1145, 1146, 1147), escape)
    }
}
