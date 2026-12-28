package gg.rsmod.game.tools.importer

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class GroundHeightToolTests {
    /** width 2, no collision, terminator */
    private val plain = byteArrayOf(14, 2, 17, 0)

    @Test
    fun `a stair without a stand height gets one before the terminator`() {
        val out = GroundHeightTool.withStandHeight(1, plain, 57)
        assertContentEquals(byteArrayOf(14, 2, 17, 167.toByte(), 0, 57, 0), out)
        assertEquals(57, GroundHeightTool.standHeight(1, out))
    }

    @Test
    fun `an existing stand height is replaced in place`() {
        val out = GroundHeightTool.withStandHeight(1, byteArrayOf(167.toByte(), 1, 20, 14, 167.toByte(), 0), 40)
        assertContentEquals(byteArrayOf(167.toByte(), 0, 40, 14, 167.toByte(), 0), out)
    }

    @Test
    fun `the last state of a changing object is repeated`() {
        val bin = byteArrayOf(77, -1, -1, 2, 183.toByte(), 1, 0, 5, 0, 6, 17, 0)
        assertContentEquals(byteArrayOf(77, -1, -1, 2, 183.toByte(), 3, 0, 5, 0, 6, 0, 6, 0, 6, 17, 0), GroundHeightTool.withStates(1, bin, 4))
    }

    @Test
    fun `no opcode means zero`() = assertEquals(0, GroundHeightTool.standHeight(1, plain))
}
