package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class SpellbookTabIconLayoutToolTests {
    private fun script722(): ByteArray {
        val library = CacheLibrary("../data/cache")
        return try {
            assertNotNull(library.data(12, SpellbookTabIconLayoutTool.LAYOUT_SCRIPT_ID, 0))
        } finally {
            library.close()
        }
    }

    /** cc_setposition(x, y, 2, 2) on [component]: the instruction indexes of x and y, in script order. */
    private fun positions(decoded: List<ProductionTabClientScriptPatchTool.Instruction>, component: Int) =
        decoded.indices.filter { decoded[it].intOperand == component && it >= 4 }.map { it - 4 to it - 3 }

    @Test
    fun `the magic icon is centred on its tab like the Deadman icon in both layouts`() {
        val patched = SpellbookTabIconLayoutTool.patch(script722())
        val after = ProductionTabClientScriptPatchTool.decode(patched)
        val magic = positions(after, SpellbookTabIconLayoutTool.ICON).map { (x, y) -> after[x].intOperand!! to after[y].intOperand!! }
        val deadman = positions(after, (746 shl 16) or 26).map { (x, y) -> after[x].intOperand!! to after[y].intOperand!! }
        val magicButton = positions(after, (746 shl 16) or 46).map { (x, y) -> after[x].intOperand!! to after[y].intOperand!! }
        val deadmanButton = positions(after, (746 shl 16) or 42).map { (x, y) -> after[x].intOperand!! to after[y].intOperand!! }
        assertEquals(listOf(-1 to 38, 239 to 1), magic)
        // icon offset from its button is the same for magic and Deadman, in the two-row and the one-row layout
        assertEquals(
            deadman.zip(deadmanButton).map { (i, b) -> i.first - b.first to i.second - b.second },
            magic.zip(magicButton).map { (i, b) -> i.first - b.first to i.second - b.second },
        )
    }

    @Test
    fun `only the four position operands change and the patch is idempotent`() {
        val original = script722()
        val patched = SpellbookTabIconLayoutTool.patch(original)
        assertEquals(original.size, patched.size)
        val before = ProductionTabClientScriptPatchTool.decode(original)
        val after = ProductionTabClientScriptPatchTool.decode(patched)
        assertEquals(before.size, after.size)
        val changed = before.indices.filter { before[it] != after[it] }
        // before the apply: exactly the four operands; on an already patched cache: nothing
        assertEquals(true, changed.isEmpty() || changed == SpellbookTabIconLayoutTool.LAYOUT_POSITIONS.keys.sorted(), "changed: $changed")
        changed.forEach { assertEquals(before[it].opcode, after[it].opcode) }
        assertContentEquals(patched, SpellbookTabIconLayoutTool.patch(patched))
    }
}
