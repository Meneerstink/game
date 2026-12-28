package gg.rsmod.game.tools.importer

import java.io.ByteArrayOutputStream

/**
 * BARROWS-PETS-2 (owner 2026-12-26, the pets' inventory icons: "ik wil de originele maar hogere kwaliteit"): several revision-667 meshes
 * as one, textures and all. [ModelData] / [Rev667ModelEncoder] write no complex texture mappings, so the merged icons had lost every
 * texture and were one flat purple; this keeps the mapping blocks as they are in the source and only renumbers what points at vertices.
 *
 * Layout: the client's `Mesh.decodeNew` (footer -1, -1). [decode] then [encode] gives the bytes back exactly for a mesh whose faces and
 * vertices were written the usual way; [DonatorPetTool] checks the content of every merge by reading it back.
 */
class TexturedMesh667(
    val version: Int,
    val vertices: List<IntArray>,
    val faces: List<IntArray>,
    val shading: ByteArray?,
    val priority: ByteArray,
    val alpha: ByteArray?,
    /** Texture id + 1 per face, 0 = none. */
    val texture: IntArray,
    /** Texture space + 1 per face, 0 = none (written for textured faces only). */
    val space: IntArray,
    val colour: IntArray,
    val spaces: List<Space>,
    /** Skin label per vertex / per face, what an animation moves; null = none (an icon). */
    val vertexLabel: ByteArray? = null,
    val faceLabel: ByteArray? = null,
) {
    /** One texture space: [type] 0 points at three vertices, 1-3 carry an axis and [scale] / [rotation] / [direction] / [offset] bytes. */
    class Space(
        val type: Int,
        val def: IntArray,
        val scale: ByteArray = EMPTY,
        val rotation: Byte = 0,
        val direction: Byte = 0,
        val offset: ByteArray = EMPTY,
    )

    fun encode(): ByteArray {
        require(spaces.size <= 255) { "${spaces.size} texture spaces do not fit one mesh" }
        val kinds = spaces.map { if (it.type == 2) 0 else if (it.type == 0) 2 else 1 }
        require(kinds == kinds.sorted()) { "the client reads box, other complex, planar texture spaces in that order: ${spaces.map { it.type }}" }
        val flags = ByteArrayOutputStream()
        val axes = Array(3) { ByteArrayOutputStream() }
        var last = intArrayOf(0, 0, 0)
        for (v in vertices) {
            var mask = 0
            for (k in 0..2) {
                if (v[k] == last[k]) continue
                mask = mask or (1 shl k)
                smart(axes[k], v[k] - last[k])
            }
            flags.write(mask)
            last = v
        }
        val indices = ByteArrayOutputStream()
        var previous = 0
        for (f in faces) {
            for (vertex in f) {
                smart(indices, vertex - previous)
                previous = vertex
            }
        }
        val faceSpace = ByteArrayOutputStream()
        val out = ByteArrayOutputStream()
        spaces.forEach { out.write(it.type) }
        out.write(flags.toByteArray())
        shading?.let { out.write(it) }
        repeat(faces.size) { out.write(1) }
        out.write(priority)
        faceLabel?.let { out.write(it) }
        vertexLabel?.let { out.write(it) }
        alpha?.let { out.write(it) }
        out.write(indices.toByteArray())
        texture.forEach { u16(out, it) }
        if (spaces.isNotEmpty()) faces.indices.forEach { if (texture[it] != 0) faceSpace.write(space[it]) }
        out.write(faceSpace.toByteArray())
        colour.forEach { u16(out, it) }
        axes.forEach { out.write(it.toByteArray()) }
        val complex = spaces.filter { it.type != 0 }
        spaces.filter { it.type == 0 }.forEach { s -> s.def.forEach { u16(out, it) } }
        complex.forEach { s -> s.def.forEach { u16(out, it) } }
        complex.forEach { out.write(it.scale) }
        complex.forEach { out.write(it.rotation.toInt()) }
        complex.forEach { out.write(it.direction.toInt()) }
        complex.forEach { out.write(it.offset) }
        if (version != 12) out.write(version)
        u16(out, vertices.size)
        u16(out, faces.size)
        out.write(spaces.size)
        out.write((if (shading != null) 1 else 0) or (if (version != 12) 8 else 0))
        out.write(255)
        out.write(if (alpha != null) 1 else 0)
        out.write(if (faceLabel != null) 1 else 0)
        out.write(1)
        out.write(if (vertexLabel != null) 1 else 0)
        axes.forEach { u16(out, it.size()) }
        u16(out, indices.size())
        u16(out, faceSpace.size())
        out.write(0xFF)
        out.write(0xFF)
        return out.toByteArray()
    }

    /** The same mesh: every value a client reads. */
    fun sameAs(other: TexturedMesh667): Boolean =
        version == other.version && vertices.size == other.vertices.size && vertices.indices.all { vertices[it].contentEquals(other.vertices[it]) } &&
            faces.size == other.faces.size && faces.indices.all { faces[it].contentEquals(other.faces[it]) } &&
            (shading ?: EMPTY).contentEquals(other.shading ?: EMPTY) && priority.contentEquals(other.priority) &&
            (alpha ?: EMPTY).contentEquals(other.alpha ?: EMPTY) && texture.contentEquals(other.texture) && space.contentEquals(other.space) &&
            (vertexLabel ?: EMPTY).contentEquals(other.vertexLabel ?: EMPTY) && (faceLabel ?: EMPTY).contentEquals(other.faceLabel ?: EMPTY) &&
            colour.contentEquals(other.colour) && spaces.size == other.spaces.size &&
            spaces.indices.all { i ->
                val a = spaces[i]
                val b = other.spaces[i]
                a.type == b.type && a.def.contentEquals(b.def) && a.scale.contentEquals(b.scale) && a.rotation == b.rotation &&
                    a.direction == b.direction && a.offset.contentEquals(b.offset)
            }

    companion object {
        private val EMPTY = ByteArray(0)

        private fun u16(
            out: ByteArrayOutputStream,
            value: Int,
        ) {
            out.write((value ushr 8) and 0xFF)
            out.write(value and 0xFF)
        }

        private fun smart(
            out: ByteArrayOutputStream,
            value: Int,
        ) {
            if (value in -64..63) {
                out.write(value + 64)
            } else {
                require(value in -16384..16383) { "delta $value does not fit" }
                u16(out, value + 49152)
            }
        }

        private class Reader(
            val data: ByteArray,
            var at: Int,
        ) {
            fun u8(): Int = data[at++].toInt() and 0xFF

            fun u16(): Int = (u8() shl 8) or u8()

            fun smart(): Int = if ((data[at].toInt() and 0xFF) < 128) u8() - 64 else u16() - 49152

            fun bytes(count: Int): ByteArray = data.copyOfRange(at, at + count).also { at += count }
        }

        /** [bare] reads a mesh with particles or billboards (the rev-667 max cape) without them; they are never carried over. */
        fun decode(data: ByteArray, bare: Boolean = false): TexturedMesh667 {
            check(data[data.size - 1].toInt() == -1 && data[data.size - 2].toInt() == -1) { "not a decodeNew mesh" }
            val h = Reader(data, data.size - 23)
            val vertexCount = h.u16()
            val faceCount = h.u16()
            val spaceCount = h.u8()
            val globalFlags = h.u8()
            check(bare || globalFlags and 0x6 == 0) { "particles / billboards are not carried over" }
            val version = if (globalFlags and 8 != 0) data[data.size - 24].toInt() and 0xFF else 12
            val priorityFlag = h.u8()
            val alphaFlag = h.u8()
            val groupFlag = h.u8()
            val textureFlag = h.u8()
            val labelFlag = h.u8()
            val axisSizes = IntArray(3) { h.u16() }
            val indexSize = h.u16()
            val spaceSize = h.u16()

            val r = Reader(data, 0)
            val types = r.bytes(spaceCount)
            val vertexFlags = r.bytes(vertexCount)
            val shading = if (globalFlags and 1 != 0) r.bytes(faceCount) else null
            val faceTypes = r.bytes(faceCount)
            val priority = if (priorityFlag == 255) r.bytes(faceCount) else ByteArray(faceCount) { priorityFlag.toByte() }
            val faceLabel = if (groupFlag == 1) r.bytes(faceCount) else null
            val vertexLabel = if (labelFlag == 1) r.bytes(vertexCount) else null
            val alpha = if (alphaFlag == 1) r.bytes(faceCount) else null
            val indices = Reader(data, r.at).also { r.at += indexSize }
            val texture = if (textureFlag == 1) IntArray(faceCount) { r.u16() } else IntArray(faceCount)
            val spaceBytes = Reader(data, r.at).also { r.at += spaceSize }
            val space = IntArray(faceCount) { if (spaceCount > 0 && texture[it] != 0) spaceBytes.u8() else 0 }
            val colour = IntArray(faceCount) { r.u16() }
            val axes = Array(3) { k -> Reader(data, r.at).also { r.at += axisSizes[k] } }
            var last = intArrayOf(0, 0, 0)
            val vertices =
                List(vertexCount) { i ->
                    val mask = vertexFlags[i].toInt()
                    IntArray(3) { k -> last[k] + if (mask shr k and 1 != 0) axes[k].smart() else 0 }.also { last = it }
                }
            var a = 0
            var b = 0
            var c = 0
            var previous = 0
            fun next(): Int = (previous + indices.smart()).also { previous = it }
            val faces =
                List(faceCount) { i ->
                    when (faceTypes[i].toInt()) {
                        1 -> {
                            a = next()
                            b = next()
                            c = next()
                        }
                        2 -> {
                            b = c
                            c = next()
                        }
                        3 -> {
                            a = c
                            c = next()
                        }
                        4 -> {
                            val swap = a
                            a = b
                            b = swap
                            c = next()
                        }
                        else -> error("face type ${faceTypes[i]}")
                    }
                    intArrayOf(a, b, c)
                }

            val planar = types.count { it.toInt() == 0 }
            val complex = spaceCount - planar
            val cubes = types.count { it.toInt() == 2 }
            val scaleSize = if (version == 14) 7 else if (version >= 15) 9 else 6
            val planarDefs = Reader(data, r.at)
            val complexDefs = Reader(data, planarDefs.at + planar * 6)
            val scales = Reader(data, complexDefs.at + complex * 6)
            val rotations = Reader(data, scales.at + complex * scaleSize)
            val directions = Reader(data, rotations.at + complex)
            val offsets = Reader(data, directions.at + complex)
            val end = offsets.at + complex + cubes * 2
            check(end == data.size - 23 - (if (version != 12) 1 else 0) || (bare && end < data.size - 23)) { "texture spaces end at $end of ${data.size}" }
            val spaces =
                types.map { t ->
                    val type = t.toInt()
                    if (type == 0) {
                        Space(0, IntArray(3) { planarDefs.u16() })
                    } else {
                        Space(
                            type, IntArray(3) { complexDefs.u16() }, scales.bytes(scaleSize), rotations.bytes(1)[0], directions.bytes(1)[0],
                            offsets.bytes(if (type == 2) 3 else 1),
                        )
                    }
                }
            return TexturedMesh667(version, vertices, faces, shading, priority, alpha, texture, space, colour, spaces, vertexLabel, faceLabel)
        }

        /** [parts] as one mesh in their order, without labels (they are for an icon, or labelled afterwards); [opaque] leaves the see-through faces out of account (a ghost icon is a dark blot). */
        fun merge(
            parts: List<TexturedMesh667>,
            opaque: Boolean,
        ): TexturedMesh667 {
            val version = parts.first().version
            check(parts.all { it.version == version }) { "meshes of versions ${parts.map { it.version }}" }
            val vertexBase = parts.runningFold(0) { sum, p -> sum + p.vertices.size }
            // The client sizes its mapping arrays per kind and indexes them with the space's own number, so the order is fixed: box (2),
            // the other complex ones (1, 3), planar (0). Meshes simply put behind each other gave "Index 13 out of bounds for length 10".
            val order =
                parts.flatMapIndexed { i, p -> p.spaces.indices.map { i to it } }.sortedBy { (i, s) ->
                    when (parts[i].spaces[s].type) {
                        2 -> 0
                        0 -> 2
                        else -> 1
                    }
                }
            val numberOf = order.withIndex().associate { (number, key) -> key to number }
            fun <T> each(pick: (Int, TexturedMesh667) -> List<T>): List<T> = parts.flatMapIndexed { i, p -> pick(i, p) }
            return TexturedMesh667(
                version = version,
                vertices = each { _, p -> p.vertices },
                faces = each { i, p -> p.faces.map { f -> IntArray(3) { f[it] + vertexBase[i] } } },
                shading = if (parts.all { it.shading == null }) null else each { _, p -> (p.shading ?: ByteArray(p.faces.size)).toList() }.toByteArray(),
                priority = each { _, p -> p.priority.toList() }.toByteArray(),
                alpha = if (opaque || parts.all { it.alpha == null }) null else each { _, p -> (p.alpha ?: ByteArray(p.faces.size)).toList() }.toByteArray(),
                texture = each { _, p -> p.texture.toList() }.toIntArray(),
                space = each { i, p -> p.space.map { if (it == 0) 0 else numberOf.getValue(i to it - 1) + 1 } }.toIntArray(),
                colour = each { _, p -> p.colour.toList() }.toIntArray(),
                spaces =
                    order.map { (i, number) ->
                        val space = parts[i].spaces[number]
                        if (space.type != 0) space else Space(0, IntArray(3) { space.def[it] + vertexBase[i] })
                    },
            )
        }
    }
}
