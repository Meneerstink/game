package gg.rsmod.game.tools.importer

import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * PETS-9-2712: the meshes the unique pets need besides the npc's own - a weapon for a skeleton it was not made for, a talking head for an npc
 * that has none (cut out of its own body), and the inventory icon. All work is done on [TexturedMesh667], so textures survive.
 *
 * Units: fine (a mesh of version 12 is multiplied by 4, as the client does when it loads one). An npc looks towards negative z, y points down.
 */
object PetMeshes {
    /** Moves with the whole head in every talking pose of the 667 head rig (base 2165): the label of a loose hat. */
    const val HEAD_LABEL = 190

    /** The lower jaw on that rig. */
    const val JAW_LABEL = 112

    /** The height of an ordinary 667 dialogue head (y -800..700). */
    private const val HEAD_HEIGHT = 1500.0

    /** The client's `Mesh.upscale`, written as version 15 (texture scales in three bytes), the version of the cache's own newest meshes. */
    fun fine(mesh: TexturedMesh667): TexturedMesh667 {
        if (mesh.version == 15) return mesh
        require(mesh.version in 12..14) { "mesh version ${mesh.version}" }
        val by = if (mesh.version < 13) 4 else 1
        return mesh.copy(
            version = 15,
            vertices = mesh.vertices.map { v -> IntArray(3) { v[it] * by } },
            spaces =
                mesh.spaces.map { s ->
                    if (s.type == 0) return@map s
                    val scale = scales(s, mesh.version)
                    s.with(scale = intArrayOf(scale[0] * by, scale[1] * by, if (s.type == 1) scale[2] else scale[2] * by))
                },
        )
    }

    private fun scales(
        space: TexturedMesh667.Space,
        version: Int,
    ): IntArray {
        val widths = if (version >= 15) intArrayOf(3, 3, 3) else if (version == 14) intArrayOf(2, 3, 2) else intArrayOf(2, 2, 2)
        var at = 0
        return IntArray(3) { k -> (0 until widths[k]).fold(0) { acc, _ -> (acc shl 8) or (space.scale[at++].toInt() and 0xFF) } }
    }

    private fun TexturedMesh667.Space.with(
        def: IntArray = this.def,
        scale: IntArray = scales(this, 15),
    ) = TexturedMesh667.Space(
        type, def, scale.flatMap { v -> listOf((v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte()) }.toByteArray(), rotation, direction, offset,
    )

    private fun TexturedMesh667.copy(
        version: Int = this.version,
        vertices: List<IntArray> = this.vertices,
        colour: IntArray = this.colour,
        spaces: List<TexturedMesh667.Space> = this.spaces,
        vertexLabel: ByteArray? = this.vertexLabel,
        faceLabel: ByteArray? = this.faceLabel,
    ) = TexturedMesh667(version, vertices, faces, shading, priority, alpha, texture, space, colour, spaces, vertexLabel, faceLabel)

    /** Where two faces meet at a sharper angle than this (cosine) the edge stays an edge. */
    private const val CREASE = 0.1

    /**
     * PETHD-2912 (owner 2026-12-29: "scrap combat pet kan veel meer hd kwa uiterlijk"): every face in four, the new corners on the curve between the old ones
     * (curved PN triangles, Vlachos 2001). The corners it had stay where they are, with their labels, colours and textures: the same creature, only rounder.
     */
    fun rounded(mesh: TexturedMesh667): TexturedMesh667 {
        require(mesh.version == 15) { "make the mesh fine first" }
        val at = mesh.vertices.map { v -> DoubleArray(3) { v[it].toDouble() } }
        fun minus(a: DoubleArray, b: DoubleArray) = DoubleArray(3) { a[it] - b[it] }
        fun dot(a: DoubleArray, b: DoubleArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
        fun cross(a: DoubleArray, b: DoubleArray) = doubleArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
        fun unit(a: DoubleArray) = sqrt(dot(a, a)).let { n -> if (n == 0.0) a else DoubleArray(3) { a[it] / n } }
        val flat = mesh.faces.map { f -> cross(minus(at[f[1]], at[f[0]]), minus(at[f[2]], at[f[0]])) }
        // By place, not by number: a seam between two parts has its corners twice.
        val around = HashMap<List<Int>, ArrayList<Int>>()
        mesh.faces.forEachIndexed { i, f -> f.map { mesh.vertices[it].toList() }.distinct().forEach { around.getOrPut(it) { ArrayList() } += i } }
        fun normal(vertex: Int, face: Int): DoubleArray {
            val own = unit(flat[face])
            return unit(around.getValue(mesh.vertices[vertex].toList()).filter { dot(unit(flat[it]), own) > CREASE }.fold(DoubleArray(3)) { sum, f -> DoubleArray(3) { sum[it] + flat[f][it] } })
        }
        // An edge has the bend of both its faces, so the two sides keep touching.
        val bends = HashMap<Set<List<Int>>, ArrayList<DoubleArray>>()
        fun place(v: Int) = mesh.vertices[v].toList()
        fun edges(f: IntArray) = listOf(f[0] to f[1], f[1] to f[2], f[2] to f[0])
        mesh.faces.forEachIndexed { i, f ->
            for ((a, b) in edges(f)) {
                val along = minus(at[b], at[a])
                val na = normal(a, i)
                val nb = normal(b, i)
                val out = DoubleArray(3) { (dot(minus(at[a], at[b]), nb) * nb[it] + dot(along, na) * na[it]) / -8.0 }
                bends.getOrPut(setOf(place(a), place(b))) { ArrayList() } += out
            }
        }
        val vertices = ArrayList(mesh.vertices)
        val labels = mesh.vertexLabel?.toMutableList()
        val middle = HashMap<Pair<Int, Int>, Int>()
        val floor = mesh.vertices.maxOf { it[1] }
        fun between(a: Int, b: Int): Int =
            middle.getOrPut(minOf(a, b) to maxOf(a, b)) {
                val bend = bends.getValue(setOf(place(a), place(b))).let { all -> DoubleArray(3) { k -> all.sumOf { it[k] } / all.size } }
                vertices += IntArray(3) { k -> ((at[a][k] + at[b][k]) / 2 + bend[k]).roundToInt().let { if (k == 1) minOf(it, floor) else it } }
                labels?.add(labels[minOf(a, b)])
                vertices.size - 1
            }
        val faces = mesh.faces.flatMap { f -> edges(f).map { (a, b) -> between(a, b) }.let { (ab, bc, ca) -> listOf(intArrayOf(f[0], ab, ca), intArrayOf(ab, f[1], bc), intArrayOf(ca, bc, f[2]), intArrayOf(ab, bc, ca)) } }
        fun ByteArray.four() = ByteArray(size * 4) { this[it / 4] }
        fun IntArray.four() = IntArray(size * 4) { this[it / 4] }
        return TexturedMesh667(
            mesh.version, vertices, faces, mesh.shading?.four(), mesh.priority.four(), mesh.alpha?.four(), mesh.texture.four(), mesh.space.four(), mesh.colour.four(), mesh.spaces,
            labels?.toByteArray(), mesh.faceLabel?.four(),
        )
    }

    fun recoloured(
        mesh: TexturedMesh667,
        recolours: Map<Int, Int>,
    ) = mesh.copy(colour = IntArray(mesh.colour.size) { recolours[mesh.colour[it]] ?: mesh.colour[it] })

    /** Every face in the colour and see-through (0 = solid) of [paint]. */
    fun painted(
        mesh: TexturedMesh667,
        paint: (Int) -> Pair<Int, Int>,
    ): TexturedMesh667 {
        val painted = mesh.faces.indices.map(paint)
        return TexturedMesh667(
            mesh.version, mesh.vertices, mesh.faces, mesh.shading, mesh.priority, ByteArray(painted.size) { painted[it].second.toByte() }, mesh.texture, mesh.space,
            IntArray(painted.size) { painted[it].first }, mesh.spaces, mesh.vertexLabel, mesh.faceLabel,
        )
    }

    fun labels(mesh: TexturedMesh667): IntArray = IntArray(mesh.vertices.size) { i -> mesh.vertexLabel?.let { it[i].toInt() and 0xFF } ?: -1 }

    fun labelled(
        mesh: TexturedMesh667,
        label: (Int) -> Int,
    ) = mesh.copy(vertexLabel = ByteArray(mesh.vertices.size) { label(it).toByte() }, faceLabel = null)

    /** The faces whose three corners all pass [keep]; vertices only a texture space points at stay too. */
    fun cut(
        mesh: TexturedMesh667,
        keep: (Int) -> Boolean,
    ): TexturedMesh667 {
        return faces(mesh) { f -> mesh.faces[f].all(keep) }
    }

    /** The faces that pass [keep], with the vertices they need. */
    fun faces(
        mesh: TexturedMesh667,
        keep: (Int) -> Boolean,
    ): TexturedMesh667 {
        val faces = mesh.faces.indices.filter(keep)
        require(faces.isNotEmpty()) { "nothing left after the cut" }
        val spaces = faces.filter { mesh.texture[it] != 0 && mesh.space[it] != 0 }.map { mesh.space[it] - 1 }.toSortedSet().toList()
        val vertices = (faces.flatMap { mesh.faces[it].toList() } + spaces.filter { mesh.spaces[it].type == 0 }.flatMap { mesh.spaces[it].def.toList() }).toSortedSet().toList()
        val number = vertices.withIndex().associate { (to, from) -> from to to }
        fun ByteArray.pick(of: List<Int>) = ByteArray(of.size) { this[of[it]] }
        return TexturedMesh667(
            version = mesh.version,
            vertices = vertices.map { mesh.vertices[it] },
            faces = faces.map { f -> IntArray(3) { number.getValue(mesh.faces[f][it]) } },
            shading = mesh.shading?.pick(faces),
            priority = mesh.priority.pick(faces),
            alpha = mesh.alpha?.pick(faces),
            texture = IntArray(faces.size) { mesh.texture[faces[it]] },
            space = IntArray(faces.size) { i -> if (mesh.texture[faces[i]] == 0 || mesh.space[faces[i]] == 0) 0 else spaces.indexOf(mesh.space[faces[i]] - 1) + 1 },
            colour = IntArray(faces.size) { mesh.colour[faces[it]] },
            spaces = spaces.map { s -> mesh.spaces[s].let { if (it.type != 0) it else TexturedMesh667.Space(0, IntArray(3) { k -> number.getValue(it.def[k]) }) } },
            vertexLabel = mesh.vertexLabel?.pick(vertices),
            faceLabel = mesh.faceLabel?.pick(faces),
        )
    }

    /** Every vertex through [turn] (a rotation about the origin), times [scale], plus [shift]; the texture axes turn along. */
    fun moved(
        mesh: TexturedMesh667,
        scale: Double = 1.0,
        shift: DoubleArray = DoubleArray(3),
        turn: (DoubleArray) -> DoubleArray = { it },
    ): TexturedMesh667 {
        require(mesh.version == 15) { "make the mesh fine first" }
        fun turned(v: IntArray) = turn(DoubleArray(3) { v[it].toDouble() })
        return mesh.copy(
            vertices = mesh.vertices.map { v -> turned(v).let { q -> IntArray(3) { (q[it] * scale + shift[it]).roundToInt() } } },
            spaces =
                mesh.spaces.map { s ->
                    if (s.type == 0) return@map s
                    val axis = turned(IntArray(3) { s.def[it].toShort().toInt() })
                    val size = scales(s, 15)
                    s.with(
                        def = IntArray(3) { axis[it].roundToInt() and 0xFFFF },
                        scale = IntArray(3) { if (s.type == 1 && it == 2) size[it] else (size[it] * scale).roundToInt() },
                    )
                },
        )
    }

    /** A turn about the x axis: [degrees] below zero brings what points backwards (z) up. */
    /**
     * DUOPETS-2912: the 2007 forearm is shorter than ours: a sleeve of OSRS (labels 19 and 22) ends at -447, our hand and every glove begin at -424, and
     * a clown's gloves floated beside his arms. The part below the elbow is stretched until the cuff ends at [cuff], over the wrist.
     */
    fun longSleeves(
        mesh: TexturedMesh667,
        cuff: Int = -408,
    ): TexturedMesh667 {
        val labels = labels(mesh)
        val sleeve = mesh.vertices.filterIndexed { i, _ -> labels[i] in FOREARMS }
        val top = sleeve.minOf { it[1] }
        val end = sleeve.maxOf { it[1] }
        return mesh.copy(
            vertices =
                mesh.vertices.mapIndexed { i, v ->
                    if (labels[i] in FOREARMS) intArrayOf(v[0], top + (v[1] - top) * (cuff - top) / (end - top), v[2]) else v
                },
        )
    }

    private val FOREARMS = setOf(19, 22)

    private fun aboutX(degrees: Double): (DoubleArray) -> DoubleArray {
        val c = cos(Math.toRadians(degrees))
        val s = sin(Math.toRadians(degrees))
        return { v -> doubleArrayOf(v[0], v[1] * c - v[2] * s, v[1] * s + v[2] * c) }
    }

    private fun centre(points: List<IntArray>) = DoubleArray(3) { k -> points.sumOf { it[k].toDouble() } / points.size }

    /** [weapon] (a worn model) gripped at the end of its hilt - what lies within [grip] of its rearmost point - and put in a hand at [hand]. */
    fun inHand(
        weapon: TexturedMesh667,
        grip: Int,
        degrees: Double,
        hand: DoubleArray,
        label: Int,
        /** The hilt behind the guard (z above 0) this much further in: a two-hander's hilt sticks out behind a small hand. */
        shorten: Int = 0,
    ): TexturedMesh667 {
        val mesh = fine(weapon).let { m -> m.copy(vertices = m.vertices.map { if (it[2] > 0) intArrayOf(it[0], it[1], it[2] - shorten) else it }) }
        val rear = mesh.vertices.maxOf { it[2] }
        val hilt = centre(mesh.vertices.filter { it[2] > rear - grip })
        val gripped = moved(mesh, shift = DoubleArray(3) { -hilt[it] })
        return labelled(moved(gripped, shift = hand, turn = aboutX(degrees))) { label }
    }

    /**
     * A joint turns about the middle of all vertices with its label, so a weapon on the label of a joint would move the joint. This adds to
     * [mesh] flat (never drawn) faces on the other side of [pivot], half as far and twice as many, which keep that middle at [pivot].
     */
    fun counterweight(
        mesh: TexturedMesh667,
        pivot: DoubleArray,
        label: Int,
    ): TexturedMesh667 {
        // The client joins vertices on the same spot into one, so spots count once and every weight gets a spot of its own.
        val spots = mesh.vertices.map { it.toList() }.toMutableSet()
        val weights = ArrayList<IntArray>()
        for (spot in spots.toList()) {
            repeat(2) {
                val at = IntArray(3) { (pivot[it] - (spot[it] - pivot[it]) / 2).roundToInt() }
                while (!spots.add(at.toList())) at[2]++
                weights += at
            }
        }
        while (weights.size % 3 != 0) weights += weights.last()
        val base = mesh.vertices.size
        val extra = weights.size / 3
        fun ByteArray.more(value: Int) = this + ByteArray(extra) { value.toByte() }
        return TexturedMesh667(
            version = mesh.version,
            vertices = mesh.vertices + weights,
            faces = mesh.faces + (0 until extra).map { i -> IntArray(3) { base + i * 3 + it } },
            shading = mesh.shading?.more(0),
            priority = mesh.priority.more(0),
            // Fully see-through: three weights are a real triangle, it must never show.
            alpha = (mesh.alpha ?: ByteArray(mesh.faces.size)).more(255),
            texture = mesh.texture + IntArray(extra),
            space = mesh.space + IntArray(extra),
            colour = mesh.colour + IntArray(extra),
            spaces = mesh.spaces,
            vertexLabel = (mesh.vertexLabel ?: error("label the weapon first")) + ByteArray(weights.size) { label.toByte() },
        )
    }

    /** A piece of a model for another skeleton: [labels] = its own label to the new one, [REST] = every label not named; null = it keeps its own. */
    class Limb(
        val mesh: TexturedMesh667,
        val labels: Map<Int, Int>? = null,
    )

    /** [limbs] as one mesh, each with its labels ([TexturedMesh667.merge] is for icons and drops them). */
    fun rigged(limbs: List<Limb>): TexturedMesh667 {
        val rig =
            limbs.flatMap { limb ->
                labels(limb.mesh).map { own ->
                    if (limb.labels == null) own else requireNotNull(limb.labels[own] ?: limb.labels[REST]) { "label $own has no counterpart on the new skeleton" }
                }
            }
        return labelled(TexturedMesh667.merge(limbs.map { it.mesh }, opaque = false)) { rig[it] }
    }

    /** Every label of a [Limb] that is not named itself. */
    const val REST = -1

    /** The human skeleton's label of the right hand, and of what it holds. */
    private const val RIGHT_HAND = 196
    private const val HELD = 50

    /**
     * SPELER-20261227-8/9/12 (owner: the gnome and Perdu "slaat niet goed met zn wapen"): the gnome and the dwarf skeleton have no move for a
     * two-handed sword, so a small body gets the labels of a man's and stands, walks and fights as a player does. A joint turns about the
     * middle of the vertices with its label: [joints] (in the body's own units) adds the joints it has no vertices for, as faces nobody sees.
     * The body becomes [scale] times as large (about a man, whom the moves are made for; the npc's resize makes him small again).
     *
     * [weapon] is a worn model; its [hilt] point (in the units of a man) comes in the middle of the right hand, [weaponScale]
     * times as large.
     */
    fun onHumanRig(
        limbs: List<Limb>,
        scale: Double,
        weapon: TexturedMesh667,
        hilt: DoubleArray,
        weaponScale: Double,
        joints: Map<Int, DoubleArray> = emptyMap(),
    ): TexturedMesh667 {
        val bodyPart = rigged(limbs.map { Limb(moved(it.mesh, scale), it.labels) })
        val vertices = bodyPart.vertices
        val rig = labels(bodyPart)
        val hand = vertices.indices.filter { rig[it] == RIGHT_HAND }.map { vertices[it] }
        val grip = DoubleArray(3) { k -> (hand.minOf { it[k] } + hand.maxOf { it[k] }) / 2.0 }
        val body = rigged(listOf(Limb(bodyPart), Limb(moved(weapon, weaponScale, DoubleArray(3) { grip[it] - hilt[it] * weaponScale }), mapOf(REST to HELD))))
        val bodyLabels = labels(body)
        val spots = joints.entries.flatMap { (label, at) -> listOf(-1, 0, 1).map { dx -> label to IntArray(3) { k -> (at[k] * scale).roundToInt() + if (k == 0) dx else 0 } } }
        val base = body.vertices.size
        val extra = joints.size
        fun ByteArray.more(value: Int) = this + ByteArray(extra) { value.toByte() }
        return TexturedMesh667(
            version = body.version,
            vertices = body.vertices + spots.map { it.second },
            faces = body.faces + (0 until extra).map { i -> IntArray(3) { base + i * 3 + it } },
            shading = body.shading?.more(0),
            priority = body.priority.more(0),
            alpha = (body.alpha ?: ByteArray(body.faces.size)).more(255),
            texture = body.texture + IntArray(extra),
            space = body.space + IntArray(extra),
            colour = body.colour + IntArray(extra),
            spaces = body.spaces,
            vertexLabel = ByteArray(base + spots.size) { (if (it < base) bodyLabels[it] else spots[it - base].first).toByte() },
        )
    }

    /** [parts] of a body as a dialogue head: made [height] high, its middle where a 667 head has it, everything on [HEAD_LABEL] but the [jaw]. */
    fun head(
        parts: TexturedMesh667,
        height: Double = HEAD_HEIGHT,
        /** The body looks towards positive x (the chicken) and is turned to look ahead. */
        sideways: Boolean = false,
        /** Vertices of the lower jaw: by their label in the body, or by their place in the finished head. */
        jaw: (label: Int, place: IntArray) -> Boolean = { _, _ -> false },
    ): TexturedMesh667 {
        val body = labels(parts)
        val turned = if (sideways) moved(parts) { v -> doubleArrayOf(v[2], v[1], -v[0]) } else parts
        val drawn = turned.faces.flatMap { it.toList() }.distinct().map { turned.vertices[it] }
        val low = IntArray(3) { k -> drawn.minOf { it[k] } }
        val high = IntArray(3) { k -> drawn.maxOf { it[k] } }
        val scale = height / (high[1] - low[1])
        val out = moved(turned, scale, DoubleArray(3) { k -> -(low[k] + high[k]) / 2.0 * scale - if (k == 1) 30 else 0 })
        return labelled(out) { if (jaw(body[it], out.vertices[it])) JAW_LABEL else HEAD_LABEL }
    }
}
