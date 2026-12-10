package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FollowerDetailsLayoutToolTests {
    @Test
    fun `moves the real buttons with their options and hooks intact`() {
        withCache { cache ->
            val original = (0..75).associateWith { requireNotNull(cache.data(3, 662, it)) }
            val changed = FollowerDetailsLayoutTool.components(original)
            val bounds = mapOf(
                49 to listOf(26, 94, 32, 32),
                51 to listOf(121, 192, 22, 22),
                65 to listOf(0, 0, 32, 34),
                67 to listOf(144, 94, 32, 32),
                69 to listOf(151, 192, 22, 22),
                74 to listOf(26, 22, 32, 34),
            )
            for ((id, box) in bounds) {
                val before = original.getValue(id)
                val after = changed.getValue(id)
                assertEquals(box, InterfaceGeometryTool.read(after).toList(), "component $id")
                assertEquals(InterfaceHookProbeTool.componentOps(before), InterfaceHookProbeTool.componentOps(after))
                assertEquals(InterfaceHookProbeTool.componentHooks(before), InterfaceHookProbeTool.componentHooks(after))
            }
            assertEquals(listOf(15, 1, 165, 20), InterfaceGeometryTool.read(changed.getValue(54)).toList())
            assertEquals(listOf(40, 193, 66, 21), InterfaceGeometryTool.read(changed.getValue(43)).toList())
            // 752 on an unmigrated cache; already gone once the first apply (tx-20261210-213355) is in the test cache.
            assertTrue(InterfaceHookProbeTool.componentHooks(original.getValue(43))["onVarTransmit"] in listOf(listOf(752), null))
            assertNull(InterfaceHookProbeTool.componentHooks(changed.getValue(43))["onVarTransmit"])
        }
    }

    /** FOLLOWER-DETAILS-TAB 01/03/05 (owner 10-12): frames, pet icons gone, 'no follower' line, blue special bar. */
    @Test
    fun `second layout adds the button frames, the empty line and the special bar and hides the pet icons`() {
        withCache { cache ->
            val original = cache.index(3).archive(662)!!.fileIds().associateWith { requireNotNull(cache.data(3, 662, it)) }
            val changed = FollowerDetailsLayoutTool.components(original)
            fun hidden(id: Int): Boolean {
                val bytes = changed.getValue(id)
                return bytes[InterfaceGeometryTool.geometryOffset(bytes) + 14].toInt() and 1 == 1
            }
            assertTrue(hidden(44) && hidden(47), "pet growth/hunger icons")
            // Each frame encloses its icon, and the two frames do not touch.
            assertEquals(listOf(119, 190, 27, 27), InterfaceGeometryTool.read(changed.getValue(5)).toList())
            assertEquals(listOf(149, 190, 27, 27), InterfaceGeometryTool.read(changed.getValue(7)).toList())
            assertEquals(listOf(120, 191, 25, 25), InterfaceGeometryTool.read(changed.getValue(52)).toList())
            assertEquals(listOf(150, 191, 25, 25), InterfaceGeometryTool.read(changed.getValue(70)).toList())
            for (id in 5..8) assertFalse(hidden(id), "frame $id")
            val empty = changed.getValue(gg.rsmod.game.model.FollowerDetailsWidgets.NO_FOLLOWER)
            assertTrue(hidden(gg.rsmod.game.model.FollowerDetailsWidgets.NO_FOLLOWER))
            assertTrue(String(empty, Charsets.ISO_8859_1).contains("You don't have a follower."))
            assertEquals(listOf(29, 180, 144, 4), InterfaceGeometryTool.read(changed.getValue(85)).toList())
            assertEquals(listOf(-144, 0, 144, 4), InterfaceGeometryTool.read(changed.getValue(gg.rsmod.game.model.FollowerDetailsWidgets.SPECIAL_FILL)).toList())
            // A re-run on the migrated cache produces the same bytes (idempotent apply).
            val again = FollowerDetailsLayoutTool.components(original + changed)
            for ((id, bytes) in changed) assertEquals(bytes.toList(), again.getValue(id).toList(), "component $id")
        }
    }

    @Test
    fun `the shared special script changes the panel target without resizing the orb`() {
        withCache { cache ->
            val original = requireNotNull(cache.data(12, 606, 0))
            val patched = FollowerDetailsLayoutTool.specialScript(original)
            val before = ClientScriptEditor.decode(original)
            val after = ClientScriptEditor.decode(patched)
            assertEquals(34, after.code[5].int)
            before.code[5].int = 34
            assertEquals(before.encode().toList(), after.encode().toList())
        }
    }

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
