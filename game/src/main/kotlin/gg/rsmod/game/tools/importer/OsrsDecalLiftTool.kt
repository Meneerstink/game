package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import java.io.File
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Owner A5 2026-10-11 ("the imbued god capes show no emblem when worn"): OSRS paints a model's faces in priority order, so a
 * detail face of a higher priority shows even where it lies a few units BEHIND a lower-priority face facing the same way - the
 * Imbued Saradomin cape's white emblem (8 faces, priority 6) sits 3-10 units inside the blue cape (priority 5). This client's
 * hardware renderers depth-test opaque model faces and order them by priority only for translucent faces (Model_Sub2 sort key),
 * so the cape in front hid the emblem; a few white pixels showed at its edges.
 *
 * The fix is in the mesh, the same picture OSRS paints: every such detail face is lifted just in front of the face that covers
 * it, along its own normal. Only a face is touched that (1) has a higher priority than the covering face, (2) faces the same way
 * (normals within ~25 degrees), (3) lies at most [MAX_DEPTH] units behind it or on it, with its centre over that face, and
 * (4) uses only vertices that no lower-priority face uses (the rest of its own layer moves with it, the covering face never).
 * N32 (2026-10-23): a detail face that shares a vertex with a lower-priority face (215 imported meshes: max capes, Infernal cape,
 * (g) sets, ...) first gets its own copy of that vertex ([liftAll]: same position, label and skinning, one copy per priority
 * layer), so it can come forward while the cloth stays where it is.
 * Run over every OSRS-imported item model (OSRS_IMPORT_MASTER.yml, role model); one [CacheTransaction] over both production
 * caches; running it again changes only what is still hidden (none after a full run).
 *
 * Usage: `java -cp <game lib> gg.rsmod.game.tools.importer.OsrsDecalLiftTool plan|apply [modelId ...]`
 * Map objects ([LOC_RULE]): `plan-loc|apply-loc <file with model ids>`
 */
object OsrsDecalLiftTool {
    private val GAME_CACHE = RspsPaths.data("cache")
    private val FILE_SERVER_CACHE = RspsPaths.root("file-server/cache")
    private val MASTER = RspsPaths.root("OSRS_IMPORT_MASTER.yml")
    private const val MODEL_INDEX = 7

    /** Deepest a hidden detail face may lie behind the covering face (model units). */
    const val MAX_DEPTH = 12.0

    /** Gap left in front of the covering face (model units). */
    const val CLEARANCE = 1.0
    private const val SAME_FACING = 0.9

    /** How deep a detail face may lie behind its cover, how far in front it ends, and whether unseen or equal faces are left out. */
    class Rule(
        val maxDepth: Double,
        val clearance: Double,
        val visibleOnly: Boolean,
    )

    private val ITEM_RULE = Rule(MAX_DEPTH, CLEARANCE, visibleOnly = false)

    /**
     * OSRS-GEBIEDEN-FLIKKER (owner 2026-12-12: things on the floor flicker while the camera turns, CoX and ToA). The region imports
     * never ran this lift over their loc models: 350 models hold detail faces in exactly the plane of a lower-priority face. OSRS
     * paints by priority; here both faces get the same depth and the camera angle picks the winner. Only faces on the cover itself
     * (one unit of rounding) move, so the shape stays as it was made.
     */
    val LOC_RULE = Rule(maxDepth = 1.0, clearance = 2.0, visibleOnly = true)

    /**
     * CAPE-ICOON-ZAMMY-MA2-1812 (owner 2026-12-18: 'zamorak ma2 cape achterkant icoon wordt afgesneden'). The worn imbued god
     * capes are version-13 meshes: fine units, the client does NOT multiply them by 4 as it does a version-12 mesh. [CLEARANCE] 1
     * there is a quarter of what it is on a version-12 mesh, and the Zamorak emblem lay 1-3 fine units in front of the back of the
     * cape (one face 3 behind): too little for this client's depth buffer, so part of the emblem vanished in the cloth.
     * [wornRule] lifts such faces [WORN_CLEARANCE] fine units (2 OSRS units) in front. Usage: `plan-worn|apply-worn <ids>`.
     */
    const val WORN_CLEARANCE = 8.0

    fun wornRule(clearance: Double = WORN_CLEARANCE) = Rule(MAX_DEPTH * 4, clearance, visibleOnly = false)

    /**
     * SPELER-20261225-9/-10 (owner 2026-12-25: 'imbued guthix cape deadman heeft emblem afgesneden op de achterkant'). The Deadman
     * capes' skull is one sheet of large faces over a curved cape: the centre of a face lies well in front ([hiddenMoves] looks only
     * there) while the cloth comes through its corners, up to 8 fine units deep. [liftSheet] looks at the whole face: every point of
     * the top layer ends at least [clearance] in front of the cloth under it. The cloth never moves; a sheet that shares a vertex
     * with the cloth is refused. Usage: `plan-sheet|apply-sheet <ids>`.
     */
    fun liftSheet(
        m: ModelData,
        clearance: Double = WORN_CLEARANCE,
    ): Pair<ModelData, Lift>? {
        val pr = m.facePriority ?: return null
        val top = pr.maxOrNull() ?: return null
        val sheet = (0 until m.faceCount).filter { pr[it] == top }
        val cloth = (0 until m.faceCount).filter { pr[it] < top }
        fun corners(f: Int) = intArrayOf(m.faceA[f], m.faceB[f], m.faceC[f])
        val clothVertices = cloth.flatMap { corners(it).toList() }.toSet()
        if (cloth.isEmpty() || sheet.any { f -> corners(f).any { it in clothVertices } }) return null
        val normal = normals(m)
        fun clear(model: ModelData) = sheet.all { clearanceOf(model, it, cloth, normal) >= clearance }
        if (clear(m)) return null
        // The whole sheet moves one distance along its mean direction (by area): the picture keeps its exact shape. Pushing each
        // vertex on its own folded the skull (up to 398 units, plan of 25-12).
        val mean = DoubleArray(3)
        sheet.forEach { f -> normal[f]?.let { n -> area(m, f).let { w -> for (k in 0..2) mean[k] += n[k] * w } } }
        val len = sqrt(mean[0] * mean[0] + mean[1] * mean[1] + mean[2] * mean[2])
        check(len > 0) { "the sheet has no direction" }
        val vertices = sheet.flatMap { corners(it).toList() }.toSet()
        for (d in 1..SHEET_MAX_MOVE) {
            val out = copy(m, 0)
            fun step(k: Int) = (mean[k] / len * d).roundToInt()
            for (v in vertices) {
                out.vertexX[v] += step(0); out.vertexY[v] += step(1); out.vertexZ[v] += step(2)
            }
            if (clear(out)) return out to done(m, out, sheet.size, vertices.size)
        }
        error("the sheet does not come free of the cloth within $SHEET_MAX_MOVE units")
    }

    /** How far the fitted skull lies in front of the cloth, straight up from the cloth face (fine units). */
    private const val FIT_CLEARANCE = 5.0

    /** The cloth must face at least this much the way of the sheet to carry a piece of it. */
    private const val FIT_FACING = 0.2

    /**
     * CAPE-EMBLEEM-STEEKT-UIT-2512 (owner 2026-12-25): [liftSheet] moved the skull 12 units off the cape as one flat sheet, so from the
     * side it stood past the edge of the cloth. Here the sheet is cut along the cloth's own faces, looking along the sheet's mean
     * direction, and every piece is laid [FIT_CLEARANCE] in front of its cloth face: the picture is the same from behind, follows the
     * curve of the cape and never reaches past it. A piece's vertices move with the nearest cloth vertex (its label).
     */
    fun fitSheet(m: ModelData, clearance: Double = FIT_CLEARANCE): ModelData? {
        val pr = m.facePriority ?: return null
        val top = pr.maxOrNull() ?: return null
        val sheet = (0 until m.faceCount).filter { pr[it] == top }
        val cloth = (0 until m.faceCount).filter { pr[it] < top }
        if (sheet.isEmpty() || cloth.isEmpty()) return null
        val normal = normals(m)
        val dir = DoubleArray(3)
        sheet.forEach { f -> normal[f]?.let { n -> area(m, f).let { w -> for (k in 0..2) dir[k] += n[k] * w } } }
        val len = sqrt(dir[0] * dir[0] + dir[1] * dir[1] + dir[2] * dir[2])
        check(len > 0) { "the sheet has no direction" }
        for (k in 0..2) dir[k] /= len
        // Two axes across the direction: every point is (u, v) in the picture + a height along the direction.
        val u = doubleArrayOf(-dir[2], 0.0, dir[0]).also { a -> val l = sqrt(a[0] * a[0] + a[2] * a[2]); a[0] /= l; a[2] /= l }
        val w = doubleArrayOf(dir[1] * u[2] - dir[2] * u[1], dir[2] * u[0] - dir[0] * u[2], dir[0] * u[1] - dir[1] * u[0])
        fun at(v: Int, a: DoubleArray) = m.vertexX[v] * a[0] + m.vertexY[v] * a[1] + m.vertexZ[v] * a[2]
        fun corners(f: Int) = intArrayOf(m.faceA[f], m.faceB[f], m.faceC[f])
        fun flat(f: Int) = corners(f).map { doubleArrayOf(at(it, u), at(it, w)) }
        fun cross(a: DoubleArray, b: DoubleArray, p: DoubleArray) = (b[0] - a[0]) * (p[1] - a[1]) - (b[1] - a[1]) * (p[0] - a[0])
        fun size(p: List<DoubleArray>) = abs(p.indices.sumOf { i -> val q = p[(i + 1) % p.size]; p[i][0] * q[1] - q[0] * p[i][1] }) / 2

        class Piece(val source: Int, val on: Int, val points: List<IntArray>)
        val pieces = ArrayList<Piece>()
        var covered = 0.0
        var total = 0.0
        for (f in sheet) {
            normal[f] ?: continue
            val picture = flat(f)
            total += size(picture)
            for (g in cloth) {
                val ng = normal[g] ?: continue
                val facing = ng[0] * dir[0] + ng[1] * dir[1] + ng[2] * dir[2]
                if (facing < FIT_FACING) continue
                val t = flat(g)
                val turn = if (cross(t[0], t[1], t[2]) >= 0) 1 else -1
                var poly = picture
                for (i in 0..2) {
                    val a = t[i]; val b = t[(i + 1) % 3]
                    val next = ArrayList<DoubleArray>()
                    for (k in poly.indices) {
                        val p = poly[k]; val q = poly[(k + 1) % poly.size]
                        val dp = turn * cross(a, b, p); val dq = turn * cross(a, b, q)
                        if (dp >= 0) next += p
                        if (dp * dq < 0) next += (dp / (dp - dq)).let { s -> doubleArrayOf(p[0] + (q[0] - p[0]) * s, p[1] + (q[1] - p[1]) * s) }
                    }
                    poly = next
                    if (poly.size < 3) break
                }
                if (poly.size < 3 || size(poly) < 1.0) continue
                // Height of a face's plane along the direction at a point of the picture.
                fun height(face: Int, p: DoubleArray): Double {
                    val n = normal[face]!!; val v = m.faceA[face]
                    val d = n[0] * dir[0] + n[1] * dir[1] + n[2] * dir[2]
                    return ((m.vertexX[v] - p[0] * u[0] - p[1] * w[0]) * n[0] + (m.vertexY[v] - p[0] * u[1] - p[1] * w[1]) * n[1] +
                        (m.vertexZ[v] - p[0] * u[2] - p[1] * w[2]) * n[2]) / d
                }
                val mid = doubleArrayOf(poly.sumOf { it[0] } / poly.size, poly.sumOf { it[1] } / poly.size)
                if (abs(height(f, mid) - height(g, mid)) > SHEET_REACH) continue // the far side of a fold
                covered += size(poly)
                val points = poly.map { p -> (height(g, p) + clearance / facing).let { h -> IntArray(3) { k -> (p[0] * u[k] + p[1] * w[k] + h * dir[k]).roundToInt() } } }
                pieces += Piece(f, g, points)
            }
        }
        check(covered >= total * 0.98) { "only ${(100 * covered / total).toInt()}% of the picture lies on cloth" }
        return withPieces(m, cloth, pieces.map { Triple(it.source, it.on, it.points) })
    }

    /** [m] with its [cloth] as it is and, instead of the sheet, [pieces] = (sheet face it comes from, cloth face it lies on, its outline). */
    private fun withPieces(m: ModelData, cloth: List<Int>, pieces: List<Triple<Int, Int, List<IntArray>>>): ModelData {
        val used = cloth.flatMap { listOf(m.faceA[it], m.faceB[it], m.faceC[it]) }.toMutableSet()
        // Texture spaces point at vertices too.
        listOf(m.texSpaceDefA, m.texSpaceDefB, m.texSpaceDefC).forEach { d -> d?.forEach { v -> (v.toInt() and 0xFFFF).let { if (it < m.vertexCount) used += it } } }
        val kept = used.sorted()
        val moved = kept.withIndex().associate { (new, old) -> old to new }
        val points = ArrayList<IntArray>() // x, y, z, the cloth vertex it moves with
        val index = HashMap<List<Int>, Int>()
        fun point(p: IntArray, on: Int): Int {
            fun away(v: Int): Long {
                val x = (m.vertexX[v] - p[0]).toLong(); val y = (m.vertexY[v] - p[1]).toLong(); val z = (m.vertexZ[v] - p[2]).toLong()
                return x * x + y * y + z * z
            }
            val with = listOf(m.faceA[on], m.faceB[on], m.faceC[on]).minByOrNull { away(it) }!!
            return index.getOrPut(listOf(p[0], p[1], p[2], m.vertexLabel?.get(with) ?: -1)) { points += intArrayOf(p[0], p[1], p[2], with); kept.size + points.size - 1 }
        }
        val faces = ArrayList<IntArray>() // a, b, c, the face its looks come from
        cloth.forEach { f -> faces += intArrayOf(moved.getValue(m.faceA[f]), moved.getValue(m.faceB[f]), moved.getValue(m.faceC[f]), f) }
        for ((source, on, outline) in pieces) {
            val ids = outline.map { point(it, on) }
            for (k in 1 until ids.size - 1) if (setOf(ids[0], ids[k], ids[k + 1]).size == 3) faces += intArrayOf(ids[0], ids[k], ids[k + 1], source)
        }
        val origin = kept + points.map { it[3] }
        val out = ModelData(origin.size, faces.size, m.texSpaceCount)
        kept.forEachIndexed { i, v -> out.vertexX[i] = m.vertexX[v]; out.vertexY[i] = m.vertexY[v]; out.vertexZ[i] = m.vertexZ[v] }
        points.forEachIndexed { i, p -> out.vertexX[kept.size + i] = p[0]; out.vertexY[kept.size + i] = p[1]; out.vertexZ[kept.size + i] = p[2] }
        faces.forEachIndexed { i, f -> out.faceA[i] = f[0]; out.faceB[i] = f[1]; out.faceC[i] = f[2]; out.faceColour[i] = m.faceColour[f[3]] }
        fun bytes(b: ByteArray?) = b?.let { ByteArray(faces.size) { i -> it[faces[i][3]] } }
        out.shadingType = bytes(m.shadingType)
        out.facePriority = bytes(m.facePriority)
        out.globalPriority = m.globalPriority
        out.version = m.version
        out.faceAlpha = bytes(m.faceAlpha)
        out.faceLabel = m.faceLabel?.let { l -> IntArray(faces.size) { l[faces[it][3]] } }
        out.vertexLabel = m.vertexLabel?.let { l -> IntArray(origin.size) { l[origin[it]] } }
        out.faceTexture = m.faceTexture?.let { t -> ShortArray(faces.size) { t[faces[it][3]] } }
        out.faceTexSpace = bytes(m.faceTexSpace)
        out.texMappingType = m.texMappingType?.copyOf()
        fun space(d: ShortArray?) = d?.let { a -> ShortArray(a.size) { (moved[a[it].toInt() and 0xFFFF] ?: 0).toShort() } }
        out.texSpaceDefA = space(m.texSpaceDefA); out.texSpaceDefB = space(m.texSpaceDefB); out.texSpaceDefC = space(m.texSpaceDefC)
        return out
    }

    private fun area(m: ModelData, f: Int): Double {
        val a = m.faceA[f]; val b = m.faceB[f]; val c = m.faceC[f]
        val ux = (m.vertexX[b] - m.vertexX[a]).toDouble(); val uy = (m.vertexY[b] - m.vertexY[a]).toDouble(); val uz = (m.vertexZ[b] - m.vertexZ[a]).toDouble()
        val vx = (m.vertexX[c] - m.vertexX[a]).toDouble(); val vy = (m.vertexY[c] - m.vertexY[a]).toDouble(); val vz = (m.vertexZ[c] - m.vertexZ[a]).toDouble()
        val x = uy * vz - uz * vy; val y = uz * vx - ux * vz; val z = ux * vy - uy * vx
        return sqrt(x * x + y * y + z * z)
    }

    private const val SHEET_MAX_MOVE = 40
    private const val SHEET_SAMPLES = 12

    /** Cloth facing at least this much the way of the sheet lies under it; the hem and the inside of the cape do not. */
    private const val SHEET_FACING = 0.7

    /** Cloth further away than this along the normal is another part of the cape (the far side of a fold). */
    private const val SHEET_REACH = 60.0

    private fun done(m: ModelData, out: ModelData, faces: Int, vertices: Int) =
        Lift(faces, vertices, (0 until m.vertexCount).maxOf { maxOf(abs(out.vertexX[it] - m.vertexX[it]), abs(out.vertexY[it] - m.vertexY[it]), abs(out.vertexZ[it] - m.vertexZ[it])) })

    /** The smallest distance any point of face [f] lies in front of the [cloth] (negative = inside it); [SHEET_REACH] = no cloth there. */
    private fun clearanceOf(m: ModelData, f: Int, cloth: List<Int>, normal: Array<DoubleArray?>): Double {
        val n = normal[f] ?: return SHEET_REACH
        val x = m.vertexX; val y = m.vertexY; val z = m.vertexZ
        val a = m.faceA[f]; val b = m.faceB[f]; val c = m.faceC[f]
        var best = SHEET_REACH
        for (g in cloth) {
            val ng = normal[g] ?: continue
            val facing = n[0] * ng[0] + n[1] * ng[1] + n[2] * ng[2]
            if (facing < SHEET_FACING) continue
            for (i in 0..SHEET_SAMPLES) for (j in 0..SHEET_SAMPLES - i) {
                val u = i.toDouble() / SHEET_SAMPLES; val v = j.toDouble() / SHEET_SAMPLES; val w = 1 - u - v
                val px = u * x[a] + v * x[b] + w * x[c]
                val py = u * y[a] + v * y[b] + w * y[c]
                val pz = u * z[a] + v * z[b] + w * z[c]
                val ga = m.faceA[g]
                val d = ((px - x[ga]) * ng[0] + (py - y[ga]) * ng[1] + (pz - z[ga]) * ng[2]) / facing
                if (abs(d) >= SHEET_REACH || d >= best) continue
                if (insideTriangle(px - d * n[0], py - d * n[1], pz - d * n[2], x, y, z, ga, m.faceB[g], m.faceC[g], ng)) best = d
            }
        }
        return best
    }

    private fun invisible(
        m: ModelData,
        face: Int,
    ) = m.faceAlpha?.let { (it[face].toInt() and 0xFF) >= 254 } ?: false

    private fun sameLook(
        m: ModelData,
        f: Int,
        g: Int,
    ) = m.faceColour[f] == m.faceColour[g] && (m.faceTexture?.let { it[f] == it[g] } ?: true)

    class Lift(val faces: Int, val vertices: Int, val maxMove: Int)

    /**
     * N537 FIX 2 (2026-11-25, tx-20261125-155625 + tx-20261125-155758): 19 inventory-only models (never worn) whose icon the lift
     * bent out of shape by more than 10 % went back to the pure OSRS conversion (34016 Ring of suffering/Zenyte ring; Occult/Anguish
     * kit, Ferocious gloves, Nihil/Blood shard, crystal seed, Ancestral top, 5 mixes, Bottled dragonbreath, storage units, Deadman's
     * chest, Challenge scroll, Partyhat & specs, Amulet of the Damned). An icon is drawn in priority order by the client (N537 FIX 1),
     * so it needs no lift; a full run must not lift them again (DECAL-LIFT-ROOD).
     */
    val KEEP_PURE: Set<Int> =
        setOf(
            34016, 32793, 32834, 33026, 34838, 37042, 40080, 48090, 65024, 66629, 66630, 66631, 66730, 66731, 66732, 66733, 66737,
            66872, 70731,
        )

    /** The OSRS item meshes this server imported (role model). */
    fun importedModels(): List<Int> {
        val ids = sortedSetOf<Int>()
        var model = false
        File(MASTER).forEachLine { line ->
            val t = line.trim()
            when {
                t.startsWith("- role:") -> model = t == "- role: model"
                model && t.startsWith("local_id:") -> {
                    t.removePrefix("local_id:").trim().toIntOrNull()?.let { ids += it }
                    model = false
                }
            }
        }
        return ids.toList()
    }

    /**
     * [m] with every hidden detail face in front ([lift] after giving such faces their own copies of the vertices they share with a
     * lower-priority face); null when nothing is hidden. [m] itself is not changed.
     */
    fun liftAll(
        m: ModelData,
        rule: Rule = ITEM_RULE,
    ): Pair<ModelData, Lift>? {
        // A lifted face can itself cover a detail face of a still higher priority: repeat until nothing is hidden.
        var model = m
        var faces = 0
        var vertices = 0
        var maxMove = 0
        for (round in 0 until 16) {
            val (next, lift) = liftOnce(model, rule) ?: break
            model = next
            faces += lift.faces
            vertices += lift.vertices
            maxMove = maxOf(maxMove, lift.maxMove)
        }
        return if (model === m) null else model to Lift(faces, vertices, maxMove)
    }

    private fun liftOnce(
        m: ModelData,
        rule: Rule,
    ): Pair<ModelData, Lift>? {
        val pr = m.facePriority ?: return null
        val move = hiddenMoves(m, rule) ?: return null
        val n = m.faceCount
        val faces = arrayOf(m.faceA, m.faceB, m.faceC)
        val lowestUser = IntArray(m.vertexCount) { Int.MAX_VALUE }
        for (f in 0 until n) for (k in 0..2) lowestUser[faces[k][f]] = minOf(lowestUser[faces[k][f]], pr[f].toInt())
        // (vertex, priority layer) -> copy, for every vertex a hidden detail face shares with a lower-priority face.
        val copies = linkedMapOf<Long, Int>()
        for (f in 0 until n) {
            if (move[f] <= 0) continue
            for (k in 0..2) {
                val v = faces[k][f]
                if (lowestUser[v] < pr[f]) copies.getOrPut(v.toLong() shl 8 or (pr[f].toLong() and 0xFF)) { m.vertexCount + copies.size }
            }
        }
        val out = if (copies.isEmpty()) copy(m, 0) else copy(m, copies.size)
        copies.forEach { (key, copyIndex) ->
            val v = (key ushr 8).toInt()
            out.vertexX[copyIndex] = m.vertexX[v]
            out.vertexY[copyIndex] = m.vertexY[v]
            out.vertexZ[copyIndex] = m.vertexZ[v]
            out.vertexLabel?.let { it[copyIndex] = m.vertexLabel!![v] }
            out.animayaBones?.let { it[copyIndex] = m.animayaBones!![v].copyOf() }
            out.animayaWeights?.let { it[copyIndex] = m.animayaWeights!![v].copyOf() }
        }
        // Every face of that layer using the vertex takes the copy (the layer stays whole; the cloth keeps the original).
        val outFaces = arrayOf(out.faceA, out.faceB, out.faceC)
        for (f in 0 until n) for (k in 0..2) copies[outFaces[k][f].toLong() shl 8 or (pr[f].toLong() and 0xFF)]?.let { outFaces[k][f] = it }
        val lift = lift(out, rule) ?: return null
        return out to lift
    }

    /** [m] with [extra] more vertices (zeroed), every other field copied. */
    private fun copy(
        m: ModelData,
        extra: Int,
    ): ModelData {
        val out = ModelData(m.vertexCount + extra, m.faceCount, m.texSpaceCount)
        m.vertexX.copyInto(out.vertexX); m.vertexY.copyInto(out.vertexY); m.vertexZ.copyInto(out.vertexZ)
        m.faceA.copyInto(out.faceA); m.faceB.copyInto(out.faceB); m.faceC.copyInto(out.faceC)
        m.faceColour.copyInto(out.faceColour)
        out.shadingType = m.shadingType?.copyOf()
        out.facePriority = m.facePriority?.copyOf()
        out.globalPriority = m.globalPriority
        out.version = m.version
        out.faceAlpha = m.faceAlpha?.copyOf()
        out.faceLabel = m.faceLabel?.copyOf()
        out.vertexLabel = m.vertexLabel?.copyOf(out.vertexCount)
        out.faceTexture = m.faceTexture?.copyOf()
        out.faceTexSpace = m.faceTexSpace?.copyOf()
        out.texMappingType = m.texMappingType?.copyOf()
        out.texSpaceDefA = m.texSpaceDefA?.copyOf()
        out.texSpaceDefB = m.texSpaceDefB?.copyOf()
        out.texSpaceDefC = m.texSpaceDefC?.copyOf()
        out.droppedAnimayaSkinning = m.droppedAnimayaSkinning
        out.animayaBones = m.animayaBones?.let { b -> Array(out.vertexCount) { if (it < b.size) b[it].copyOf() else IntArray(0) } }
        out.animayaWeights = m.animayaWeights?.let { w -> Array(out.vertexCount) { if (it < w.size) w[it].copyOf() else IntArray(0) } }
        out.droppedFaceZOffsets = m.droppedFaceZOffsets
        return out
    }

    /** How far each face of [m] must come forward to show in front of the face covering it (0 = not hidden); null: none. */
    private fun hiddenMoves(
        m: ModelData,
        rule: Rule,
    ): DoubleArray? {
        val pr = m.facePriority ?: return null
        val normal = normals(m)
        val n = m.faceCount
        val x = m.vertexX
        val y = m.vertexY
        val z = m.vertexZ
        val a = m.faceA
        val b = m.faceB
        val c = m.faceC
        val move = DoubleArray(n)
        for (f in 0 until n) {
            val nf = normal[f] ?: continue
            if (rule.visibleOnly && invisible(m, f)) continue
            val cx = (x[a[f]] + x[b[f]] + x[c[f]]) / 3.0
            val cy = (y[a[f]] + y[b[f]] + y[c[f]]) / 3.0
            val cz = (z[a[f]] + z[b[f]] + z[c[f]]) / 3.0
            for (g in 0 until n) {
                val ng = normal[g] ?: continue
                if (pr[g] >= pr[f]) continue
                if (rule.visibleOnly && (invisible(m, g) || sameLook(m, f, g))) continue
                val facing = nf[0] * ng[0] + nf[1] * ng[1] + nf[2] * ng[2]
                if (facing < SAME_FACING) continue
                val d = (cx - x[a[g]]) * ng[0] + (cy - y[a[g]]) * ng[1] + (cz - z[a[g]]) * ng[2]
                // In front by half the clearance counts as shown (a lifted face stays put on the next run).
                if (d < -rule.maxDepth || d >= rule.clearance / 2) continue
                if (!insideTriangle(cx - d * ng[0], cy - d * ng[1], cz - d * ng[2], x, y, z, a[g], b[g], c[g], ng)) continue
                // The face moves along its own normal: divided by the facing, it really ends CLEARANCE in front of the covering face.
                move[f] = maxOf(move[f], (rule.clearance - d) / facing)
            }
        }
        return move.takeIf { mv -> mv.any { it > 0 } }
    }

    private fun normals(m: ModelData): Array<DoubleArray?> {
        val x = m.vertexX
        val y = m.vertexY
        val z = m.vertexZ
        val a = m.faceA
        val b = m.faceB
        val c = m.faceC
        return Array(m.faceCount) { f ->
            val ux = (x[b[f]] - x[a[f]]).toDouble(); val uy = (y[b[f]] - y[a[f]]).toDouble(); val uz = (z[b[f]] - z[a[f]]).toDouble()
            val vx = (x[c[f]] - x[a[f]]).toDouble(); val vy = (y[c[f]] - y[a[f]]).toDouble(); val vz = (z[c[f]] - z[a[f]]).toDouble()
            val nx = uy * vz - uz * vy; val ny = uz * vx - ux * vz; val nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 0) doubleArrayOf(nx / len, ny / len, nz / len) else null
        }
    }

    /**
     * Lifts the hidden detail faces of [m] in place, only those whose vertices no lower-priority face uses (the 2026-10-11 lift;
     * [liftAll] frees the shared ones first); null when there is none.
     */
    fun lift(
        m: ModelData,
        rule: Rule = ITEM_RULE,
    ): Lift? {
        val pr = m.facePriority ?: return null
        val n = m.faceCount
        val x = m.vertexX
        val y = m.vertexY
        val z = m.vertexZ
        val a = m.faceA
        val b = m.faceB
        val c = m.faceC
        val normal = normals(m)
        // How far each detail face must come forward (0 = not a hidden detail face).
        val move = hiddenMoves(m, rule) ?: return null
        val detail = (0 until n).filter { move[it] > 0 }.toSet()
        if (detail.isEmpty()) return null
        // A vertex may move when no face of a LOWER priority uses it: the detail itself and the faces of its own layer (the rest of
        // an emblem that is not covered) come forward together; the covering cloth never moves.
        val lowestUser = IntArray(m.vertexCount) { Int.MAX_VALUE }
        for (f in 0 until n) for (v in intArrayOf(a[f], b[f], c[f])) lowestUser[v] = minOf(lowestUser[v], pr[f].toInt())
        // A face whose vertex also carries a face of its layer (or above) facing the other way belongs to a closed solid, not a painted
        // sheet: moving it would push that back face out (N32: 7 meshes see-sawed between two positions forever). Left alone.
        val users = Array(m.vertexCount) { ArrayList<Int>(4) }
        for (f in 0 until n) for (v in intArrayOf(a[f], b[f], c[f])) users[v] += f
        fun solid(f: Int): Boolean {
            val nf = normal[f]!!
            return intArrayOf(a[f], b[f], c[f]).any { v ->
                users[v].any { h -> h != f && pr[h] >= pr[f] && normal[h]?.let { nh -> nh[0] * nf[0] + nh[1] * nf[1] + nh[2] * nf[2] < -0.5 } == true }
            }
        }
        val lifted = detail.filter { f -> intArrayOf(a[f], b[f], c[f]).all { lowestUser[it] >= pr[f] } && !solid(f) }
        if (lifted.isEmpty()) return null
        val dx = DoubleArray(m.vertexCount); val dy = DoubleArray(m.vertexCount); val dz = DoubleArray(m.vertexCount)
        val amount = DoubleArray(m.vertexCount)
        lifted.forEach { f ->
            val nf = normal[f]!!
            for (v in intArrayOf(a[f], b[f], c[f])) {
                if (move[f] > amount[v]) {
                    amount[v] = move[f]; dx[v] = nf[0] * move[f]; dy[v] = nf[1] * move[f]; dz[v] = nf[2] * move[f]
                }
            }
        }
        var vertices = 0
        var maxMove = 0
        for (v in 0 until m.vertexCount) {
            if (amount[v] <= 0) continue
            vertices++
            // Round away from zero so the face really ends up in front.
            fun step(d: Double) = if (d >= 0) ceil(d).toInt() else -ceil(-d).toInt()
            x[v] += step(dx[v]); y[v] += step(dy[v]); z[v] += step(dz[v])
            maxMove = maxOf(maxMove, ceil(amount[v]).toInt())
        }
        return Lift(lifted.size, vertices, maxMove)
    }

    private fun insideTriangle(
        px: Double, py: Double, pz: Double,
        x: IntArray, y: IntArray, z: IntArray,
        a: Int, b: Int, c: Int,
        n: DoubleArray,
    ): Boolean {
        // Project onto the plane's dominant axes and test the barycentric signs.
        // One axis is dropped, also when two are equally large (|nx| == |nz| used to give y twice: every point counted as inside).
        val ax = abs(n[0]); val ay = abs(n[1]); val az = abs(n[2])
        val dropX = ax >= ay && ax >= az
        val dropZ = !dropX && az >= ay
        fun u(i: Int) = if (dropX) y[i].toDouble() else x[i].toDouble()
        fun w(i: Int) = if (dropZ) y[i].toDouble() else z[i].toDouble()
        val pu = if (dropX) py else px
        val pw = if (dropZ) py else pz
        fun cross(u1: Double, w1: Double, u2: Double, w2: Double, u3: Double, w3: Double) = (u2 - u1) * (w3 - w1) - (w2 - w1) * (u3 - u1)
        val d1 = cross(pu, pw, u(a), w(a), u(b), w(b))
        val d2 = cross(pu, pw, u(b), w(b), u(c), w(c))
        val d3 = cross(pu, pw, u(c), w(c), u(a), w(a))
        val neg = d1 < 0 || d2 < 0 || d3 < 0
        val pos = d1 > 0 || d2 > 0 || d3 > 0
        return !(neg && pos)
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val mode = args.firstOrNull().orEmpty()
        val apply = mode.startsWith("apply")
        val locs = mode.endsWith("-loc")
        val sheet = mode.endsWith("-sheet")
        val fit = mode.endsWith("-fit")
        val worn = mode.endsWith("-worn") || sheet || fit
        val rule = if (locs) LOC_RULE else if (worn) wornRule() else ITEM_RULE
        require(!worn || args.size > 1) { "plan-worn|apply-worn|plan-sheet|apply-sheet|plan-fit|apply-fit needs model ids" }
        val only =
            if (locs) {
                val listed = File(args[1]).readText().split(Regex("[^0-9]+")).mapNotNull { it.toIntOrNull() }
                (listed - KEEP_PURE).also { require(it.isNotEmpty()) { "no model ids in ${args[1]}" } }
            } else {
                args.drop(1).mapNotNull { it.toIntOrNull() }
            }
        val models = only.ifEmpty { importedModels() - KEEP_PURE }
        val library = CacheLibrary(GAME_CACHE)
        val mutations = ArrayList<CacheMutation>()
        try {
            models.forEach { id ->
                val current = ModelArchive.read(library, id) ?: return@forEach
                val model = runCatching { Rev667ModelDecoder.decode(current) }.getOrNull() ?: return@forEach
                // Never write a mesh this codec cannot reproduce byte for byte.
                if (!Rev667ModelEncoder.encode(model).contentEquals(current)) return@forEach
                if (fit) {
                    val fitted = fitSheet(model) ?: return@forEach
                    println("DECAL model $id: sheet fitted to the cloth, ${model.faceCount} -> ${fitted.faceCount} faces, ${model.vertexCount} -> ${fitted.vertexCount} vertices")
                    mutations += CacheMutation(
                        MODEL_INDEX, id, 0, Rev667ModelEncoder.encode(fitted), "model $id: the skull follows the cape",
                        expectedCurrentSha1 = CacheItemProbeTool.sha1(current),
                    )
                    return@forEach
                }
                val (lifted, lift) = (if (sheet) liftSheet(model) else liftAll(model, rule)) ?: return@forEach
                println("DECAL model $id: ${lift.faces} faces lifted, ${lift.vertices} vertices (${lifted.vertexCount - model.vertexCount} copied), up to ${lift.maxMove} units")
                mutations += CacheMutation(
                    MODEL_INDEX, id, 0, Rev667ModelEncoder.encode(lifted), "model $id: OSRS detail faces in front",
                    expectedCurrentSha1 = CacheItemProbeTool.sha1(current),
                )
            }
        } finally {
            library.close()
        }
        println("DECAL_LIFT models scanned=${models.size} to change=${mutations.size}")
        if (mutations.isEmpty()) return
        val transaction = CacheTransaction(listOf(GAME_CACHE, FILE_SERVER_CACHE), mutations)
        val preflight = transaction.preflight()
        val errors = transaction.blockingErrors(preflight)
        check(errors.isEmpty()) { errors.joinToString("\n") }
        if (!apply) return
        val result = transaction.apply(preflight)
        val problems = transaction.verify()
        check(problems.isEmpty()) { problems.joinToString("\n") }
        println("DECAL_LIFT transaction=${result.transactionId} applied=${result.applied} skipped=${result.skipped} verified=true")
    }
}
