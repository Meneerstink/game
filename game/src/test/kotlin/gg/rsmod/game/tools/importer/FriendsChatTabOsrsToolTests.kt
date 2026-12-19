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

    @Test
    fun `CLANCHAT-HOVER-1812 the Join Setup and bag stones swap their 8 pieces to the OSRS pressed-in stone under the mouse`() {
        val built = FriendsChatTabOsrsTool.build(fonts).associateBy { it.id }
        FriendsChatTabOsrsTool.HOVER_BUTTONS.forEach { button ->
            // the hooked components are the 8 stone pieces (913..920 now), in the same order as the sprites
            (0 until 8).forEach { k ->
                assertEquals(DeathsOfficeInterfaceImportTool.sprite(913 + k), built.getValue(button + 2 + k).graphic, "$button piece $k")
            }
            val over = StoneHover.hook(1109, button, StoneHover.STONE_IN)
            val leave = StoneHover.hook(1109, button, StoneHover.STONE_OUT)
            assertEquals(StoneHover.SCRIPT, over[0])
            // OSRS v2_stone_button_change_in/_out: backing (+1) tradebacking_dark 897 / tradebacking 297, then the 8 pieces
            assertEquals(DeathsOfficeInterfaceImportTool.sprite(297), built.getValue(button + 1).graphic, "$button backing")
            assertEquals((0 until 9).map { (1109 shl 16) or (button + 1 + it) }, over.subList(1, 10))
            assertEquals((listOf(897) + (921..928)).map { DeathsOfficeInterfaceImportTool.sprite(it) }, over.subList(10, 19))
            assertEquals((listOf(297) + (913..920)).map { DeathsOfficeInterfaceImportTool.sprite(it) }, leave.subList(10, 19))
            assertEquals(19, over.size)
            val plain = DeathsOfficeInterfaceImportTool.encode(built.getValue(button))
            val hooked = FriendsChatTabOsrsTool.encoded(built.getValue(button))
            assertTrue(hooked.size > plain.size, "$button has no hooks")
        }
        // other components keep their plain bytes
        val label = built.getValue(FriendsChatTabOsrsTool.JOIN + FriendsChatTabOsrsTool.LABEL)
        assertContentEquals(DeathsOfficeInterfaceImportTool.encode(label), FriendsChatTabOsrsTool.encoded(label))
        // the script: 9x (load sprite, load component, if_setgraphic) + return, 18 int arguments
        val script = StoneHover.script()
        assertEquals(0, script[0].toInt(), "no name")
        assertTrue(script.size >= 9 * 15 + 3, "script ${script.size} bytes: 9x (load, load, if_setgraphic) + return")
    }

    @Test
    fun `ALLSETTINGS-HOVER-1912 the All Settings stone gets the same hover and nothing else in 1258 changes`() {
        val built = ControlsSettingsInterfaceImportTool.build(fonts)
        val all = ControlsSettingsInterfaceImportTool.ALL_SETTINGS
        val byId = built.associateBy { it.id }
        (0 until 8).forEach { k -> assertEquals(DeathsOfficeInterfaceImportTool.sprite(913 + k), byId.getValue(all + 2 + k).graphic, "piece $k") }
        built.forEach { c ->
            val plain = DeathsOfficeInterfaceImportTool.encode(c)
            val enc = ControlsSettingsInterfaceImportTool.encoded(c)
            if (c.id == all) assertTrue(enc.size > plain.size, "All Settings has no hooks") else assertContentEquals(plain, enc, "1258:${c.id}")
        }
        assertEquals((1258 shl 16) or (all + 1), StoneHover.hook(1258, all, StoneHover.STONE_IN)[1])
        assertEquals(DeathsOfficeInterfaceImportTool.sprite(897), StoneHover.hook(1258, all, StoneHover.STONE_IN)[10])
    }

    private fun ByteArray.indexOf(value: Int, from: Int): Int = (from until size).first { this[it].toInt() == value }
}
