package gg.rsmod.game.tools.importer

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** CLAN-OF-FC-WEG: the OSRS-style Friends Chat tab 1109 (mock v5 'akkoord' 10-12). */
class FriendsChatTabOsrsToolTests {
    private val fonts = LootKeyInterfaceImportTool.Fonts(494, 495, 496, 497)

    // legacy if3 header: 255, type, clientcode u2, x y w h, 4 modes, parent u2, hidden u1, then the type's own fields
    private fun header(type: Int, parent: Int = 0xFFFF) =
        byteArrayOf(-1, type.toByte(), 0, 0, 0, 1, 0, 2, 0, 3, 0, 4, 0, 0, 1, 0, (parent shr 8).toByte(), parent.toByte(), 0)

    @Test
    fun `new components are numbered on from the 667 tab and the frame stays outside the list`() {
        val comps = FriendsChatTabOsrsTool.build(fonts)
        assertEquals((FriendsChatTabOsrsTool.FIRST_NEW until FriendsChatTabOsrsTool.COUNT).toList(), comps.map { it.id })
        val rings = comps.filter { it.id in FriendsChatTabOsrsTool.FIRST_RING until FriendsChatTabOsrsTool.JOIN }
        assertEquals(7, rings.size)
        // no ring is filled: the new components draw after the list (children of 18), a fill would cover the names
        assertTrue(rings.none { it.filled })
        val inner = rings.last()
        assertEquals(FriendsChatTabOsrsTool.INNER_X - 1, inner.x)
        assertEquals(FriendsChatTabOsrsTool.INNER_W + 2, inner.width)
        // every new component hangs under the panel (18) or under one of the new button layers
        val layers = setOf(-1, FriendsChatTabOsrsTool.PANEL, FriendsChatTabOsrsTool.JOIN, FriendsChatTabOsrsTool.SETUP, FriendsChatTabOsrsTool.BAG,
            FriendsChatTabOsrsTool.BAG_TOP)
        assertTrue(comps.all { it.parent in layers }, comps.filter { it.parent !in layers }.toString())
    }

    @Test
    fun `status text is horizontally centred at the top and the patch is idempotent`() {
        val status = header(4) + byteArrayOf(1, -18) + "Talking in: x".toByteArray() + byteArrayOf(0, 0, 0, 1, 1, 0, 0, 0, 0, 0)
        val once = FriendsChatTabOsrsTool.patched(FriendsChatTabOsrsTool.STATUS, status)
        assertEquals("Talking in: x", FriendsChatTabOsrsTool.readText(once))
        val end = once.indexOf(0, 21)
        assertEquals(1, once[end + 2].toInt(), "horizontal alignment")
        assertEquals(0, once[end + 3].toInt(), "vertical alignment")
        assertContentEquals(once, FriendsChatTabOsrsTool.patched(FriendsChatTabOsrsTool.STATUS, once))
    }

    @Test
    fun `the lootshare bag moves into its stone and the list background turns OSRS brown`() {
        val bag = header(5, parent = FriendsChatTabOsrsTool.HOLDER) + ByteArray(20)
        val moved = FriendsChatTabOsrsTool.patched(FriendsChatTabOsrsTool.LOOTSHARE, bag)
        // its own layer AFTER the stone pieces (the client draws siblings in id order; inside BAG the stone covered the bag)
        assertEquals(FriendsChatTabOsrsTool.BAG_TOP, FriendsChatTabOsrsTool.parentOf(moved))
        assertTrue(FriendsChatTabOsrsTool.BAG_TOP > FriendsChatTabOsrsTool.BAG + 9)
        assertContentEquals(intArrayOf(3, 3, 3, 4), InterfaceGeometryTool.read(moved))
        val rect = header(3) + byteArrayOf(0, 0x17, 0x08, 0x01, 1, 0)
        val brown = FriendsChatTabOsrsTool.patched(FriendsChatTabOsrsTool.LIST_BACK, rect)
        val at = brown.size - 6
        assertEquals(FriendsChatTabOsrsTool.LIST_COLOUR, ((brown[at].toInt() and 0xFF) shl 24) or ((brown[at + 1].toInt() and 0xFF) shl 16) or
            ((brown[at + 2].toInt() and 0xFF) shl 8) or (brown[at + 3].toInt() and 0xFF))
    }

    @Test
    fun `the lootshare state is its own line between the status and the frame`() {
        val loot = FriendsChatTabOsrsTool.build(fonts).single { it.id == FriendsChatTabOsrsTool.LOOT_TEXT }
        // status lines at 17 and 29 (12 high each): line 3 starts at 41 and ends above the frame (testclient 10-12 overlap)
        assertTrue(loot.y >= 17 + 2 * 12, "LootShare at y ${loot.y} overlaps the 'Owner' line")
        assertTrue(loot.y + loot.height <= FriendsChatTabOsrsTool.FRAME_Y)
    }

    private fun ByteArray.indexOf(value: Int, from: Int): Int = (from until size).first { this[it].toInt() == value }
}
