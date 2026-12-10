package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FollowerDetailsLayoutToolTests {
    @Test
    fun `moves the real buttons with their options and hooks intact`() {
        withCache { cache ->
            val original = (0..75).associateWith { requireNotNull(cache.data(3, 662, it)) }
            val changed = FollowerDetailsLayoutTool.components(original)
            val bounds = mapOf(
                49 to listOf(26, 94, 32, 32),
                51 to listOf(132, 194, 22, 22),
                65 to listOf(0, 0, 32, 34),
                67 to listOf(144, 94, 32, 32),
                69 to listOf(156, 194, 22, 22),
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
            assertEquals(listOf(752), InterfaceHookProbeTool.componentHooks(original.getValue(43))["onVarTransmit"])
            assertNull(InterfaceHookProbeTool.componentHooks(changed.getValue(43))["onVarTransmit"])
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
