package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class SpellbookTabIconCacheToolTests {
    @Test
    fun `updates just the two graphic assignments and keeps the original script offsets`() {
        val library = CacheLibrary("../data/cache")
        val original = try {
            assertNotNull(library.data(12, 1766, 0))
        } finally {
            library.close()
        }
        val patched = SpellbookTabIconCacheTool.patch(original)
        val before = ProductionTabClientScriptPatchTool.decode(original)
        val after = ProductionTabClientScriptPatchTool.decode(patched)
        assertEquals(original.size, patched.size)
        assertEquals(before.size, after.size)
        val replaced = after.indices.filter { after[it].opcode == 40 && after[it].intOperand == SpellbookTabIconCacheTool.ICON_PROCEDURE }
        assertEquals(listOf(427, 430), replaced)
        assertEquals(listOf((548 shl 16) or 145, (746 shl 16) or 30), replaced.map { after[it + 1].intOperand })
        assertEquals(before.filterIndexed { i, _ -> i !in replaced }, after.filterIndexed { i, _ -> i !in replaced })
        assertContentEquals(patched, SpellbookTabIconCacheTool.patch(patched))
    }

    @Test
    fun `procedure selects the three sprite IDs with a standard fallback`() {
        val tool = SpellbookTabIconCacheTool
        val script = ClientScriptEditor.decode(tool.iconProcedure())
        val code = script.code
        assertEquals(0, script.intArgs)
        assertEquals(listOf(357, 357), code.filter { it.opcode == 25 }.map { it.int })
        assertEquals(listOf(1, 2), listOf(1, 4).map { code[it].int })
        assertEquals(tool.ANCIENT_SPRITE, code[2].target?.int)
        assertEquals(tool.LUNAR_SPRITE, code[5].target?.int)
        assertEquals(tool.STANDARD_SPRITE, code[6].int)
        assertEquals(listOf(7, 9, 11), code.indices.filter { code[it].opcode == ClientScriptEditor.RETURN })
    }
}
