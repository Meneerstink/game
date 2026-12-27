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
                        // A mesh this encoder does not write (version 15) is never lifted by the tool either.
                        runCatching { Rev667ModelEncoder.encode(model) }.getOrNull()?.contentEquals(bytes) == true && OsrsDecalLiftTool.liftAll(model) != null
                    }
                assertTrue(hidden.isEmpty(), "$cache: ${hidden.size} meshes hide detail faces: ${hidden.take(20)}")
            } finally {
                library.close()
            }
        }
    }

    /** CAPE-ICOON-ZAMMY-MA2-1812: the worn imbued god capes (version 13 = fine units): Saradomin, Guthix, Zamorak, male + female. */
    private val wornImbuedGodCapes = listOf(33582, 33590, 33760, 33765, 33792, 33794)

    @Test
    fun `a worn fine-unit emblem one unit in front of the cloth comes eight units forward and the cloth stays`() {
        // Make the emblem a sheet of its own (no shared vertex), 1 unit in front: the item rule calls that shown.
        val sheet = ModelData(7, 3, 0)
        intArrayOf(0, 20, 20, 0, 5, 15, 10).copyInto(sheet.vertexX)
        intArrayOf(0, 0, 20, 20, 5, 5, 15).copyInto(sheet.vertexY)
        intArrayOf(0, 0, 0, 0, 1, 1, 1).copyInto(sheet.vertexZ)
        intArrayOf(0, 0, 4).copyInto(sheet.faceA); intArrayOf(1, 2, 5).copyInto(sheet.faceB); intArrayOf(2, 3, 6).copyInto(sheet.faceC)
        sheet.facePriority = byteArrayOf(0, 0, 6)
        assertNull(OsrsDecalLiftTool.liftAll(sheet), "item rule: 1 unit in front counts as shown")
        val (out, lift) = assertNotNull(OsrsDecalLiftTool.liftAll(sheet, OsrsDecalLiftTool.wornRule()))
        assertEquals(1, lift.faces)
        assertEquals(listOf(0, 0, 0, 0), (0..3).map { out.vertexZ[it] }, "the cloth never moves")
        assertTrue((4..6).all { out.vertexZ[it] >= OsrsDecalLiftTool.WORN_CLEARANCE }, "emblem ${(4..6).map { out.vertexZ[it] }}")
        assertNull(OsrsDecalLiftTool.liftAll(out, OsrsDecalLiftTool.wornRule()), "a second run finds nothing")
    }

    @Test
    fun `a sheet over a bump in the cloth comes free over its whole face and the cloth stays`() {
        // The cloth is a ridge (6 high) under one large emblem face whose centre is in front but whose edge runs through the ridge.
        val m = ModelData(9, 4, 0)
        intArrayOf(0, 0, 10, 10, 40, 40, 2, 38, 2).copyInto(m.vertexX)
        intArrayOf(0, 40, 0, 40, 0, 40, 4, 4, 36).copyInto(m.vertexY)
        intArrayOf(0, 0, 6, 6, 0, 0, 2, 2, 2).copyInto(m.vertexZ)
        intArrayOf(0, 1, 2, 3).copyInto(m.faceA); intArrayOf(2, 2, 4, 4).copyInto(m.faceB); intArrayOf(1, 3, 3, 5).copyInto(m.faceC)
        val withEmblem = ModelData(9, 5, 0)
        m.vertexX.copyInto(withEmblem.vertexX); m.vertexY.copyInto(withEmblem.vertexY); m.vertexZ.copyInto(withEmblem.vertexZ)
        m.faceA.copyInto(withEmblem.faceA); m.faceB.copyInto(withEmblem.faceB); m.faceC.copyInto(withEmblem.faceC)
        withEmblem.faceA[4] = 6; withEmblem.faceB[4] = 7; withEmblem.faceC[4] = 8
        withEmblem.facePriority = byteArrayOf(5, 5, 5, 5, 6)
        val (out, lift) = assertNotNull(OsrsDecalLiftTool.liftSheet(withEmblem))
        assertEquals(1, lift.faces)
        assertEquals((0..5).map { m.vertexZ[it] }, (0..5).map { out.vertexZ[it] }, "the cloth never moves")
        assertTrue((6..8).all { out.vertexZ[it] >= 13 }, "clear of the ridge: ${(6..8).map { out.vertexZ[it] }}")
        assertNull(OsrsDecalLiftTool.liftSheet(out), "a second run finds nothing")

        // CAPE-EMBLEEM-STEEKT-UIT-2512: laid on the cloth the picture follows the ridge instead of floating over it as one flat sheet.
        val fitted = assertNotNull(OsrsDecalLiftTool.fitSheet(withEmblem))
        val top = fitted.facePriority!!.maxOrNull()!!
        val skull = (0 until fitted.faceCount).filter { fitted.facePriority!![it] == top }
        assertTrue(skull.size > 1, "cut along the faces of the cloth")
        assertEquals(4, fitted.faceCount - skull.size, "the cloth keeps its own faces")
        assertNull(OsrsDecalLiftTool.liftSheet(fitted, 3.0), "nowhere inside the cloth")
        val highest = skull.flatMap { listOf(fitted.faceA[it], fitted.faceB[it], fitted.faceC[it]) }.maxOf { fitted.vertexZ[it] }
        assertTrue(highest <= (0..5).maxOf { m.vertexZ[it] } + 8, "never further out than the ridge itself + the small gap: $highest")

        // SPELER-20261226-16: draped over the cloth it is one piece (its small faces share their corners), clear of the ridge.
        val draped = assertNotNull(OsrsDecalLiftTool.drapeSheet(withEmblem))
        val emblem = (0 until draped.faceCount).filter { draped.facePriority!![it] == draped.facePriority!!.maxOrNull()!! }
        val corners = emblem.flatMap { listOf(draped.faceA[it], draped.faceB[it], draped.faceC[it]) }
        assertTrue(draped.faceCount - emblem.size >= 4, "the cloth under it is cut finer, never less")
        assertNull(OsrsDecalLiftTool.liftSheet(draped, 3.0), "nowhere inside the cloth")
        assertTrue(emblem.size == 1 || corners.toSet().size < corners.size, "the pieces hang together")
        assertEquals(corners.toSet().size, corners.map { Triple(draped.vertexX[it], draped.vertexY[it], draped.vertexZ[it]) }.toSet().size, "no corner twice: no slit")
        assertTrue(corners.maxOf { draped.vertexZ[it] } <= (0..5).maxOf { m.vertexZ[it] } + 12, "close to the cloth")
    }

    /** How far the emblem (top priority) hangs behind the back of the cape at least: at its corners and the middle of its faces, straight back. */
    private fun smallestGap(m: ModelData): Double {
        val pr = m.facePriority!!; val top = pr.maxOrNull()!!
        fun corners(f: Int) = listOf(m.faceA[f], m.faceB[f], m.faceC[f]).map { doubleArrayOf(m.vertexX[it].toDouble(), m.vertexY[it].toDouble(), m.vertexZ[it].toDouble()) }
        val cloth = (0 until m.faceCount).filter { pr[it] < top }.map(::corners)
        return (0 until m.faceCount).filter { pr[it] == top }.flatMap { f -> corners(f).let { t -> t + DoubleArray(3) { k -> t.sumOf { it[k] } / 3 } } }.minOf { p ->
            p[2] - (cloth.mapNotNull { (a, b, c) ->
                val d = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1])
                val s = ((p[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (p[1] - a[1])) / d
                val t = ((b[0] - a[0]) * (p[1] - a[1]) - (p[0] - a[0]) * (b[1] - a[1])) / d
                (a[2] + s * (b[2] - a[2]) + t * (c[2] - a[2])).takeIf { d != 0.0 && s >= 0 && t >= 0 && s + t <= 1 }
            }.maxOrNull() ?: -1000.0)
        }
    }

    /** SPELER-20261225-9/-10: the worn Deadman imbued capes (Guthix, Zamorak, Saradomin, ancient share them): male, female. */
    @Test
    fun `the emblem of the worn imbued capes is nowhere inside the cape in both caches`() {
        for (cache in OsrsItemImportTool.TARGETS.filter { File(it).isDirectory }) {
            val library = CacheLibrary(cache)
            try {
                val gap = listOf(66789, 66790, 66081, 66082, 33760, 33765, 33792, 33794).associateWith { smallestGap(Rev667ModelDecoder.decode(assertNotNull(ModelArchive.read(library, it), "model $it"))) }
                assertTrue(gap.values.all { it >= 3.0 }, "$cache: the cape comes through the emblem $gap - run OsrsDecalLiftTool apply-drape")
            } finally {
                library.close()
            }
        }
    }

    @Test
    fun `the worn imbued god capes keep their emblem well in front of the cloth in both caches`() {
        for (cache in OsrsItemImportTool.TARGETS.filter { File(it).isDirectory }) {
            val library = CacheLibrary(cache)
            try {
                val thin =
                    wornImbuedGodCapes.filter { id ->
                        val model = Rev667ModelDecoder.decode(assertNotNull(ModelArchive.read(library, id), "model $id"))
                        OsrsDecalLiftTool.liftAll(model, OsrsDecalLiftTool.wornRule()) != null
                    }
                assertTrue(thin.isEmpty(), "$cache: emblem too close to (or behind) the cape in $thin - run OsrsDecalLiftTool apply-worn")
            } finally {
                library.close()
            }
        }
    }
}
