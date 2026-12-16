package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * N32 (Onderzoeker A5 10-16: 215 imported OSRS meshes still hid detail faces behind the cloth - the A5 lift could not move a face
 * that shares a vertex with the cloth). Class guard over every imported OSRS item mesh in both caches: nothing left to lift.
 */
class OsrsDecalLiftCacheTests {
    /** A cloth quad (priority 0) at z=0 and an emblem triangle (priority 5) 4 units behind it, sharing one cloth vertex. */
    private fun clothWithSharedEmblem(): ModelData {
        val m = ModelData(5, 3, 0)
        val xs = intArrayOf(0, 20, 20, 0, 10)
        val ys = intArrayOf(0, 0, 20, 20, 10)
        val zs = intArrayOf(0, 0, 0, 0, -4)
        xs.copyInto(m.vertexX); ys.copyInto(m.vertexY); zs.copyInto(m.vertexZ)
        intArrayOf(0, 0, 4).copyInto(m.faceA); intArrayOf(1, 2, 1).copyInto(m.faceB); intArrayOf(2, 3, 2).copyInto(m.faceC)
        m.facePriority = byteArrayOf(0, 0, 5)
        m.vertexLabel = intArrayOf(1, 1, 1, 1, 2)
        return m
    }

    @Test
    fun `a detail face sharing a vertex with the cloth gets its own copy and comes in front, the cloth stays`() {
        val m = clothWithSharedEmblem()
        assertNull(OsrsDecalLiftTool.lift(clothWithSharedEmblem()), "the 10-11 lift could not move it (shared vertices 1 and 2)")
        val (out, lift) = assertNotNull(OsrsDecalLiftTool.liftAll(m))
        assertEquals(1, lift.faces)
        assertEquals(7, out.vertexCount, "vertices 1 and 2 copied for the emblem")
        assertEquals(listOf(0, 0, 0, 0), (0..3).map { out.vertexZ[it] }, "the cloth never moves")
        val emblem = intArrayOf(out.faceA[2], out.faceB[2], out.faceC[2])
        assertTrue(emblem.sumOf { out.vertexZ[it] } / 3.0 >= OsrsDecalLiftTool.CLEARANCE, "the emblem's centre is in front of the cloth")
        assertEquals(listOf(1, 1), emblem.filter { it >= 5 }.map { out.vertexLabel!![it] }, "copies keep the label of the vertex they copy")
        assertNull(OsrsDecalLiftTool.liftAll(out), "a second lift finds nothing")
    }

    /** A floor quad (priority 2) with a painted triangle (priority 3) at [height] above its plane; [colour] of that triangle. */
    private fun floorWithDecal(
        height: Int,
        colour: Short,
    ): ModelData {
        val m = ModelData(7, 3, 0)
        intArrayOf(0, 64, 64, 0, 20, 40, 30).copyInto(m.vertexX)
        intArrayOf(0, 0, 64, 64, 20, 20, 40).copyInto(m.vertexY)
        intArrayOf(0, 0, 0, 0, height, height, height).copyInto(m.vertexZ)
        intArrayOf(0, 0, 4).copyInto(m.faceA); intArrayOf(1, 2, 5).copyInto(m.faceB); intArrayOf(2, 3, 6).copyInto(m.faceC)
        shortArrayOf(100, 100, colour).copyInto(m.faceColour)
        m.facePriority = byteArrayOf(2, 2, 3)
        return m
    }

    @Test
    fun `a map object's detail in exactly the plane of its floor comes two units forward and the floor stays`() {
        val (out, lift) = assertNotNull(OsrsDecalLiftTool.liftAll(floorWithDecal(0, 900), OsrsDecalLiftTool.LOC_RULE))
        assertEquals(1, lift.faces)
        assertEquals(listOf(0, 0, 0, 0, 2, 2, 2), out.vertexZ.toList())
        assertNull(OsrsDecalLiftTool.liftAll(out, OsrsDecalLiftTool.LOC_RULE), "a second run finds nothing")
    }

    @Test
    fun `the map object rule leaves faces alone that do not share a plane, look the same or are invisible`() {
        assertNull(OsrsDecalLiftTool.liftAll(floorWithDecal(1, 900), OsrsDecalLiftTool.LOC_RULE), "already in front")
        assertNull(OsrsDecalLiftTool.liftAll(floorWithDecal(-5, 900), OsrsDecalLiftTool.LOC_RULE), "five units below: shape, not a shared plane")
        assertNull(OsrsDecalLiftTool.liftAll(floorWithDecal(0, 100), OsrsDecalLiftTool.LOC_RULE), "same colour: nothing to see")
        val hull = floorWithDecal(0, 900).also { it.faceAlpha = byteArrayOf(0, 0, 254.toByte()) }
        assertNull(OsrsDecalLiftTool.liftAll(hull, OsrsDecalLiftTool.LOC_RULE), "invisible hull face")
    }

    @Test
    fun `no imported OSRS item mesh still hides a liftable detail face`() {
        val models = OsrsDecalLiftTool.importedModels()
        assertTrue(models.size >= 1400, "read ${models.size} imported meshes")
        for (cache in OsrsItemImportTool.TARGETS.filter { File(it).isDirectory }) {
            val library = CacheLibrary(cache)
            try {
                val hidden =
                    // DECAL-LIFT-ROOD: brede modellen (> 65535) staan in archief 37 -> ModelArchive.read; KEEP_PURE = bewust zonder lift.
                    (models - OsrsDecalLiftTool.KEEP_PURE).filter { id ->
                        val bytes = ModelArchive.read(library, id) ?: return@filter false
                        val model = runCatching { Rev667ModelDecoder.decode(bytes) }.getOrNull() ?: return@filter false
                        Rev667ModelEncoder.encode(model).contentEquals(bytes) && OsrsDecalLiftTool.liftAll(model) != null
                    }
                assertTrue(hidden.isEmpty(), "$cache: ${hidden.size} meshes hide detail faces: ${hidden.take(20)}")
            } finally {
                library.close()
            }
        }
    }
}
