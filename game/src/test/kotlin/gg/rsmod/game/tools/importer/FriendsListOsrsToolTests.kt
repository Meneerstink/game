package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** SPELER-20261211-2 (OSRS friends / ignore list) and SPELER-20261210-19 (clan chat rank pictures at their own size). */
class FriendsListOsrsToolTests {
    private val fonts = LootKeyInterfaceImportTool.Fonts(494, 495, 496, 497)

    private fun script(id: Int): ByteArray =
        CacheLibrary(RspsPaths.data("cache")).let { library ->
            try {
                library.data(FriendsListOsrsTool.INDEX_SCRIPTS, id, 0) ?: error("clientscript $id missing")
            } finally {
                library.close()
            }
        }

    private fun ByteArray.ints() = ClientScriptEditor.decode(this).code.filter { it.opcode == 0 }.map { it.int }

    private fun ByteArray.strings() = ClientScriptEditor.decode(this).code.mapNotNull { it.string }

    @Test
    fun `the list stays inside the frame and every option runs its own script`() {
        val comps = FriendsListOsrsTool.build(fonts).associateBy { it.id }
        val list = comps.getValue(11)
        val bar = comps.getValue(12)
        assertEquals(list.x + list.width + 1, bar.x)
        assertTrue(list.x >= FriendsListOsrsTool.FRAME_X + 7 && bar.x + bar.width <= FriendsListOsrsTool.FRAME_X + FriendsListOsrsTool.FRAME_W - 6)
        assertTrue(list.y + list.height <= FriendsListOsrsTool.FRAME_Y + FriendsListOsrsTool.FRAME_H - 6)
        // the DMM star (16 high) on the second title line stays off the first line
        assertTrue(comps.getValue(19).lineHeight >= 16)
        // FRIENDS-IGNORE-ACHTERGROND-1812: 'Ignore List' on the same line as 'Friends List', nothing jumps when switching
        val ignoreTitle = comps.getValue(32)
        assertEquals(comps.getValue(19).y, ignoreTitle.y)
        assertEquals(comps.getValue(19).lineHeight, ignoreTitle.height)
        val options = comps.values.filter { it.ops.isNotEmpty() }.associate { it.ops.single() to it.onOp }
        assertEquals(listOf(4553, 1), options["View Ignore List"])
        assertEquals(listOf(4553, 0), options["View Friends List"])
        assertEquals(listOf(103), options["Add Friend"])
        assertEquals(listOf(104), options["Delete Friend"])
        assertEquals(listOf(105), options["Add Name"])
        assertEquals(listOf(1419), options["Delete Name"])
        // columns 0..5 of the client's RspsFriendSort
        val columns = comps.values.filter { it.onOp.firstOrNull() == FriendsListOsrsTool.SCRIPT_SORT }.sortedBy { it.id }
        assertEquals((0..5).toList(), columns.map { it.onOp[1] })
        assertEquals(listOf("Sort by name", "Sort by last world change", "Sort by world", "Legacy sort", "Sort by name", "Legacy sort"), columns.map { it.ops.single() })
    }

    @Test
    fun `the friend rows lose the divider and the stripes, an empty list explains itself`() {
        val friends = FriendsListOsrsTool.patchFriends(script(FriendsListOsrsTool.SCRIPT_FRIENDS), fonts.p12)
        val code = ClientScriptEditor.decode(friends)
        assertTrue(code.find(43 to 1036).isEmpty(), "varc 1036 is the sort mode now")
        assertEquals(4, code.find(40 to FriendsListOsrsTool.SCRIPT_ARROW).size)
        assertTrue(FriendsListOsrsTool.NO_FRIENDS in friends.strings())
        assertTrue("Quick Message" !in friends.strings())
        assertTrue(3793 !in friends.ints())
        val ignores = FriendsListOsrsTool.patchIgnores(script(FriendsListOsrsTool.SCRIPT_IGNORES), fonts.p12)
        assertTrue(FriendsListOsrsTool.NO_IGNORES in ignores.strings() && "Delete" in ignores.strings())
        assertEquals(2, ClientScriptEditor.decode(ignores).find(40 to FriendsListOsrsTool.SCRIPT_ARROW).size)
        // running the tool again changes nothing
        assertContentEquals(friends, FriendsListOsrsTool.patchFriends(friends, fonts.p12))
        assertContentEquals(ignores, FriendsListOsrsTool.patchIgnores(ignores, fonts.p12))
        // FRIENDS-LEEG-IGNORETEKST-1912: each row script stops while its own panel is hidden (if_gethide 550:9 / 550:30, return)
        val friendsShown = FriendsListOsrsTool.patchFriendsShown(friends)
        val ignoresShown = FriendsListOsrsTool.patchIgnoresShown(ignores)
        val gate = ClientScriptEditor.decode(ignoresShown).code.take(5).map { it.opcode to it.int }
        assertEquals(listOf(0 to ((550 shl 16) or 30), 2504 to 0, 0 to 0), gate.take(3))
        assertEquals(listOf(8, 21), gate.drop(3).map { it.first })
        assertEquals((550 shl 16) or 9, ClientScriptEditor.decode(friendsShown).code[0].int)
        assertContentEquals(friendsShown, FriendsListOsrsTool.patchFriendsShown(friendsShown))
        assertContentEquals(ignoresShown, FriendsListOsrsTool.patchIgnoresShown(ignoresShown))
        assertContentEquals(ignoresShown, FriendsListOsrsTool.patchIgnoresShown(FriendsListOsrsTool.patchIgnores(ignoresShown, fonts.p12)))
        val init = FriendsListOsrsTool.patchFriendsInit(script(FriendsListOsrsTool.SCRIPT_FRIENDS_INIT))
        assertTrue(200 !in init.ints())
        assertContentEquals(init, FriendsListOsrsTool.patchFriendsInit(init))
    }

    @Test
    fun `every clan chat rank uses the picture drawn at 9x9`() {
        val ranks = FriendsListOsrsTool.patchRanks(script(FriendsListOsrsTool.SCRIPT_RANKS))
        val sprites = ranks.ints()
        FriendsListOsrsTool.RANKS.forEach { (big, small) ->
            assertTrue(big !in sprites, "15x15 picture $big")
            assertTrue(small in sprites, "9x9 picture $small")
        }
        assertContentEquals(ranks, FriendsListOsrsTool.patchRanks(ranks))
    }
}
