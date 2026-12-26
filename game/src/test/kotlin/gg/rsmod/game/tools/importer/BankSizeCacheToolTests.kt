package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.file.Paths

/** TIERS-2612: the four bank scripts take 800 slots, every branch stays where it was, and a second run changes nothing. */
class BankSizeCacheToolTests {
    @Test
    fun `the real bank scripts patch in place`() {
        val library = CacheLibrary(System.getenv("RSPS_TEST_CACHE") ?: Paths.get("..", "data", "cache").toString())
        try {
            BankSizeCacheTool.SCRIPTS.forEach { (id, changes) ->
                val current = library.data(12, id, 0)!!
                val patched = BankSizeCacheTool.patch(id, current)
                assertEquals("script $id keeps its length", current.size, patched.size)
                val before = ProductionTabClientScriptPatchTool.decode(current)
                val after = ProductionTabClientScriptPatchTool.decode(patched)
                changes.forEach { (i, c) -> assertEquals("script $id [$i]", c.new, after[i].opcode to after[i].intOperand) }
                after.indices.filter { it !in changes.keys }.forEach { assertEquals("script $id [$it]", before[it], after[it]) }
                assertArrayEquals("script $id patched twice", patched, BankSizeCacheTool.patch(id, patched))
            }
            assertArrayEquals(byteArrayOf(2, 3, 32, 0), BankSizeCacheTool.inventory(800))
            assertArrayEquals(byteArrayOf(2, 2, 4, 0), BankSizeCacheTool.inventory(516))
        } finally {
            library.close()
        }
    }
}
