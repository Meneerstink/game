package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import java.io.ByteArrayOutputStream

/**
 * SPELER-20261229-1 (owner "laat de item tool nog oude osrs modellen zien of 667 we hebben vandaag bepaalde dingen weer omgezet naar 667"):
 * since 28-12 these eight boss pets walk around in their 667 look (data/cfg/look667/npcs.tsv), but their inventory icon was still the OSRS
 * model. This gives the item and its upgraded copy the npc's own 667 models, colours included.
 *
 * No new model numbers: the merged mesh takes the place of the pet's old OSRS icon model, which only these items used (checked on every run
 * against all items and npcs). A pet whose npc is one model points at that model. Usage: plan|apply. A second run changes nothing.
 */
object PetIcon667Tool {
    /**
     * [mesh] = the icon model that is rewritten, -1 = the npc's single model as it is. [stand] = the first frame of this sequence (the npc's
     * own stance) for a model that is drawn apart or with its arms out; -1 = as it is drawn.
     */
    class Icon(val npc: Int, val item: Int, val upgraded: Int, val mesh: Int, val stand: Int, val zoom: Int, val xan: Int, val yan: Int, val xof: Int = 0, val yof: Int = 0)

    val ICONS = listOf(
        Icon(14524, 23992, 24289, 32621, -1, 5000, 60, 1900),
        Icon(14525, 23993, 24290, -1, -1, 4800, 60, 1900),
        Icon(14526, 23994, 24291, 32651, -1, 5000, 60, 1900),
        Icon(14529, 23997, 24294, 32648, 7059, 9200, 60, 1980),
        Icon(14530, 23998, 24295, 32646, 14967, 10200, 60, 1980),
        Icon(14532, 24000, 24297, 32637, 18524, 11500, 60, 1900, yof = 60),
        Icon(14538, 24006, 24303, -1, -1, 5900, 60, 130, yof = 25),
        Icon(14544, 24012, 24309, 32612, -1, 9000, 60, 1900),
    )
    private const val INDEX_NPC = 18
    private const val INDEX_ITEM = 19

    /** Model, camera and colours of an item. */
    private val LOOK = setOf(1, 4, 5, 6, 7, 8, 40, 41)

    /** What the client's software renderer, which draws the icons, can hold (JavaModel): it leaves out what is more (K'ril lost an arm and a wing). */
    const val MAX_VERTICES = 4096
    const val MAX_FACES = 4096

    /** The npc's models as one mesh in its colours. */
    fun mesh(parts: List<TexturedMesh667>, colours: Map<Int, Int>, pose: Pose? = null): TexturedMesh667 {
        val drawn = PetMeshes.recoloured(TexturedMesh667.merge(parts.map { PetMeshes.fine(it) }, opaque = false), colours)
        val merged = if (pose == null) drawn else withVertices(drawn, pose.applied(drawn.vertices, parts.flatMap { PetMeshes.labels(it).toList() }.toIntArray()))
        var mesh = merged
        var within = 0
        fun tooLarge() = mesh.vertices.size > MAX_VERTICES || mesh.faces.size > MAX_FACES
        while (tooLarge() && within < 96) {
            within += 4
            mesh = welded(merged, within)
        }
        check(!tooLarge()) { "${mesh.vertices.size} vertices and ${mesh.faces.size} faces is more than an icon can have" }
        return mesh
    }

    private fun withVertices(m: TexturedMesh667, vertices: List<IntArray>) =
        TexturedMesh667(m.version, vertices, m.faces, m.shading, m.priority, m.alpha, m.texture, m.space, m.colour, m.spaces, m.vertexLabel, m.faceLabel)

    /** One frame of an animation, the way the client moves a model with it (AnimFrame, JavaModel.I); the see-through steps are left out. */
    class Pose(private val base: AnimCoverage.Base, frame: ByteArray) {
        private class Step(val group: Int, val x: Int, val y: Int, val z: Int, val origin: Int)

        private val steps = ArrayList<Step>()

        init {
            val groups = frame[3].toInt() and 0xFF
            var at = 4 + groups
            fun smart(): Int {
                val first = frame[at].toInt() and 0xFF
                return if (first < 128) { at++; first - 64 } else { at += 2; ((first shl 8) or (frame[at - 1].toInt() and 0xFF)) - 49152 }
            }
            var lastOrigin = -1
            var usedOrigin = -1
            for (group in 0 until groups) {
                val type = base.types[group]
                if (type == 0) lastOrigin = group
                val mask = frame[4 + group].toInt() and 0xFF
                if (mask == 0) continue
                if (type == 0) usedOrigin = group
                val none = if (type == 3 || type == 10) 128 else 0
                val v = IntArray(3) { if (mask and (1 shl it) != 0) smart() else none }
                var origin = -1
                if (type in setOf(1, 2, 3, 6) && lastOrigin > usedOrigin) {
                    origin = lastOrigin
                    usedOrigin = lastOrigin
                }
                steps += Step(group, v[0], v[1], v[2], origin)
            }
            check(at == frame.size) { "frame of ${frame.size} bytes read to $at" }
        }

        fun applied(vertices: List<IntArray>, labels: IntArray): List<IntArray> {
            val out = vertices.map { v -> DoubleArray(3) { v[it].toDouble() } }
            val byLabel = labels.indices.groupBy { labels[it] }
            fun of(group: Int) = base.labels[group].flatMap { byLabel[it].orEmpty() }
            var pivot = DoubleArray(3)
            fun pivotAt(group: Int, x: Int, y: Int, z: Int) {
                val from = of(group)
                val shift = intArrayOf(x, y, z)
                pivot = DoubleArray(3) { k -> shift[k] + if (from.isEmpty()) 0.0 else from.sumOf { out[it][k] } / from.size }
            }
            for (step in steps) {
                if (step.origin >= 0) pivotAt(step.origin, 0, 0, 0)
                when (base.types[step.group]) {
                    0 -> pivotAt(step.group, step.x, step.y, step.z)
                    1 -> of(step.group).forEach { out[it][0] += step.x.toDouble(); out[it][1] += step.y.toDouble(); out[it][2] += step.z.toDouble() }
                    2, 6 -> {
                        fun turn(value: Int) = ((value shl 2) and 0x3FFF) * Math.PI / 8192
                        val (ax, ay, az) = listOf(turn(step.x), turn(step.y), turn(step.z))
                        for (v in of(step.group)) {
                            var (x, y, z) = List(3) { out[v][it] - pivot[it] }
                            (y * Math.sin(az) + x * Math.cos(az)).let { y = y * Math.cos(az) - x * Math.sin(az); x = it }
                            (y * Math.cos(ax) - z * Math.sin(ax)).let { z = y * Math.sin(ax) + z * Math.cos(ax); y = it }
                            (z * Math.sin(ay) + x * Math.cos(ay)).let { z = z * Math.cos(ay) - x * Math.sin(ay); x = it }
                            out[v][0] = x + pivot[0]; out[v][1] = y + pivot[1]; out[v][2] = z + pivot[2]
                        }
                    }
                    3 -> of(step.group).forEach { v ->
                        val by = intArrayOf(step.x, step.y, step.z)
                        for (k in 0..2) out[v][k] = pivot[k] + (out[v][k] - pivot[k]) * by[k] / 128
                    }
                }
            }
            return out.map { v -> IntArray(3) { Math.round(v[it]).toInt() } }
        }

        companion object {
            fun first(library: CacheLibrary, seq: Int): Pose {
                val id = requireNotNull(AnimCoverage.seqFrames(library, seq)) { "sequence $seq missing" }.first()
                val frame = requireNotNull(library.data(0, id ushr 16, id and 0xFFFF)) { "frame $id of sequence $seq missing" }
                val base = ((frame[1].toInt() and 0xFF) shl 8) or (frame[2].toInt() and 0xFF)
                return Pose(AnimCoverage.decodeBase(requireNotNull(library.data(1, base, 0)) { "base $base missing" }), frame)
            }
        }
    }

    /** Vertices in the same block of [within] units become one (a pet is some thousands high) and the faces that are gone with that go out. */
    private fun welded(mesh: TexturedMesh667, within: Int): TexturedMesh667 {
        val numbers = LinkedHashMap<List<Int>, Int>()
        val to = IntArray(mesh.vertices.size) { v -> numbers.getOrPut(mesh.vertices[v].map { Math.floorDiv(it, within) }) { v } }
        val spaces = mesh.spaces.map { s ->
            if (s.type != 0) s
            else TexturedMesh667.Space(s.type, IntArray(s.def.size) { to[s.def[it]] }, s.scale, s.rotation, s.direction, s.offset)
        }
        val joined = TexturedMesh667(
            mesh.version, mesh.vertices, mesh.faces.map { f -> IntArray(f.size) { to[f[it]] } }, mesh.shading, mesh.priority, mesh.alpha,
            mesh.texture, mesh.space, mesh.colour, spaces, null, null,
        )
        return PetMeshes.faces(joined) { f -> joined.faces[f].toSet().size == 3 }
    }

    fun item(def: ByteArray, icon: Icon, model: Int, colours: Map<Int, Int>): ByteArray {
        require(!ModelArchive.isWide(model)) { "model $model does not fit" }
        val out = ByteArrayOutputStream()
        fun op(code: Int, vararg values: Int) {
            out.write(code)
            values.forEach { out.write(it ushr 8); out.write(it) }
        }
        op(1, model)
        Look667Tool.itemSegments(def).filter { it.first !in LOOK }.forEach { out.write(it.second) }
        op(4, icon.zoom)
        op(5, icon.xan)
        op(6, icon.yan)
        op(7, icon.xof and 0xFFFF)
        op(8, icon.yof and 0xFFFF)
        if (colours.isNotEmpty()) {
            out.write(40)
            out.write(colours.size)
            colours.forEach { (from, to) -> listOf(from, to).forEach { out.write(it ushr 8); out.write(it) } }
        }
        out.write(0)
        return out.toByteArray()
    }

    private fun usersOf(library: CacheLibrary, models: Set<Int>): List<String> {
        val own = ICONS.flatMap { listOf(it.item, it.upgraded) }.toSet()
        val out = ArrayList<String>()
        for (archive in library.index(INDEX_ITEM).archives()) for (file in archive.files()) {
            val id = (archive.id shl 8) or file.id
            val data = file.data ?: continue
            if (id in own) continue
            val used = runCatching { ItemDefCodec.describeOpcodes(data).mapNotNull { it.substringAfter('=').toIntOrNull() } }.getOrDefault(emptyList())
            if (used.any { it in models }) out += "item $id"
        }
        for (archive in library.index(INDEX_NPC).archives()) for (file in archive.files()) {
            val used = runCatching { DonatorPetTool.models(file.data!!) }.getOrDefault(emptyList())
            if (used.any { it in models }) out += "npc ${(archive.id shl 7) or file.id}"
        }
        return out
    }

    @JvmStatic
    fun main(args: Array<String>) {
        require(args.size == 1 && args[0] in setOf("plan", "apply")) { "Usage: plan|apply" }
        val paths = listOf(RspsPaths.data("cache"), RspsPaths.root("file-server/cache"))
        val library = CacheLibrary(paths[0])
        val mutations = ArrayList<CacheMutation>()
        try {
            val users = usersOf(library, ICONS.map { it.mesh }.filter { it >= 0 }.toSet())
            check(users.isEmpty()) { "these models are used elsewhere too: $users" }
            for (icon in ICONS) {
                val npc = requireNotNull(library.data(INDEX_NPC, icon.npc ushr 7, icon.npc and 0x7F)) { "npc ${icon.npc} missing" }
                val ids = DonatorPetTool.models(npc)
                val colours = DonatorPetTool.recolours(npc)
                if (icon.mesh >= 0) {
                    val merged = mesh(ids.map { TexturedMesh667.decode(requireNotNull(ModelArchive.read(library, it)) { "model $it missing" }, bare = true) }, colours,
                        if (icon.stand < 0) null else Pose.first(library, icon.stand))
                    val bytes = merged.encode()
                    check(TexturedMesh667.decode(bytes).sameAs(merged)) { "npc ${icon.npc}: the merged mesh does not decode back" }
                    val current = requireNotNull(ModelArchive.read(library, icon.mesh)) { "model ${icon.mesh} missing" }
                    println("MESH npc ${icon.npc}: models $ids, ${merged.vertices.size} vertices, ${merged.faces.size} faces -> model ${icon.mesh}")
                    if (!bytes.contentEquals(current)) {
                        mutations += CacheMutation(ModelArchive.MODELS, icon.mesh, 0, bytes, "icon of npc ${icon.npc}", CacheItemProbeTool.sha1(current))
                    }
                } else {
                    check(ids.size == 1) { "npc ${icon.npc} has models $ids" }
                }
                for (id in listOf(icon.item, icon.upgraded)) {
                    val current = requireNotNull(library.data(INDEX_ITEM, id ushr 8, id and 0xFF)) { "item $id missing" }
                    val next = if (icon.mesh >= 0) item(current, icon, icon.mesh, emptyMap()) else item(current, icon, ids[0], colours)
                    if (!next.contentEquals(current)) {
                        mutations += CacheMutation(INDEX_ITEM, id ushr 8, id and 0xFF, next, "667 icon of item $id", CacheItemProbeTool.sha1(current))
                    }
                }
            }
        } finally {
            library.close()
        }
        DonatorPetTool.commit(mutations, args[0] == "apply", "PET_ICONS")
    }
}
