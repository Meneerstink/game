package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.model.FollowerDetailsWidgets as W
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** FOLLOWER-DETAILS-TAB/08: layout v3 = the old 662 + design v4 (GOEDGEKEURDE-ONTWERPEN FOLLOWER-DETAILS-TAB A-E). */
class FollowerDetailsLayoutToolTests {
    @Test
    fun `the buttons keep their options and hooks and sit where the design puts them`() {
        withCache { cache ->
            val current = current(cache)
            val changed = FollowerDetailsLayoutTool.components(current)
            val bounds = mapOf(
                49 to listOf(8, 114, 32, 25),
                67 to listOf(147, 114, 32, 25),
                51 to listOf(116, 228, 31, 31),
                69 to listOf(151, 228, 31, 31),
                52 to listOf(119, 231, 25, 25),
                70 to listOf(154, 231, 25, 25),
                42 to listOf(28, 233, 16, 20),
                66 to listOf(7, 59, 32, 15),
            )
            for ((id, box) in bounds) {
                val after = changed.getValue(id)
                val old = FollowerDetailsLayoutTool.old(id) ?: current.getValue(id)
                assertEquals(box, InterfaceGeometryTool.read(after).toList(), "component $id")
                if (id !in setOf(52, 70)) {
                    assertEquals(InterfaceHookProbeTool.componentOps(old), InterfaceHookProbeTool.componentOps(after), "ops $id")
                    assertEquals(InterfaceHookProbeTool.componentHooks(old), InterfaceHookProbeTool.componentHooks(after), "hooks $id")
                }
            }
        }
    }

    @Test
    fun `the old tab comes back where the design keeps it`() {
        withCache { cache ->
            val current = current(cache)
            val changed = FollowerDetailsLayoutTool.components(current)
            fun box(id: Int) = InterfaceGeometryTool.read(changed[id] ?: current.getValue(id)).toList()
            // SPECIAL MOVE bar, model box, name bar, special and attack corners = the 10-12 tab
            assertEquals(listOf(21, 5, 146, 14), box(17))
            assertEquals(listOf(5, 26, 178, 114), box(4))
            assertEquals(listOf(13, 145, 166, 20), box(53))
            assertEquals(listOf(15, 145, 165, 20), box(54))
            assertEquals(listOf(6, 26, 32, 36), box(74))
            assertEquals(listOf(113, 0, 75, 93), box(60))
            assertNotNull(FollowerDetailsLayoutTool.old(10), "old box border 10 ships with the tool")
        }
    }

    @Test
    fun `v3 adds the corners, the values and a hidden dark layer per button`() {
        withCache { cache ->
            val changed = FollowerDetailsLayoutTool.components(current(cache))
            fun hidden(id: Int) = changed.getValue(id).let { it[InterfaceGeometryTool.geometryOffset(it) + 14].toInt() and 1 == 1 }
            assertEquals((76..W.LAST).toList(), (76..W.LAST).filter { it in changed })
            for (id in listOf(W.DARK_SPECIAL, W.DARK_ATTACK, W.DARK_CALL, W.DARK_BOB, W.DARK_DISMISS, W.DARK_RENEW)) {
                assertTrue(hidden(id), "dark $id starts hidden")
                assertEquals(3, changed.getValue(id)[1].toInt(), "dark $id is a rectangle")
            }
            assertEquals(0, changed.getValue(W.CALL_CORNER)[1].toInt(), "50 is the call corner layer")
            assertEquals(0, changed.getValue(W.BOB_CORNER)[1].toInt(), "68 is the BoB corner layer")
            assertTrue(hidden(44) && hidden(47), "pet growth/hunger icons")
            for (id in listOf(13, 14, 18, 41)) assertTrue(hidden(id), "old right column $id")
            assertFalse(hidden(W.HP))
            assertEquals(listOf(-144, 0, 144, 4), InterfaceGeometryTool.read(changed.getValue(W.SPECIAL_FILL)).toList())
        }
    }

    @Test
    fun `the scroll count is bold and orange with its hooks`() {
        val old = requireNotNull(FollowerDetailsLayoutTool.old(66))
        val bold = FollowerDetailsLayoutTool.text(old, 496, 0xffb746)
        val o = InterfaceGeometryTool.geometryOffset(bold) + 15
        assertEquals(496, ((bold[o].toInt() and 0xFF) shl 8) or (bold[o + 1].toInt() and 0xFF))
        assertTrue(String(bold, Charsets.ISO_8859_1).contains("9999"))
        assertEquals(old.size, bold.size)
        assertEquals(InterfaceHookProbeTool.componentHooks(old), InterfaceHookProbeTool.componentHooks(bold))
    }

    @Test
    fun `a re-run on the migrated cache changes nothing`() {
        withCache { cache ->
            val current = current(cache)
            val changed = FollowerDetailsLayoutTool.components(current)
            val again = FollowerDetailsLayoutTool.components(current + changed)
            for ((id, bytes) in changed) assertEquals(bytes.toList(), (again[id] ?: (current + changed).getValue(id)).toList(), "component $id")
        }
    }

    private fun current(cache: CacheLibrary): Map<Int, ByteArray> =
        cache.index(3).archive(662)!!.fileIds().associateWith { requireNotNull(cache.data(3, 662, it)) }

    private fun withCache(action: (CacheLibrary) -> Unit) {
        val path = System.getenv("RSPS_TEST_CACHE") ?: Paths.get("..", "data", "cache").toString()
        val cache = CacheLibrary(path)
        try {
            action(cache)
        } finally {
            cache.close()
        }
    }
}
