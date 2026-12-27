package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import gg.rsmod.game.fs.def.ItemDef
import io.netty.buffer.Unpooled
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** SPELER-20261225-26: the gloves from OSRS get the piece of wrist the rev-667 sleeve does not have. */
class WristFillToolTests {
    private fun <T> cache(block: (CacheLibrary) -> T): T {
        val library = CacheLibrary(RspsPaths.data("cache"))
        return try { block(library) } finally { library.close() }
    }

    private fun item(library: CacheLibrary, id: Int) = library.data(19, id ushr 8, id and 0xFF)!!

    private fun def(bytes: ByteArray) = ItemDef(0).also { it.decode(Unpooled.wrappedBuffer(bytes)) }

    @Test
    fun `every face of a wrist looks outwards and the model survives encoding`() {
        for (woman in listOf(true, false)) {
            val m = WristFillTool.wrist(woman, 16)
            assertEquals(setOf(19, 22, 27, 28), m.vertexLabel!!.toSet())
            for (f in 0 until m.faceCount) {
                val (a, b, c) = listOf(m.faceA[f], m.faceB[f], m.faceC[f])
                val p = listOf(b, c).map { listOf(m.vertexX[it] - m.vertexX[a], m.vertexY[it] - m.vertexY[a], m.vertexZ[it] - m.vertexZ[a]) }
                val nx = p[0][1] * p[1][2] - p[0][2] * p[1][1]
                val nz = p[0][0] * p[1][1] - p[0][1] * p[1][0]
                // The axis of the tube at the height of this face: the centre of the eight points of each ring it touches.
                val rings = listOf(a, b, c).map { it / 8 }
                val cx = rings.map { r -> (0 until 8).sumOf { m.vertexX[r * 8 + it] } / 8.0 }.average()
                val cz = rings.map { r -> (0 until 8).sumOf { m.vertexZ[r * 8 + it] } / 8.0 }.average()
                val x = listOf(a, b, c).sumOf { m.vertexX[it] } / 3.0 - cx
                val z = listOf(a, b, c).sumOf { m.vertexZ[it] } / 3.0 - cz
                assertTrue(nx * x + nz * z > 0, "woman=$woman face $f looks inwards")
            }
            val read = Rev667ModelDecoder.decode(Rev667ModelEncoder.encode(m))
            assertEquals(m.vertexX.toList(), read.vertexX.toList())
            assertEquals(m.vertexLabel!!.toList(), read.vertexLabel!!.toList())
        }
    }

    @Test
    fun `every glove gets a wrist in its free second slot and a second run changes nothing`() = cache { library ->
        assertEquals(39, WristFillTool.GLOVES.size)
        for (id in WristFillTool.GLOVES.keys) {
            val before = item(library, id)
            val once = WristFillTool.fill(id, before)
            val slots = WristFillTool.slots(id)
            assertTrue(def(before).maleSecondModel in setOf(-1, slots[24]) && def(before).femaleSecondModel in setOf(-1, slots[26]), "$id already has a second model")
            assertEquals(slots[24] ?: -1, def(once).maleSecondModel, "$id man")
            assertEquals(slots[26], def(once).femaleSecondModel, "$id woman")
            assertContentEquals(once, WristFillTool.fill(id, once))
        }
    }

    @Test
    fun `the man wears his own Void knight gloves (or)`() = cache { library ->
        for (id in listOf(26108, 26116)) assertEquals(def(item(library, 8842)).maleWornModel, def(WristFillTool.fill(id, item(library, id))).maleWornModel)
    }
}
