package gg.rsmod.game.tools.importer

/**
 * QUEENS-2712 (owner 2026-12-27): the bodies of Lil' Spooky Queen and Lil' Ghost Queen, put together from what a woman wears in the 667 cache.
 *
 * Spooky (his choice): Hooded slayer helmet 25991, Necromancer robes 21477 and 21479, Necromancer's air staff 21500 with its skull, Zanik's
 * crossbow 14684 in the other hand; bony hands of the Skeleton gloves 9922. Ghost: the Christmas ghost outfit 15422, 15423, 15425 with the Heavy
 * ballista (or) 23034 and the Ghostly gloves 6110. Neither has feet: they float ([LIFT]).
 */
object QueenMeshes {
    /** A skeleton (npc 90): one tile, the human skeleton, no colours or heads of its own that would show on her. */
    const val SOURCE = 90

    /** How far above the ground, in units of a man of about 820. */
    const val LIFT = 105.0

    /** Face alpha (0 = solid, 255 = gone): a ghost as the Barrows brothers are, and what is left of her when she fades away. */
    const val GHOSTLY = 60
    const val FADED = 205

    /** Item opcode 126, the place of a held model on a woman's body. */
    private val HELD = doubleArrayOf(12.0, -44.0, 24.0)

    /** The human skeleton's label of what the right hand holds, and of a shield. */
    private const val LEFT_HELD = 161

    private fun rebuilt(
        mesh: TexturedMesh667,
        faces: List<IntArray> = mesh.faces,
        alpha: ByteArray? = mesh.alpha,
        priority: ByteArray = mesh.priority,
    ) = TexturedMesh667(
        mesh.version, mesh.vertices, faces, mesh.shading, priority, alpha, mesh.texture, mesh.space, mesh.colour, mesh.spaces, mesh.vertexLabel, mesh.faceLabel,
    )

    /** [mesh] on the other side of the body, its faces still outside. */
    private fun mirrored(mesh: TexturedMesh667): TexturedMesh667 =
        PetMeshes.moved(mesh) { v -> doubleArrayOf(-v[0], v[1], v[2]) }.let { m -> rebuilt(m, faces = m.faces.map { intArrayOf(it[2], it[1], it[0]) }) }

    /** Every face at least [alpha] see-through. */
    private fun veiled(
        mesh: TexturedMesh667,
        alpha: Int,
    ) = rebuilt(mesh, alpha = ByteArray(mesh.faces.size) { maxOf(mesh.alpha?.get(it)?.toInt()?.and(0xFF) ?: 0, alpha).toByte() })

    private fun limb(mesh: TexturedMesh667) = PetMeshes.Limb(mesh)

    private fun held(
        m: DonatorPetTool.Meshes,
        model: Int,
    ) = PetMeshes.moved(m.read(model), shift = HELD)

    private fun lifted(mesh: TexturedMesh667) = PetMeshes.moved(mesh, shift = doubleArrayOf(0.0, -LIFT, 0.0))

    /** The helmet with the bit of chin and neck under it in black: a living face inside spoils it. */
    private fun helmet(m: DonatorPetTool.Meshes) = PetMeshes.recoloured(m.read(71276), listOf(0x11C6, 0x143D, 0x144A).associateWith { 0x0008 })

    fun spooky(m: DonatorPetTool.Meshes): TexturedMesh667 {
        val crossbow = mirrored(held(m, 46106))
        return lifted(
            PetMeshes.rigged(
                listOf(limb(helmet(m))) + listOf(45240, 45229, 19192).map { limb(m.read(it)) } + listOf(534, 44837).map { limb(held(m, it)) } +
                    PetMeshes.Limb(crossbow, mapOf(PetMeshes.REST to LEFT_HELD)),
            ),
        )
    }

    /** Two blue lights in the dark of the hood (owner: glowing eyes), just before the black that closes it. */
    private fun eyes(alpha: Int): TexturedMesh667 {
        val vertices = ArrayList<IntArray>()
        val faces = ArrayList<IntArray>()
        val colour = ArrayList<Int>()
        for (side in listOf(-1, 1)) {
            fun eye(
                w: Int,
                h: Int,
                z: Int,
                shade: Int,
            ) {
                val at = vertices.size
                // The outer corner a little higher than the inner one: angry.
                listOf(-w to -side * h / 2, 0 to -h, w to side * h / 2, 0 to h).forEach { (x, y) -> vertices += intArrayOf(side * 15 + x, EYE_HEIGHT + y, z) }
                // Both ways round: a flat face is only drawn from its front.
                listOf(intArrayOf(0, 1, 2), intArrayOf(0, 2, 3), intArrayOf(2, 1, 0), intArrayOf(3, 2, 0)).forEach { f -> faces += intArrayOf(at + f[0], at + f[1], at + f[2]); colour += shade }
            }
            eye(11, 8, EYE_DEPTH, 0x83B2)
            eye(5, 4, EYE_DEPTH - 2, 0x82F8)
        }
        val count = faces.size
        return TexturedMesh667(
            15, vertices, faces, ByteArray(count) { 1 }, ByteArray(count) { 10 }, ByteArray(count) { alpha.toByte() }, IntArray(count), IntArray(count), colour.toIntArray(),
            emptyList(), ByteArray(vertices.size) { 1 },
        )
    }

    private const val EYE_HEIGHT = -732
    private const val EYE_DEPTH = -57

    fun ghost(
        m: DonatorPetTool.Meshes,
        alpha: Int,
    ): TexturedMesh667 {
        val body = veiled(PetMeshes.rigged(listOf(51319, 51321, 51318, 51320, 8385).map { limb(m.read(it)) }), alpha)
        // Her weapon and her eyes stay clear until she fades away herself.
        val clear = if (alpha == FADED) FADED else 0
        return lifted(PetMeshes.rigged(listOf(body, veiled(held(m, 44235), clear), eyes(clear / 2)).map { limb(it) }))
    }

    /** On the ground again, for the inventory icon. */
    fun grounded(mesh: TexturedMesh667) = PetMeshes.moved(mesh, shift = doubleArrayOf(0.0, LIFT, 0.0))

    fun spookyHead(m: DonatorPetTool.Meshes) = PetMeshes.head(helmet(m)) { _, at -> at[1] > 260 && at[2] < -100 }

    fun ghostHead(m: DonatorPetTool.Meshes) = PetMeshes.head(PetMeshes.rigged(listOf(m.read(51319), eyes(0)).map { limb(it) })) { _, at -> at[1] > 200 && at[2] < -100 }

    fun hopelessHead(m: DonatorPetTool.Meshes) =
        m.read(14283).let { body ->
            val labels = PetMeshes.labels(body)
            PetMeshes.head(PetMeshes.cut(body) { labels[it] in 0..4 || labels[it] == 14 }) { label, _ -> label in 3..4 }
        }.let { rebuilt(it, priority = ByteArray(it.faces.size)) }

    fun reaperHead(m: DonatorPetTool.Meshes) =
        m.read(14282).let { body ->
            val labels = PetMeshes.labels(body)
            PetMeshes.head(PetMeshes.cut(body) { labels[it] in REAPER_HEAD }) { label, _ -> label == 6 }
        }

    private val REAPER_HEAD = setOf(6, 7, 8, 9, 10, 11, 13)
}
