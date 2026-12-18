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
    fun `the four tabs fill the pane 2 px apart with the icon centred`() {
        val q = N108InterfaceImportTool.Q
        assertEquals(listOf(1, 49, 96, 144), q.TAB_X.toList())
        assertEquals(listOf(46, 45, 46, 45), q.TAB_W.toList())
        (1 until 4).forEach { assertEquals(2, q.TAB_X[it] - (q.TAB_X[it - 1] + q.TAB_W[it - 1])) }
        assertEquals(189, q.TAB_X.last() + q.TAB_W.last())
        assertEquals(22, q.TAB_Y + q.TAB_H)
        assertEquals(q.TAB_Y + q.TAB_H, q.BOX_Y)
        assertEquals(260, q.BOX_Y + q.BOX_H)
        assertEquals(q.PIECE_H, q.TAB_H)
        assertEquals(listOf(14, 13, 14, 13), q.TAB_W.map { q.iconX(it) })
        assertEquals(2, q.ICON_Y)
        assertEquals(listOf(tool.TAB_OFF_46, tool.TAB_OFF_45), listOf(tool.tabOff(46), tool.tabOff(45)))
    }

    @Test
    fun `owner 18-12 the Deadman tab is on the right - Drops, Quests, Diaries, Deadman`() {
        val q = N108InterfaceImportTool.Q
        // tab index 0 Deadman, 1 Drops, 2 Quests, 3 Diaries
        assertEquals(listOf(144, 1, 49, 96), (0 until 4).map { q.x(it) })
        assertEquals(listOf(45, 46, 45, 46), (0 until 4).map { q.w(it) })
        assertEquals((0 until 4).toSet(), q.PLACE.toSet())
    }
}
