package gg.rsmod.game.tools.importer

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * GEKKEPETS-2912 (owner 2026-12-29, "akkoord" on ONTWERP-ronde-2.png): the bodies of the seven funny fighting pets, piece by piece as he approved them
 * (team\dossiers\GEKKE-PETS-2912\ONDERDELEN.txt; the drawing tool there has the same words for the same steps). Units: fine, a man is 800 high, y points
 * down, he looks towards negative z. A pose is a turn about the middle of a piece.
 */
object FunnyMeshes {
    /** The joints of the human skeleton a loose thing hangs on: the trunk, what the right hand holds. */
    private const val TRUNK = 8
    private const val RIGHT = 50

    /** The colours of every body model: the shirt, the trousers, the shoes, skin and hair. */
    private const val SHIRT = 8741
    private const val TROUSERS = 25238
    private const val SHOES = 4626
    private val SKIN = listOf(4540, 4550)
    private const val HAIR = 6798
    private const val HAIR_DARK = 55232

    private class Box(
        points: List<IntArray>,
    ) {
        val low = DoubleArray(3) { k -> points.minOf { it[k] }.toDouble() }
        val high = DoubleArray(3) { k -> points.maxOf { it[k] }.toDouble() }
        val middle = DoubleArray(3) { (low[it] + high[it]) / 2 }
        val height = high[1] - low[1]
        val longest = (0..2).maxOf { high[it] - low[it] }
    }

    /** What is drawn: a texture space may point at vertices far outside the piece. */
    private fun box(mesh: TexturedMesh667) = Box(mesh.faces.flatMap { it.toList() }.distinct().map { mesh.vertices[it] })

    private fun TexturedMesh667.shift(
        x: Double,
        y: Double,
        z: Double,
    ) = PetMeshes.moved(this, shift = doubleArrayOf(x, y, z))

    /** Its middle at this place. */
    private fun TexturedMesh667.to(
        x: Double,
        y: Double,
        z: Double,
    ) = box(this).middle.let { shift(x - it[0], y - it[1], z - it[2]) }

    /** Its underside at this place. */
    private fun TexturedMesh667.bottomTo(
        x: Double,
        y: Double,
        z: Double,
    ) = box(this).let { shift(x - it.middle[0], y - it.high[1], z - it.middle[2]) }

    private fun TexturedMesh667.larger(by: Double) = PetMeshes.moved(this, by)

    private fun TexturedMesh667.longest(size: Double) = larger(size / box(this).longest)

    private fun TexturedMesh667.high(size: Double) = larger(size / box(this).height)

    /** Larger by [x], [y], [z] about the point [about]. */
    private fun TexturedMesh667.wider(
        x: Double,
        y: Double,
        z: Double,
        about: DoubleArray = DoubleArray(3),
    ) = PetMeshes.moved(this) { v -> doubleArrayOf((v[0] - about[0]) * x + about[0], (v[1] - about[1]) * y + about[1], (v[2] - about[2]) * z + about[2]) }

    /** Turned about its own middle: first about x, then y, then z, in degrees. */
    private fun TexturedMesh667.turned(
        aboutX: Double = 0.0,
        aboutY: Double = 0.0,
        aboutZ: Double = 0.0,
    ): TexturedMesh667 {
        val c = box(this).middle
        val (a, b, g) = listOf(aboutX, aboutY, aboutZ).map(Math::toRadians)
        val centred = shift(-c[0], -c[1], -c[2])
        return PetMeshes.moved(centred) { v ->
            val y1 = v[1] * cos(a) - v[2] * sin(a)
            val z1 = v[1] * sin(a) + v[2] * cos(a)
            val x2 = v[0] * cos(b) + z1 * sin(b)
            val z2 = -v[0] * sin(b) + z1 * cos(b)
            doubleArrayOf(x2 * cos(g) - y1 * sin(g), x2 * sin(g) + y1 * cos(g), z2)
        }.shift(c[0], c[1], c[2])
    }

    private fun TexturedMesh667.above(y: Int) = PetMeshes.cut(this) { vertices[it][1] <= y }

    private fun TexturedMesh667.below(y: Int) = PetMeshes.cut(this) { vertices[it][1] >= y }

    private fun TexturedMesh667.on(label: Int) = PetMeshes.labelled(this) { label }

    private fun TexturedMesh667.only(labels: Set<Int>) = PetMeshes.labels(this).let { own -> PetMeshes.cut(this) { own[it] in labels } }

    private fun TexturedMesh667.dyed(vararg colours: Pair<Int, Int>) = PetMeshes.recoloured(this, colours.toMap())

    private fun TexturedMesh667.clone(
        colour: IntArray = this.colour,
        texture: IntArray = this.texture,
        space: IntArray = this.space,
        spaces: List<TexturedMesh667.Space> = this.spaces,
        alpha: ByteArray? = this.alpha,
    ) = TexturedMesh667(version, vertices, faces, shading, priority, alpha, texture, space, colour, spaces, vertexLabel, faceLabel)

    private fun TexturedMesh667.plain() = clone(texture = IntArray(faces.size), space = IntArray(faces.size), spaces = emptyList())

    /** Every face in this hue and saturation, as light as it was plus [light]. */
    private fun TexturedMesh667.tinted(
        hue: Int,
        saturation: Int,
        light: Int,
    ) = clone(colour = IntArray(colour.size) { GearMeshes.hsl(hue, saturation, ((colour[it] and 127) + light).coerceIn(4, 124)) })

    /** Black wool but for the slit before the eyes: faces whose middle lies between [top] and [bottom] in front of [front]. */
    private fun TexturedMesh667.balaclava(
        top: Double,
        bottom: Double,
        front: Double,
    ) = clone(
        colour =
            IntArray(colour.size) { f ->
                val y = faces[f].sumOf { vertices[it][1] } / 3.0
                val z = faces[f].sumOf { vertices[it][2] } / 3.0
                if (y > top && y < bottom && z < front) colour[f] else BLACK_WOOL + (colour[f] and 7)
            },
    )

    private const val BLACK_WOOL = 12

    /** Other joints for some of its vertices. */
    private fun TexturedMesh667.joints(vararg other: Pair<Int, Int>) = PetMeshes.labels(this).let { own -> other.toMap().let { to -> PetMeshes.labelled(this) { to[own[it]] ?: own[it] } } }

    /**
     * Laid against the back of [body]: every vertex below [from] this far ([gap]) behind the skin at its height, the folds a quarter as deep. A cape is made for the
     * straight back of a man; at the edges, where the back turns away, it hangs from where the back still is.
     */
    private fun TexturedMesh667.draped(
        body: TexturedMesh667,
        from: Double,
        gap: Double,
    ): TexturedMesh667 {
        fun skin(
            x: Double,
            y: Double,
        ): Double? =
            body.faces.mapNotNull { f ->
                val (a, b, c) = f.map { body.vertices[it] }
                val area = ((b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1])).toDouble()
                if (area == 0.0) return@mapNotNull null
                val u = ((b[1] - c[1]) * (x - c[0]) + (c[0] - b[0]) * (y - c[1])) / area
                val v = ((c[1] - a[1]) * (x - c[0]) + (a[0] - c[0]) * (y - c[1])) / area
                if (u < 0 || v < 0 || u + v > 1) null else u * a[2] + v * b[2] + (1 - u - v) * c[2]
            }.maxOrNull()
        val rows = faces.flatMap { it.toList() }.distinct().map { vertices[it] }.filter { it[1] > from }
        return PetMeshes.moved(this) { v ->
            if (v[1] <= from) return@moved v
            val spine = skin(0.0, v[1]) ?: return@moved v
            val back = maxOf(spine - 34, (0..20).firstNotNullOf { skin(v[0] * (1 - it / 20.0), v[1]) })
            val fold = rows.filter { abs(it[1] - v[1]) < 60 }.let { near -> v[2] - near.sumOf { it[2].toDouble() } / near.size }
            doubleArrayOf(v[0], v[1], back + gap + (fold / 4).coerceAtLeast(-gap / 2))
        }
    }

    private fun together(vararg pieces: TexturedMesh667) = PetMeshes.rigged(pieces.map { PetMeshes.Limb(it) })

    /** Head, beard, shirt, arms, hands, trousers and shoes of the men in the character customizer, as their kits number them. */
    private const val BALD_HEAD = 230
    private const val GOATEE = 249
    private const val FULL_BEARD = 252
    private const val PLAIN_SHIRT = 292
    private const val BARE_ARMS = 151
    private const val HANDS = 176
    private const val PLAIN_TROUSERS = 40250
    private const val PLAIN_SHOES = 181

    // ---- the seven -------------------------------------------------------------------------------------------------------------

    /** All in yellow in the Banana hat, with OSRS's Kruk jr on his back and the Cursed banana as large as an arm. */
    private fun slipperySteve(m: DonatorPetTool.Meshes) =
        together(
            m.read(BALD_HEAD), m.read(GOATEE), m.read(PLAIN_SHIRT).dyed(SHIRT to 11078), m.read(BARE_ARMS).dyed(SHIRT to 11060), m.read(HANDS),
            m.read(PLAIN_TROUSERS).dyed(TROUSERS to 11050), m.read(PLAIN_SHOES), m.read(BANANA_HAT),
            m.osrs(KRUK_JR, CAPE_SLOT).wider(1.15, 1.15, 1.15, doubleArrayOf(0.0, -600.0, 40.0)),
            m.read(CURSED_BANANA).plain().tinted(9, 7, 14).wider(2.2, 2.2, 2.2, doubleArrayOf(-128.0, -355.0, 0.0)),
        )

    private const val BANANA_HAT = 75098
    private const val CURSED_BANANA = 75106
    private const val KRUK_JR = 40676
    private const val CAPE_SLOT = 1

    /** Npc 1695, the Old crone, down to her waist, in a mask and black trousers on a sled, her pan larger than she is. */
    private fun nana(m: DonatorPetTool.Meshes) =
        together(
            crone(m, listOf(393, 417, 465, 332, 353, 440)).above(-430),
            m.read(HIGHWAYMAN_MASK), m.read(PLAIN_TROUSERS).dyed(TROUSERS to 0), m.read(PLAIN_SHOES),
            m.read(SLED).dyed(6594 to 5574, 5559 to 4667, 5799 to 4779),
            m.read(FRYING_PAN).longest(640.0).turned(aboutX = 90.0).turned(aboutZ = -14.0).to(-185.0, -690.0, -100.0).on(TRUNK),
        )

    private fun crone(
        m: DonatorPetTool.Meshes,
        models: List<Int>,
    ) = together(*models.map { m.read(it).dyed(HAIR to 74, 4550 to 6474, TROUSERS to 10638, 54397 to 7240, 4540 to 6466) }.toTypedArray())

    private const val HIGHWAYMAN_MASK = 243
    private const val SLED = 4946
    private const val FRYING_PAN = 13630

    /** On his back the counter of the bank with the banker (npc 44) still in it, in his hand the loot. */
    private fun bankRobber(m: DonatorPetTool.Meshes) =
        together(
            together(
                m.read(BANK_COUNTER).to(0.0, 0.0, 0.0),
                together(*BANKER.map { m.read(it).dyed(SHIRT to 47382, TROUSERS to 47382, 0 to 47502, 33030 to 47382, SHOES to 4) }.toTypedArray())
                    .to(0.0, -330.0, 60.0),
            ).larger(0.8).turned(aboutZ = -6.0).to(20.0, -740.0, 215.0).on(TRUNK),
            m.read(BALD_HEAD).balaclava(-762.0, -728.0, -20.0), m.read(ROGUE_MASK).tinted(0, 0, -20), m.read(STRIPY_SHIRT),
            m.read(BARE_ARMS).dyed(SHIRT to 120), m.read(HANDS).dyed(4550 to 14), m.read(PLAIN_TROUSERS).dyed(TROUSERS to 20), m.read(PLAIN_SHOES).dyed(SHOES to 12),
            m.read(POTATO_SACK).longest(270.0).to(-140.0, -290.0, -20.0).on(RIGHT),
        )

    private const val BANK_COUNTER = 11208
    private val BANKER = listOf(215, 246, 17365, 163, 10218, 12138, 181)
    private const val ROGUE_MASK = 7608
    private const val STRIPY_SHIRT = 11116
    private const val POTATO_SACK = 7300

    /**
     * The Office penguin with his desk in a box (npc 7585, one model), and a Fire cape. Only his own stand and walk move the box ([BOX]); on his trunk it comes along when he
     * jumps at somebody or falls on his back as well. SPELER-20261229-36 (owner: "draagt firecape scheef en sluit niet goed aan"): the cape round his own neck and against his own back.
     */
    private fun youreFired(m: DonatorPetTool.Meshes) =
        m.read(OFFICE_PENGUIN).let { him ->
            val bare = PetMeshes.labels(him).let { own -> PetMeshes.cut(him) { own[it] !in BOX } }
            together(
                PetMeshes.labels(him).let { own -> PetMeshes.labelled(him) { if (own[it] in BOX) PENGUIN_BACK else own[it] } },
                m.read(FIRE_CAPE).wider(0.8, 0.85, 1.0).shift(0.0, 20.0, 60.0).draped(bare, from = -537.0, gap = 26.0).on(PENGUIN_BACK),
            )
        }

    private const val OFFICE_PENGUIN = 47063
    private const val FIRE_CAPE = 9638
    private const val PENGUIN_BACK = 28
    private val BOX = setOf(85, 86)

    /** The rags of Charlie the Tramp (npc 641) below the chest, a barrel (npc 8104) round his middle. */
    private fun ragsAndBarrel(m: DonatorPetTool.Meshes): Array<TexturedMesh667> =
        arrayOf(
            together(*CHARLIE.map { m.read(it).dyed(10407 to 5301, SHIRT to 7706, 7331 to 39, HAIR to 803, 908 to 5281, 5289 to 39) }.toTypedArray()).below(-690),
            m.read(BARREL).high(300.0).wider(1.2, 1.0, 1.2).bottomTo(0.0, -240.0, 0.0).on(TRUNK),
        )

    private val CHARLIE = listOf(18190, 42301, 244, 10304, 18135, 14175, 18126, 10218, 15005, 8919)
    private const val BARREL = 41850

    /** The head and hat of the Tramp (npc 11) on those rags, and a bowl with one small pile of coins in it, level on his hand (SPELER-20261229-33: it floated beside it). */
    private fun brokeBilly(m: DonatorPetTool.Meshes) =
        together(
            together(m.read(BOWL).longest(180.0), m.read(COINS).longest(70.0).turned(12.0, 0.0, 20.0).to(0.0, -75.0, 0.0)).turned(aboutX = 90.0).to(-130.0, -365.0, -52.0).on(RIGHT),
            tramp(m, listOf(18190, 203, 11190, 310, 18126, 10218, 15005, 18127)).only(setOf(1, 2, 3)),
            *ragsAndBarrel(m),
        )

    private fun tramp(
        m: DonatorPetTool.Meshes,
        models: List<Int>,
    ) = together(*models.map { m.read(it).dyed(SHIRT to 6558, 4550 to 4418, HAIR to 26, SHOES to 21642, 7331 to 10401, 4540 to 4408) }.toTypedArray())

    private const val BOWL = 2807
    private const val COINS = 2484

    /** The Headless head item (26597) for a neck; the head itself, a quarter larger, on his right hand and before it, so it lands first (SPELER-20261229-41). */
    private fun headlessBilly(m: DonatorPetTool.Meshes) =
        together(
            together(m.read(BALD_HEAD), m.read(FULL_BEARD)).larger(1.25).turned(aboutX = 78.0, aboutY = 10.0).to(-130.0, -310.0, -75.0).on(RIGHT),
            ragsAndBarrel(m)[0], m.read(HEADLESS_NECK), ragsAndBarrel(m)[1],
        )

    private const val HEADLESS_NECK = 75118

    /**
     * The owner's own picture (PET7-zijn-foto.png) and his word ("de gloves zijn mystic dusk gloves"): Infinity hat (15602), Third-age robes, Wizard boots, Mystic gloves
     * (dusk), Amulet of fury, Zombie monkey, two Ascension crossbows. The crossbows are the man's, 68 lower than a woman's hands ([ASCENSION_UP]).
     */
    private fun death(m: DonatorPetTool.Meshes) =
        together(
            m.read(HER_HAIR).let { hair -> PetMeshes.faces(hair) { f -> hair.faces[f].any { hair.vertices[it][1] > UNDER_THE_HAT } } }, m.read(71485).dyed(39009 to 31178, 40918 to 10378), m.read(74920).dyed(39009 to 31178, 40918 to 10378),
            m.read(10691).dyed(55977 to 127, 695 to 110, 17979 to 366, 41920 to 572), m.read(20207).unlined().let { robe -> PetMeshes.labels(robe).let { own -> PetMeshes.labelled(robe) { if (own[it] in TAILS && robe.vertices[it][2] > 0) LOWER_BACK else own[it] } } }, m.read(20173), PetMeshes.moved(m.read(20191).joints(*SEAM)) { v -> if (v[1] < -280 && v[2] > 30) doubleArrayOf(v[0] * 0.9, v[1], v[2] - 30) else v }, m.read(361).dyed(SHOES to 38814),
            m.read(9644).dyed(43074 to 926, 43086 to 1709), m.read(74986),
            m.read(70705).shift(0.0, ASCENSION_UP, ASCENSION_BACK),
        ).dyed(*HER_COLOURS)

    /**
     * SPELER-20261229-42 (owner: "komt er een gat in de kont van zijn robes"): the seam down the back hangs on joints only the 667 animations move; the OSRS crossbow shot
     * left it behind and folded the two halves of the robe top over each other. The seam of the skirt goes with the leg beside it, the back of the top with his back, and what the top covers of the skirt lies further in; the lining of the back, which nobody sees, came through and is left out ([unlined]).
     */
    private fun TexturedMesh667.unlined(): TexturedMesh667 {
        fun inner(v: IntArray) = v[2] > 30 && v[1] in -455..-275 && vertices.any { abs(it[0] - v[0]) < 6 && abs(it[1] - v[1]) < 6 && it[2] - v[2] in 4..14 }
        return PetMeshes.faces(this) { f -> !faces[f].all { inner(vertices[it]) } }
    }

    private val TAILS = setOf(43, 44, 166, 167)
    private const val LOWER_BACK = 79
    private val SEAM = arrayOf(166 to 44, 167 to 43, 80 to 34, 83 to 31, 77 to 32, 81 to 35, 82 to 37, 76 to 38)

    /** Kit 272, a low tail; what would come through the crown of the hat stays away. */
    private const val HER_HAIR = 44950
    private const val UNDER_THE_HAT = -775
    const val ASCENSION_UP = -68.0
    const val ASCENSION_BACK = 24.0
    private val HER_COLOURS = (SKIN.zip(listOf(11121, 11131)) + listOf(HAIR to 44964, HAIR_DARK to 44956)).toTypedArray()

    fun figure(
        key: String,
        m: DonatorPetTool.Meshes,
    ): TexturedMesh667 =
        when (key) {
            "slippery_steve" -> slipperySteve(m)
            "nana" -> nana(m)
            "bank_robber" -> bankRobber(m)
            "youre_fired" -> youreFired(m)
            "broke_billy" -> brokeBilly(m)
            "headless_billy" -> headlessBilly(m)
            "death" -> death(m)
            else -> error("no funny pet '$key'")
        }

    // ---- how they talk ---------------------------------------------------------------------------------------------------------

    /** The dialogue heads of the same hats, masks, hair and beards; [YOURE_FIRED_HEAD] is the Office penguin's own. */
    fun head(
        key: String,
        m: DonatorPetTool.Meshes,
    ): TexturedMesh667 =
        when (key) {
            // The Banana hat's own is made for the OSRS head, 0.47 times this one (GearMeshes.onSkull).
            "slippery_steve" -> together(m.read(39799), m.read(39254), m.read(75100).shift(0.0, -18.0, 14.0).larger(1 / 0.47).shift(0.0, 30.0, 90.0).on(PetMeshes.HEAD_LABEL),
                // SPELER-20261229-40 (owner: "de aapje achter de hoofd ... is niet te zien in sum tab dialog"): Kruk jr where he sits on the body, as large as this head.
                m.osrs(KRUK_JR, CAPE_SLOT).wider(1.15, 1.15, 1.15, doubleArrayOf(0.0, -600.0, 40.0)).let { kruk ->
                    val body = box(m.read(BALD_HEAD)); val here = box(m.read(39799))
                    val by = (here.high[0] - here.low[0]) / (body.high[0] - body.low[0])
                    PetMeshes.moved(kruk) { v -> doubleArrayOf((v[0] - body.middle[0]) * by + here.middle[0], (v[1] - body.low[1]) * by + here.low[1], (v[2] - body.middle[2]) * by + here.middle[2]) }
                }.on(PetMeshes.HEAD_LABEL))
            "nana" -> together(m.read(39169).dyed(HAIR to 74, 4550 to 6474, TROUSERS to 10638, 54397 to 7240, 4540 to 6466), m.read(38877))
            "bank_robber" -> together(m.read(39799), m.read(39587).tinted(0, 0, -20))
            "broke_billy" -> tramp(m, listOf(39635, 39212, 39452))
            "headless_billy" -> together(m.read(39799), m.read(39213).dyed(HAIR_DARK to 6790))
            "death" -> together(m.read(44972).let { hair -> PetMeshes.faces(hair) { f -> hair.colour[f] != HAIR && hair.colour[f] != HAIR_DARK || hair.faces[f].any { hair.vertices[it][1] > -330 } } }, m.read(38776).dyed(55977 to 127, 695 to 110, 17979 to 366, 41920 to 572)).dyed(*HER_COLOURS)
            else -> error("no dialogue head for '$key'")
        }

    const val YOURE_FIRED_HEAD = 21528

    /** How they stand and walk: the Cursed banana's own ape, the sled's, an arm held out for a few coins (8977), a crossbow's. */
    const val APE_BAS = 2772
    const val SLED_BAS = 1119
    const val BEGGAR_BAS = 398
    const val CROSSBOW_BAS = 175
}
