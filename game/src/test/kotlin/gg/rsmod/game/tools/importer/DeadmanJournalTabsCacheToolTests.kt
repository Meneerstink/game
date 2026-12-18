package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** DMM-TAB-BENDE-1812: the Deadman tab icon tooltip, the tab sprites and the 1171 tab geometry. */
class DeadmanJournalTabsCacheToolTests {
    private val tool = DeadmanJournalTabsCacheTool

    @Test
    fun `tooltip patch changes only the two Quest Journals strings of the Deadman tab button`() {
        val library = CacheLibrary("../data/cache")
        val original = try {
            assertNotNull(library.data(12, 1766, 0))
        } finally {
            library.close()
        }
        val decoded = ClientScriptEditor.decode(original).code
        if (decoded.none { it.toString().contains(tool.OLD_TOOLTIP) }) {
            // The shared cache already carries the patch (applied live): the tool must leave it alone.
            assertContentEquals(original, tool.patchTooltip(original))
            val done = decoded.indices.filter { decoded[it].opcode == 3 && decoded[it].string == tool.NEW_TOOLTIP }
            assertEquals(tool.TOOLTIP_COMPONENTS, done.map { decoded[it + 1].int })
            return
        }
        val patched = tool.patchTooltip(original)
        val before = decoded
        val after = ClientScriptEditor.decode(patched).code
        assertEquals(before.size, after.size)
        val changed = before.indices.filter { before[it].toString() != after[it].toString() }
        assertEquals(2, changed.size, "changed instructions $changed")
        changed.forEach { i ->
            assertEquals(tool.OLD_TOOLTIP, before[i].string)
            assertEquals(tool.NEW_TOOLTIP, after[i].string)
            assertEquals(3, after[i].opcode)
        }
        assertEquals(tool.TOOLTIP_COMPONENTS, changed.map { after[it + 1].int })
        // A re-run is a no-op, byte for byte.
        assertContentEquals(patched, tool.patchTooltip(patched))
    }

    @Test
    fun `every sprite is the size of its component box`() {
        tool.SPRITES.keys.forEach { id ->
            // The repo copy (the tool itself reads RspsPaths.data, the live data dir).
            val img = assertNotNull(ImageIO.read(File("../data/art/dmm-journal/${tool.SPRITES.getValue(id)}.png")))
            assertEquals(tool.SIZES.getValue(id), img.width to img.height, tool.SPRITES.getValue(id))
        }
    }

    @Test
    fun `the four tabs are the OSRS side_journal size with the icon centred`() {
        val q = N108InterfaceImportTool.Q
        assertEquals(listOf(22, 59, 96, 133), q.TAB_X.toList())
        // Centred in the 190 px pane: margins 22 left, 23 right.
        assertTrue(kotlin.math.abs((190 - (q.TAB_X.last() + q.TAB_W)) - q.TAB_X.first()) <= 1)
        assertEquals(37, q.TAB_X[1] - q.TAB_X[0])
        assertEquals(27, q.TAB_Y + q.TAB_H)
        assertEquals(8, q.ICON_X)
        assertEquals(5, q.ICON_Y)
    }
}
