package gg.rsmod.game.tools.importer

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OlmRockLiftToolTests {
    /** A gravel face and a rock face on the same height that share a corner, and a rock face high above them. */
    private val model =
        ModelData(6, 3, 0).apply {
            intArrayOf(0, 100, 0, 90, 0, 90).copyInto(vertexX)
            intArrayOf(0, 0, 0, 0, -200, -200).copyInto(vertexY)
            intArrayOf(0, 0, 100, 90, 0, 90).copyInto(vertexZ)
            intArrayOf(0, 1, 3).copyInto(faceA)
            intArrayOf(1, 2, 4).copyInto(faceB)
            intArrayOf(2, 3, 5).copyInto(faceC)
            shortArrayOf(27819, 28950, 29070).copyInto(faceColour)
        }

    @Test
    fun `the rock comes up and the gravel stays flat`() {
        val out = assertNotNullModel(OlmRockLiftTool.lifted(model))
        fun heights(f: Int) = listOf(out.faceA[f], out.faceB[f], out.faceC[f]).map { out.vertexY[it] }
        assertEquals(listOf(0, 0, 0), heights(0))
        assertEquals(listOf(-10, -10, -10), heights(1))
        assertEquals(listOf(-10, -200, -200), heights(2))
        assertContentEquals(model.vertexX, out.vertexX.copyOf(6))
        assertNull(OlmRockLiftTool.lifted(out), "a second run changes nothing")
    }

    private fun assertNotNullModel(m: ModelData?) = kotlin.test.assertNotNull(m)
}
