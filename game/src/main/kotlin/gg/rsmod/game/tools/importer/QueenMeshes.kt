package gg.rsmod.game.tools.importer

/**
 * QUEENS-2712 (owner 2026-12-27): the bodies of the Witch (first called Queen of Bones) and Haunted Queen, put together from what a woman wears in the 667 cache.
 *
 * Spooky (his choice): Hooded slayer helmet 25991, bony hands of the Skeleton gloves 9922; since PETFIJN-2712 the Mystic robes (dusk) 26098 and
 * 26100, the Staff of the dead 22759 and the Unholy book (or) 26130, the Imbued ancient cape 24749 and the Occult necklace 22328.
 * Ghost: the Christmas ghost outfit 15422, 15423, 15425 with the Heavy ballista (or) 23034 and the Ghostly gloves 6110, over it the Masori
 * assembler 23068 and the Amulet of power 1731 (owner: "geef de lil ghost queen een masori assembler en een amulet of power"). Neither has feet:
 * they float ([LIFT]).
 */
object QueenMeshes {
    /** A skeleton (npc 90): one tile, the human skeleton, no colours or heads of its own that would show on her. */
    const val SOURCE = 90

    /** How far above the ground, in units of a man of about 820. */
    const val LIFT = 105.0

    /** Face alpha (0 = solid, 255 = gone): a ghost as the Barrows brothers are, and what is left of her when she fades away. */
    const val GHOSTLY = 60
    const val FADED = 205

    /** Item opcode 126, the place of a held model on a woman's body: the ballista's, and that of the Staff of the dead and the Unholy book (or). */
    private val HELD = doubleArrayOf(12.0, -44.0, 24.0)
    private val HELD_LOW = doubleArrayOf(0.0, -68.0, 24.0)

    private fun rebuilt(
        mesh: TexturedMesh667,
        faces: List<IntArray> = mesh.faces,
        alpha: ByteArray? = mesh.alpha,
        priority: ByteArray = mesh.priority,
    ) = TexturedMesh667(
        mesh.version, mesh.vertices, faces, mesh.shading, priority, alpha, mesh.texture, mesh.space, mesh.colour, mesh.spaces, mesh.vertexLabel, mesh.faceLabel,
    )

    /** Every face at least [alpha] see-through. */
    private fun veiled(
        mesh: TexturedMesh667,
        alpha: Int,
    ) = rebuilt(mesh, alpha = ByteArray(mesh.faces.size) { maxOf(mesh.alpha?.get(it)?.toInt()?.and(0xFF) ?: 0, alpha).toByte() })

    private fun limb(mesh: TexturedMesh667) = PetMeshes.Limb(mesh)

    private fun held(
        m: DonatorPetTool.Meshes,
        model: Int,
        place: DoubleArray = HELD,
    ) = PetMeshes.moved(worn(m, model), shift = place)

    /** [model] in the colours of the item it belongs to (item opcode 40): the bare model of the book is green, not red. */
    private fun worn(
        m: DonatorPetTool.Meshes,
        model: Int,
    ) = m.read(model).let { mesh -> ITEM_COLOURS[model]?.let { PetMeshes.recoloured(mesh, it) } ?: mesh }

    private fun lifted(mesh: TexturedMesh667) = PetMeshes.moved(mesh, shift = doubleArrayOf(0.0, -LIFT, 0.0))

    /** The rev-667 slayer helmet (worn by a woman) in the colours of the Hooded slayer helmet (UITERLIJK-667, look667/items.tsv 25991). */
    private const val SLAYER_HELM = 14112
    private val HOODED_SLAYER =
        mapOf(19 to 7, 30 to 7, 31 to 7, 32 to 8, 36 to 9, 40 to 10, 43 to 10, 44 to 11, 48 to 11, 52 to 12, 64 to 17, 73 to 19, 82 to 22, 93 to 24,
        10378 to 36, 10258 to 24, 10266 to 35, 3217 to 13, 3223 to 17, 3228 to 21, 7483 to 5183, 7496 to 5197, 0 to 924)

    /** The helmet with the bit of chin and neck under it in black: a living face inside spoils it. */
    private fun helmet(m: DonatorPetTool.Meshes) = PetMeshes.recoloured(m.read(SLAYER_HELM), HOODED_SLAYER + listOf(SKIN, 0x143D, 0x144A, 4540, 4550).associateWith { 0x0008 })

    /**
     * QUEEN-OF-BONES-2812 / HAUNTED-QUEEN-GLOED-2812 (owner 2026-12-28: "een soort van gouden gloed onder de queen of bones", "geef haunted queen
     * ook een gloed onder haar als ze zweeft"): the round glow the cache has for the floor (model 15468 of spotanim 3235), lying still under her
     * while she goes up and down. In two sizes, so it is brightest right below her.
     */
    fun glowing(
        m: DonatorPetTool.Meshes,
        body: TexturedMesh667,
        rim: Int,
        heart: Int,
    ): TexturedMesh667 {
        fun ring(
            scale: Double,
            height: Double,
            colour: Int,
        ) = PetMeshes.recoloured(PetMeshes.moved(PetMeshes.fine(m.read(FLOOR_GLOW)), scale, doubleArrayOf(0.0, height, 0.0)), mapOf(0 to colour))
        val glow = PetMeshes.rigged(listOf(limb(ring(1.45, -2.0, rim)), limb(ring(0.95, -8.0, heart))))
        val floor = rebuilt(PetMeshes.labelled(glow) { GLOW_LABEL }, priority = ByteArray(glow.faces.size))
        return PetMeshes.rigged(listOf(limb(floor), limb(body)))
    }

    private const val FLOOR_GLOW = 15468

    /** No bone of the human skeleton moves this label, so the glow stays on the floor. */
    private const val GLOW_LABEL = 255

    /** Gold, and the pale blue of the ghost outfit. */
    const val GOLD = 0x1F4C
    const val GOLD_HEART = 0x1F60
    private const val GHOST_BLUE = 0x7E54
    private const val GHOST_HEART = 0x7E68
    private val GLOW_COLOURS = setOf(GOLD, GOLD_HEART, GHOST_BLUE, GHOST_HEART)

    fun spooky(m: DonatorPetTool.Meshes): TexturedMesh667 {
        val body =
            PetMeshes.rigged(
                listOf(limb(helmet(m))) + (MYSTIC_DUSK + listOf(19192, ANCIENT_CAPE, OCCULT)).map { limb(worn(m, it)) } +
                    listOf(STAFF_OF_THE_DEAD, UNHOLY_BOOK).map { limb(held(m, it, HELD_LOW)) },
            )
        return glowing(m, lifted(body), GOLD, GOLD_HEART)
    }

    /** Two red lights in the dark of the hood (owner: glowing eyes, then "rode ogen ipv blauw"), just before the black that closes it. */
    fun eyes(
        alpha: Int,
        glare: Int = EYE,
        heart: Int = EYE_HEART,
        height: Int = EYE_HEIGHT,
        depth: Int = EYE_DEPTH,
        apart: Int = 15,
        width: Int = 11,
    ): TexturedMesh667 {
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
                listOf(-w to -side * h / 2, 0 to -h, w to side * h / 2, 0 to h).forEach { (x, y) -> vertices += intArrayOf(side * apart + x, height + y, z) }
                // Both ways round: a flat face is only drawn from its front.
                listOf(intArrayOf(0, 1, 2), intArrayOf(0, 2, 3), intArrayOf(2, 1, 0), intArrayOf(3, 2, 0)).forEach { f -> faces += intArrayOf(at + f[0], at + f[1], at + f[2]); colour += shade }
            }
            eye(width, width * 3 / 4, depth, glare)
            eye(5, 4, depth - 2, heart)
        }
        val count = faces.size
        return TexturedMesh667(
            15, vertices, faces, ByteArray(count) { 1 }, ByteArray(count) { 10 }, ByteArray(count) { alpha.toByte() }, IntArray(count), IntArray(count), colour.toIntArray(),
            emptyList(), ByteArray(vertices.size) { 1 },
        )
    }

    private const val EYE_HEIGHT = -732
    private const val EYE_DEPTH = -57

    /** Hue 0, full saturation; the heart of the eye brighter. */
    private const val EYE = 0x03A8
    private const val EYE_HEART = 0x03C8

    private const val ANCIENT_CAPE = 66082
    private const val ASSEMBLER = 44328
    private const val POWER = 454
    private const val OCCULT = 32777
    private const val STAFF_OF_THE_DEAD = 37210
    private const val UNHOLY_BOOK = 71529

    /** Mystic robe top (dusk) with its sleeves and the bottom; the bare skin the top leaves open is black, as under her helmet. */
    private val MYSTIC_DUSK = listOf(71478, 71479, 71482)
    private const val SKIN = 0x11C6
    private val DUSK =
        mapOf(0x9FD6 to 0x288A, 0x9DC0 to 0x288E, 0x9C6D to 0x79CA, 0x9861 to 0x79CA, 0x0077 to 0x79CA, 0x9A27 to 0x288E, SKIN to 0x0008)

    private val ITEM_COLOURS =
        MYSTIC_DUSK.associateWith { DUSK } +
            mapOf(
                ASSEMBLER to mapOf(0x94A5 to 0x8016, 0x949C to 0x808E, 0x9494 to 0x808A),
                POWER to mapOf(0x171C to 0x007F, 0x1312 to 0x007F),
                STAFF_OF_THE_DEAD to listOf(0x443B, 0xA86D, 0x1BA1, 0x003D).associateWith { 0x48C2 },
                UNHOLY_BOOK to mapOf(0x7333 to 0x1EC0, 0xA89E to 0x029E, 0x71AD to 0x1AB1, 0x7233 to 0x1EB7, 0x71A5 to 0x1AA7, 0xA894 to 0x0296),
            )

    fun ghost(
        m: DonatorPetTool.Meshes,
        alpha: Int,
    ): TexturedMesh667 {
        val body = veiled(PetMeshes.rigged(listOf(51319, 51321, 51318, 51320, 8385, ASSEMBLER).map { limb(worn(m, it)) }), alpha)
        // Her weapon, her amulet and her eyes stay clear until she fades away herself.
        val clear = if (alpha == FADED) FADED else 0
        val her = lifted(PetMeshes.rigged(listOf(body, veiled(held(m, 44235), clear), veiled(worn(m, POWER), clear), eyes(clear / 2)).map { limb(it) }))
        return if (alpha == FADED) her else glowing(m, her, GHOST_BLUE, GHOST_HEART)
    }

    /** On the ground again and without her glow, for the inventory icon. */
    fun grounded(mesh: TexturedMesh667) =
        // The merged mesh of an icon has no labels: the glow is what has its colours.
        PetMeshes.moved(unlit(mesh, GLOW_COLOURS), shift = doubleArrayOf(0.0, LIFT, 0.0))

    /** [mesh] without the faces of a glow in [colours]. */
    fun unlit(
        mesh: TexturedMesh667,
        colours: Set<Int>,
    ) = PetMeshes.faces(mesh) { mesh.colour[it] !in colours }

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
