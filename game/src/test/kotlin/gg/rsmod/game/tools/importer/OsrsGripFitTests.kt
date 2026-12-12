package gg.rsmod.game.tools.importer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Owner 2026-12-12 "de osrs wapens houdt me character niet goed": an imported weapon or shield sits in the 667 hand of both genders. */
class OsrsGripFitTests {
    private fun mesh(vararg points: Pair<Int, Int>): ModelData {
        val model = ModelData(vertexCount = points.size, faceCount = 0, texSpaceCount = 0)
        points.forEachIndexed { i, (_, x) -> model.vertexX[i] = x }
        model.vertexLabel = points.map { it.first }.toIntArray()
        return model
    }

    @Test
    fun `a shared mesh with the OSRS female byte gets exactly the rev 667 offsets`() {
        val sword = mesh(50 to -140, 50 to -120)
        assertEquals(listOf<Byte>(3, -11, 6), OsrsGripFit.femaleOffset(3, 6, sword, sword)!!.toList())
        val shield = mesh(161 to 120, 161 to 160)
        assertEquals(listOf<Byte>(-3, -11, 6), OsrsGripFit.femaleOffset(5, 6, shield, shield)!!.toList())
    }

    @Test
    fun `a female mesh that is already further inwards is not moved inwards twice`() {
        assertEquals(listOf<Byte>(0, -17, 6), OsrsGripFit.femaleOffset(3, 0, mesh(50 to -132), mesh(50 to -116))!!.toList())
        assertEquals(listOf<Byte>(1, -17, 6), OsrsGripFit.femaleOffset(3, 0, mesh(27 to -132), mesh(27 to -124))!!.toList())
        assertEquals(listOf<Byte>(-1, -17, 6), OsrsGripFit.femaleOffset(5, 0, mesh(161 to 132), mesh(161 to 124))!!.toList())
    }

    @Test
    fun `claws have no sideways offset and other slots keep the OSRS byte`() {
        val claws = mesh(50 to -140, 161 to 140)
        assertEquals(listOf<Byte>(0, -11, 6), OsrsGripFit.femaleOffset(3, 6, claws, claws)!!.toList())
        assertNull(OsrsGripFit.femaleOffset(1, 6, claws, claws))
        assertNull(OsrsGripFit.femaleOffset(3, 6, mesh(8 to 0), mesh(8 to 0)))
    }

    @Test
    fun `the repair tool moves a hand-label weapon there and back`() {
        val bow = mesh(27 to -100, 70 to -100, 28 to 100)
        OsrsGripTool.moved(bow, back = false)
        assertEquals(listOf(-104, -100, 104), bow.vertexX.toList())
        assertEquals(listOf(58, 0, 58), bow.vertexY.toList())
        OsrsGripTool.moved(bow, back = true)
        assertEquals(listOf(0, 0, 0), bow.vertexY.toList())
        assertNull(OsrsGripTool.moved(mesh(50 to 1), back = false))
    }
}
