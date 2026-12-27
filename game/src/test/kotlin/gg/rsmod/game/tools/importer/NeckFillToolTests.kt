package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** SPELER-20261226-14 / -15: the bodies from OSRS get the piece of neck the rev-667 head does not have. */
class NeckFillToolTests {
    private fun <T> cache(block: (CacheLibrary) -> T): T {
        val library = CacheLibrary(RspsPaths.data("cache"))
        return try { block(library) } finally { library.close() }
    }

    private fun points(model: ModelData) = (0 until model.vertexCount).map { Triple(model.vertexX[it], model.vertexY[it], model.vertexZ[it]) }

    @Test
    fun `the neck starts on the edge of the 667 torso's own neck, for woman and man`() = cache { library ->
        for ((woman, torso) in listOf(true to 456, false to 292)) {
            val body = Rev667ModelDecoder.decode(ModelArchive.read(library, torso)!!)
            val scale = if (body.version < 13) 4 else 1
            val edge = points(body).map { (x, y, z) -> Triple(x * scale, y * scale, z * scale) }.toSet()
            val neck = NeckFillTool.neck(woman)
            assertTrue(points(neck).take(4).all { it in edge }, "woman=$woman: ${points(neck).take(4)}")
            assertEquals(List(4) { 2 } + List(16) { 8 }, neck.vertexLabel!!.toList())
            val read = Rev667ModelDecoder.decode(Rev667ModelEncoder.encode(neck))
            assertEquals(points(neck), points(read))
            assertEquals(13, read.version)
        }
    }

    @Test
    fun `the robes with bare arms keep them next to the neck`() = cache { library ->
        val arms = Rev667ModelDecoder.decode(ModelArchive.read(library, NeckFillTool.ARMS)!!)
        val both = NeckFillTool.neck(false, arms)
        assertEquals(arms.vertexCount + 20, both.vertexCount)
        assertEquals(arms.faceCount + 28, both.faceCount)
        assertEquals(arms.vertexLabel!!.toList(), both.vertexLabel!!.toList().take(arms.vertexCount))
        assertTrue((0 until both.faceCount).all { both.faceA[it] < both.vertexCount && both.faceB[it] < both.vertexCount && both.faceC[it] < both.vertexCount })
        assertTrue(NeckFillTool.MAN_BODIES_WITH_ARMS.none { it in NeckFillTool.MAN_BODIES })
    }

    @Test
    fun `a filled body has the neck in its third worn slot and a second run changes nothing`() = cache { library ->
        val masori = library.data(19, 22380 ushr 8, 22380 and 0xFF)!!
        val once = NeckFillTool.fill(masori, NeckFillTool.slots(22380))
        assertContentEquals(once, NeckFillTool.fill(once, NeckFillTool.slots(22380)))
        assertEquals(mapOf(78 to NeckFillTool.MAN, 79 to NeckFillTool.WOMAN), NeckFillTool.slots(22380))
        assertEquals(0, once.last().toInt())
        assertContentEquals(masori.copyOf(masori.size - 1), once.copyOf(masori.size - 1))
    }
}
