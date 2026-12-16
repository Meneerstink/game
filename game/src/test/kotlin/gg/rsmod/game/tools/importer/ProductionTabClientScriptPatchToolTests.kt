package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * [ProductionTabClientScriptPatchTool] against the real game cache, read-only: the patch touches only the
 * four spare-tab instructions of clientscript 1766, keeps the instruction count, decodes cleanly and is
 * idempotent. The approved tab design of 2026-12-11 (ClanAccountPolishTool) gave this button another icon and label since,
 * so the test first puts the spare tab's original operands back.
 */
class ProductionTabClientScriptPatchToolTests {
    private fun script(): ByteArray {
        val library = CacheLibrary(Paths.get("..", "data", "cache").toFile().toString())
        return try {
            spareTab(assertNotNull(library.data(ProductionTabClientScriptPatchTool.CLIENTSCRIPT_INDEX, ProductionTabClientScriptPatchTool.SCRIPT_ID, 0)))
        } finally {
            library.close()
        }
    }

    /** The script as it was before this tool: the Production sprite and label on both panes. */
    private fun spareTab(current: ByteArray): ByteArray {
        val editor = ClientScriptEditor.decode(current)
        listOf(460, 463).forEach { editor.code[it].int = ProductionTabClientScriptPatchTool.OLD_SPRITE }
        listOf(467, 471).forEach { i ->
            val old = editor.code[i]
            assertEquals(3, old.opcode, "instruction $i is not the tab's label")
            editor.code[i] = ClientScriptEditor.Ins(3, string = ProductionTabClientScriptPatchTool.OLD_LABEL)
            editor.retarget(old, editor.code[i])
        }
        return editor.encode()
    }

    @Test
    fun `patch swaps only the spare-tab sprite and label and is idempotent`() {
        val current = script()
        val before = ProductionTabClientScriptPatchTool.decode(current)
        val patched = ProductionTabClientScriptPatchTool.patch(current)
        val after = ProductionTabClientScriptPatchTool.decode(patched)

        assertEquals(before.size, after.size)
        assertEquals(ProductionTabClientScriptPatchTool.NEW_SPRITE, after[460].intOperand)
        assertEquals(ProductionTabClientScriptPatchTool.NEW_SPRITE, after[463].intOperand)
        assertEquals(ProductionTabClientScriptPatchTool.NEW_LABEL, after[467].stringOperand)
        assertEquals(ProductionTabClientScriptPatchTool.NEW_LABEL, after[471].stringOperand)

        val changed = before.indices.filter { i ->
            before[i].opcode != after[i].opcode || before[i].intOperand != after[i].intOperand || before[i].stringOperand != after[i].stringOperand
        }
        assertEquals(listOf(460, 463, 467, 471), changed)

        assertContentEquals(patched, ProductionTabClientScriptPatchTool.patch(patched))
    }
}
