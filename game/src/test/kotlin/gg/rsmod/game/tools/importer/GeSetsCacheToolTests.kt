package gg.rsmod.game.tools.importer

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** GE-SETS-3112: the two enums of the item sets window grow at the end and nothing that was in them moves. */
class GeSetsCacheToolTests {
    private fun int(v: Int) = byteArrayOf((v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte())

    private fun roster(vararg ids: Int): ByteArray =
        byteArrayOf(1, 'i'.code.toByte(), 2, 'O'.code.toByte(), 8, 0, (ids.size + 1).toByte(), 0, ids.size.toByte()) +
            ids.foldIndexed(ByteArray(0)) { i, all, id -> all + byteArrayOf(0, (i + 1).toByte()) + int(id) } + byteArrayOf(4) + int(11760) + 0

    private fun texts(vararg rows: Pair<Int, String>): ByteArray =
        byteArrayOf(1, 'O'.code.toByte(), 2, 's'.code.toByte(), 5, 0, rows.size.toByte()) +
            rows.fold(ByteArray(0)) { all, (id, text) -> all + int(id) + text.toByteArray() + 0 } + byteArrayOf(3) + "shop_dummy".toByteArray() + 0 + 0

    @Test
    fun `new sets follow the last place and a second run changes nothing`() {
        val edited = GeSetsCacheTool.withSets(roster(11814, 11816), listOf(9668, 26640))
        assertArrayEquals(roster(11814, 11816, 9668, 26640), edited)
        assertArrayEquals(edited, GeSetsCacheTool.withSets(edited, listOf(9668, 26640)))
    }

    @Test
    fun `new texts follow the old ones, the default stays and another text for the same set is refused`() {
        val edited = GeSetsCacheTool.withTexts(texts(11814 to "Bronze."), linkedMapOf(9668 to "Initiate.", 26640 to "Ancestral."))
        assertArrayEquals(texts(11814 to "Bronze.", 9668 to "Initiate.", 26640 to "Ancestral."), edited)
        assertArrayEquals(edited, GeSetsCacheTool.withTexts(edited, mapOf(9668 to "Initiate.")))
        assertThrows(IllegalStateException::class.java) { GeSetsCacheTool.withTexts(edited, mapOf(9668 to "Something else.")) }
    }

    @Test
    fun `every row is one item and names three pieces`() {
        assertEquals(6, GeSetsCacheTool.SETS.size)
        GeSetsCacheTool.SETS.forEach { row ->
            assertTrue(row.name, (row.local == null) != (row.osrs == null))
            assertEquals(row.name, 3, GeSetsCacheTool.text(row).substringAfter("made up of").split(",", " and ").count { it.isNotBlank() })
        }
    }
}
