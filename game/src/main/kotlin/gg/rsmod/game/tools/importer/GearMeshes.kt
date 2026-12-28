package gg.rsmod.game.tools.importer

/**
 * GEARPETS-2712 (owner 2026-12-27: "akkoord sla t design op"): ten pets dressed in gear, put together from what a player wears in the 667 cache.
 * The look is his approved plate (team\dossiers\PETS-14-2712\ONTWERP-DEFINITIEF-alle-10.png); models and colours are those of BOUWLIJST.json
 * there: the worn model of every item with that item's own recolours, hair, beard and skin from the character customizer.
 *
 * The human skeleton comes from npc [QueenMeshes.SOURCE]. Every colour is baked into the mesh: an npc's recolour would run over all its gear.
 */
object GearMeshes {
    /** A worn model in the colours of its item. */
    private class Part(
        val model: Int,
        val colours: Map<Int, Int> = emptyMap(),
        val shape: (TexturedMesh667) -> TexturedMesh667 = { it },
    )

    private class Look(
        /** Helmet, body, legs, cape, amulet, boots, gloves, then what he holds. */
        val worn: List<Part>,
        /** The dialogue head: what the same helmet, hair and beard are in a conversation. */
        val head: List<Part>,
        val skin: Int? = null,
        /** PKERPETS-2812: what is no gear - glowing eyes, the light on the floor. */
        val light: Light? = null,
        /** A dialogue head cut from what he wears, for a mask that has none; takes the place of [head]. */
        val ownHead: ((DonatorPetTool.Meshes) -> TexturedMesh667)? = null,
    )

    /** Two eyes in [eye] with a brighter [heart] at [height] and [depth], [apart] from the middle; the glow under him from [rim] to [middle]. */
    private class Light(
        val eye: Int,
        val heart: Int,
        val rim: Int,
        val middle: Int,
        val height: Int = -748,
        val depth: Int = -54,
        val apart: Int = 14,
        val width: Int = 11,
        /** Owner 2026-12-28: "sommige geef je een gloed eronder sommige niet". */
        val glows: Boolean = true,
    ) {
        fun eyes() = QueenMeshes.eyes(0, eye, heart, height, depth, apart, width)
    }

    // ---- colours -----------------------------------------------------------------------------------------------------------------

    /** Skin, and the hair and its dark parts, in every body model. */
    private val SKIN = listOf(4540, 4550)
    private const val HAIR = 6798
    private const val HAIR_DARK = 55232

    private fun hair(
        colour: Int,
        dark: Int,
    ) = mapOf(HAIR to colour, HAIR_DARK to dark)

    private fun crystal(vararg to: Int) = listOf(32811, 32943, 33052, 33057, 38113, 38119).zip(to.toList()).toMap().also { check(it.size == 6) }

    /** Crystal body with its arms, legs, and the Bow of Faerdhinen (c), in the colours of a clan. */
    private fun clan(
        colours: Map<Int, Int>,
        bowEnds: Int,
        bow: Int,
    ) = listOf(Part(36873, colours), Part(29538, colours), Part(36897, colours), Part(36848, mapOf(32995 to bowEnds, 33001 to bow)))

    private val ZARYTE = mapOf(912 to 55207, 22156 to 54682, 22408 to 55207).let { listOf(Part(33058, it), Part(74927, it)) }

    /** The worn cape of the Deadman imbued capes; each god has his own colours. */
    private const val DEADMAN_CAPE = 66789
    private const val MAX_CAPE = 44252

    // ---- models ------------------------------------------------------------------------------------------------------------------

    private const val CRYSTAL_HELM = 36850
    private const val CRYSTAL_HELM_HEAD = 36853
    private const val ANGUISH = 32832
    private const val ANGUISH_OR = 32836
    private const val OCCULT = 32777
    private const val BLOOD_FURY = 37133
    private const val PEGASIAN = 40616
    private const val PRIMORDIAL = 40633
    private const val ETERNAL = 40611

    /** A haircut made for a woman's head, as wide as a man's chin: [by] about the height [y]. */
    private fun widened(
        by: DoubleArray,
        y: Double,
    ): (TexturedMesh667) -> TexturedMesh667 = { mesh -> PetMeshes.moved(mesh) { v -> doubleArrayOf(v[0] * by[0], (v[1] - y) * by[1] + y, v[2] * by[2]) } }

    private val ON_A_MAN = widened(doubleArrayOf(1.12, 1.06, 1.1), -680.0)

    /** Her dialogue face stands a little further out than a man's: his moustache sank into it. */
    private val BEARD_ON_A_WOMAN: (TexturedMesh667) -> TexturedMesh667 = { PetMeshes.moved(it, shift = doubleArrayOf(0.0, 0.0, -18.0)) }

    /** Only what is hair: his face is the skull of the Ankou mask. */
    private fun hairOnly(mesh: TexturedMesh667) = PetMeshes.faces(mesh) { mesh.colour[it] == HAIR }

    /** The same for his dialogue head, with the ribbons that hold the tails. */
    private const val RIBBON = 4896
    private fun pigtails(mesh: TexturedMesh667) =
        PetMeshes.faces(mesh) { f ->
            mesh.colour[f] == HAIR || mesh.colour[f] == RIBBON || (mesh.colour[f] == HAIR_DARK && mesh.faces[f].all { kotlin.math.abs(mesh.vertices[it][0]) > 330 })
        }

    private val AMLODD = crystal(43156, 41370, 41488, 41492, 39469, 39475)
    private val CADARN = crystal(21530, 14494, 14610, 14614, 21813, 21819)
    private val CRWYS = crystal(7452, 7591, 7834, 7838, 9659, 9668)
    private val IORWERTH = crystal(20, 33, 24, 28, 4, 8)
    private val MEILYR = crystal(45, 66, 51, 57, 99, 111)
    private val TRAHAEARN = crystal(54294, 49313, 49432, 49436, 53549, 53557)

    private val PINK = hair(571, 580)
    private val BLUE = hair(43691, 43571)
    private val ORANGE = hair(2983, 2859)
    private val BLOND = hair(7744, 7756)

    // ---- PKERPETS-2812 (owner 2026-12-28: "ik wil ze allemaal behalve claw daddy", his weapons) --------------------------------------------

    private fun hsl(
        hue: Int,
        saturation: Int,
        light: Int,
    ) = (hue shl 10) or (saturation shl 7) or light

    /** The Ankou set is see-through red (960) over see-through bones: the bones solid and clear, what is around them in another colour. */
    private const val ANKOU_SHELL = 960
    private const val ANKOU_ALPHA = 150

    private fun ankou(
        shell: Int,
        alpha: Int,
        boneHue: Int,
        boneSaturation: Int,
        /** Added to the light of the bones. */
        boneLight: Int,
    ): (TexturedMesh667) -> TexturedMesh667 =
        { mesh ->
            fun own(face: Int) = mesh.alpha?.get(face)?.toInt()?.and(0xFF) ?: 0
            PetMeshes.painted(mesh) { face ->
                when {
                    own(face) != ANKOU_ALPHA -> mesh.colour[face] to own(face)
                    mesh.colour[face] == ANKOU_SHELL -> shell to alpha
                    else -> hsl(boneHue, boneSaturation, ((mesh.colour[face] and 127) + boneLight).coerceIn(4, 124)) to 0
                }
            }
        }

    /** Mask, top with its arms, leggings, gloves with the palms (4922) in [hands], socks. */
    private fun ankouSet(
        look: (TexturedMesh667) -> TexturedMesh667,
        hands: Int,
    ) = listOf(48871, 48995, 49005, 49022, 48799, 48982).map { Part(it, shape = look) } + Part(29538) + Part(74928, mapOf(4922 to hands))

    private const val ANKOU_HEAD = 48956
    private const val REAPER_HOOD = 29186
    private const val ARCANE_SPIRIT_SHIELD = 40944
    private const val INFERNAL_CAPE = 33528
    private const val CAPE_OF_SKULLS = 66833
    private const val KARILS_CROSSBOW = 6712
    private const val DOGSWORD = 71107
    private const val ABYSSAL_DAGGER = 35897
    private const val ZAMORAK_GODSWORD = 27724
    private const val BLESSED_SWORD = 71378
    private const val SANGUINE_SCYTHE = 71398

    private val PURPLE_BONES = ankou(hsl(48, 6, 56), 150, 8, 1, 20)
    private val GREEN_BONES = ankou(hsl(22, 7, 50), 150, 10, 1, 20)
    private val PALE_BONES = ankou(hsl(0, 0, 10), 90, 6, 1, 25)
    private val ICE_BONES = ankou(hsl(31, 6, 60), 150, 32, 1, 24)
    private val BLACK_BONES = ankou(hsl(2, 7, 56), 140, 0, 0, -80)

    /** Red eyes deep in the hood. */
    private val HOOD_LIGHT = Light(936, 968, hsl(0, 7, 50), hsl(3, 7, 64), height = -740, depth = -62, apart = 13, glows = false)

    /** Blood red where the warlock's robes are orange, black where they are brown; a darker pumpkin. */
    private val JACKS_ROBES = mapOf(5058 to 10, 5046 to 14, 4370 to 930, 4365 to 920)
    private val JACKS_PUMPKIN = mapOf(6963 to 5930, 6959 to 5925, 7083 to 5940, 7073 to 5930)

    /** What [QueenMeshes.unlit] leaves out of an icon. */
    val GLOW_COLOURS: Set<Int> by lazy { LOOKS.values.mapNotNull { it.light }.filter { it.glows }.flatMap { listOf(it.rim, it.middle) }.toSet() }

    private val LOOKS: Map<String, Look> =
        mapOf(
            "tele_blocked" to
                Look(
                    ankouSet(PURPLE_BONES, hsl(48, 5, 30)) + Part(KARILS_CROSSBOW) + Part(CAPE_OF_SKULLS),
                    head = listOf(Part(ANKOU_HEAD, shape = PURPLE_BONES)),
                    skin = hsl(48, 5, 30),
                    light = Light(hsl(48, 7, 70), hsl(48, 7, 100), hsl(48, 6, 60), hsl(48, 6, 80), glows = false),
                ),
            "toxic_rat" to
                Look(
                    ankouSet(GREEN_BONES, hsl(22, 6, 30)) + Part(DOGSWORD) + Part(INFERNAL_CAPE),
                    head = listOf(Part(ANKOU_HEAD, shape = GREEN_BONES)),
                    skin = hsl(22, 6, 30),
                    light = Light(hsl(21, 7, 70), hsl(21, 7, 100), hsl(22, 7, 56), hsl(22, 7, 76)),
                ),
            "skull_tricker" to
                Look(
                    ankouSet(PALE_BONES, 8).drop(1) + Part(REAPER_HOOD) + Part(ABYSSAL_DAGGER) + Part(ARCANE_SPIRIT_SHIELD) + Part(INFERNAL_CAPE),
                    head = emptyList(),
                    skin = 8,
                    light = HOOD_LIGHT,
                    ownHead = { m -> PetMeshes.head(PetMeshes.rigged(listOf(m.read(REAPER_HOOD), HOOD_LIGHT.eyes()).map { PetMeshes.Limb(it) })) },
                ),
            "brain_freeze" to
                Look(
                    ankouSet(ICE_BONES, hsl(32, 5, 30)) + Part(ZAMORAK_GODSWORD) + Part(CAPE_OF_SKULLS),
                    head = listOf(Part(ANKOU_HEAD, shape = ICE_BONES)),
                    skin = hsl(32, 5, 30),
                    light = Light(hsl(31, 7, 80), hsl(31, 7, 110), hsl(31, 6, 60), hsl(31, 6, 84)),
                ),
            "holy_smoke" to
                Look(
                    ankouSet(BLACK_BONES, 8) + Part(BLESSED_SWORD) + Part(INFERNAL_CAPE),
                    head = listOf(Part(ANKOU_HEAD, shape = BLACK_BONES)),
                    skin = 8,
                    light = Light(5000, 7100, hsl(1, 7, 50), hsl(5, 7, 70)),
                ),
            "jack" to
                Look(
                    listOf(Part(19177, JACKS_PUMPKIN), Part(42688, JACKS_ROBES), Part(42689, JACKS_ROBES), Part(INFERNAL_CAPE), Part(SANGUINE_SCYTHE), Part(PRIMORDIAL)),
                    head = listOf(Part(40026, JACKS_PUMPKIN)),
                    skin = 8,
                    light = Light(960, 6080, hsl(1, 7, 50), hsl(4, 7, 68), height = -756, depth = -78, apart = 18, width = 14, glows = false),
                ),
            "amlodd" to
                Look(
                    listOf(Part(CRYSTAL_HELM, AMLODD)) + clan(AMLODD, 39607, 39469) + ZARYTE + Part(ANGUISH) +
                        Part(
                            63613,
                            mapOf(
                                49212 to 44250, 49239 to 44270, 52503 to 39488, 52511 to 39496, 52609 to 39439, 52610 to 39439, 52622 to 39470, 52630 to 39478,
                                53643 to 39444, 53647 to 39470, 53653 to 39478, 53662 to 39486, 53669 to 39504,
                            ),
                        ) + Part(MAX_CAPE, mapOf(668 to 115, 673 to 43924, 675 to 115, 784 to 115, 815 to 43924)),
                    head = listOf(Part(CRYSTAL_HELM_HEAD, AMLODD)),
                ),
            "cadarn" to
                Look(
                    clan(CADARN, 21958, 21947) + ZARYTE + Part(ANGUISH_OR) + Part(PEGASIAN) +
                        Part(
                            DEADMAN_CAPE,
                            mapOf(18 to 21530, 26 to 21530, 37 to 21541, 274 to 21778, 299 to 23849, 664 to 24218, 689 to 25509, 693 to 25513),
                        ) + Part(44940, PINK, ON_A_MAN) + Part(250, PINK),
                    head = listOf(Part(44988, PINK), Part(38642, PINK, BEARD_ON_A_WOMAN)),
                    skin = 21438,
                ),
            "crwys" to
                Look(
                    clan(CRWYS, 9804, 9668) + ZARYTE + Part(9642, mapOf(43074 to 926, 43086 to 1709)) +
                        Part(49212, mapOf(61 to 7114, 5400 to 7104, 5648 to 6057, 29113 to 7114)) + Part(44394) + Part(46358, BLUE) + Part(250, BLUE),
                    head = listOf(Part(46442, BLUE), Part(38642, BLUE)),
                    skin = 12236,
                ),
            "iorwerth" to
                Look(
                    listOf(Part(48871)) + clan(IORWERTH, 8, 4) + Part(48799) + Part(74928) + Part(BLOOD_FURY) + Part(PRIMORDIAL) +
                        Part(33792, mapOf(24 to 12, 33 to 16)) +
                        Part(399, BLOND) { widened(doubleArrayOf(1.12, 1.08, 1.12), -740.0)(ON_A_MAN(hairOnly(it))) },
                    // The mask talks on the skeleton of the OSRS heads (15 = the skull), less than half the size of the 667 ones his hair is made for.
                    head = listOf(Part(48956), Part(39089, BLOND) { onSkull(pigtails(it)) }),
                ),
            "meilyr" to
                Look(
                    listOf(Part(CRYSTAL_HELM, MEILYR)) + clan(MEILYR, 127, 111) + ZARYTE + Part(20147, mapOf(4882 to 127, 5916 to 127)) +
                        Part(67059, mapOf(912 to 119, 920 to 119, 22156 to 107, 22168 to 38119, 24082 to 94)) + Part(71313),
                    head = listOf(Part(CRYSTAL_HELM_HEAD, MEILYR)),
                ),
            "trahaearn" to
                Look(
                    clan(TRAHAEARN, 52655, 53671) + ZARYTE + Part(OCCULT) + Part(ETERNAL) +
                        Part(
                            DEADMAN_CAPE,
                            mapOf(
                                16 to 54410, 18 to 54410, 26 to 54290, 33 to 54294, 37 to 54298, 274 to 49300, 299 to 49313, 664 to 49304, 689 to 49597, 693 to 49589,
                            ),
                        ) + Part(46369, ORANGE, ON_A_MAN) + Part(252, ORANGE),
                    head = listOf(Part(46415, ORANGE), Part(39213, ORANGE, BEARD_ON_A_WOMAN)),
                    skin = 41920,
                ),
            "annihilation" to
                Look(
                    listOf(71239, 66801, 29538, 66807, 66798, ANGUISH_OR, PRIMORDIAL).map { Part(it) } + ZARYTE +
                        Part(44324, mapOf(38036 to 32906, 38044 to 32910, 38053 to 32790)),
                    head = listOf(Part(71241)),
                ),
            "morrigan" to
                Look(
                    listOf(42636, 42626, 42631, 48465, ANGUISH, PEGASIAN, 249).map { Part(it) } + ZARYTE +
                        Part(20423, mapOf(14494 to 8727, 14610 to 8734, 16536 to 8729, 16656 to 8719)),
                    head = listOf(Part(42656), Part(39254)),
                ),
            "zuriel" to
                Look(
                    listOf(42638, 42627, 42634, 42617, OCCULT, ETERNAL, 249).map { Part(it) } + Part(41146, mapOf(908 to 55232)) +
                        Part(33012, mapOf(8119 to 43528, 9152 to 43528)) +
                        Part(
                            MAX_CAPE,
                            mapOf(
                                668 to 8, 673 to 12, 675 to 16, 784 to 8, 815 to 22, 945 to 55207, 972 to 55213, 4820 to 49600, 5683 to 49575, 5706 to 49575,
                                5708 to 49589, 5714 to 49600,
                            ),
                        ),
                    head = listOf(Part(42606), Part(39254)),
                ),
            "deadman" to
                Look(
                    listOf(26632, 66738, 66739, 29538, 66743, 66761, 40942, BLOOD_FURY, 27738, 13307).map { Part(it) } + Part(DEADMAN_CAPE, mapOf(689 to 1860)),
                    head = listOf(Part(39894)),
                ),
        )

    /** The hair of a 667 dialogue head on an OSRS one. */
    private fun onSkull(hair: TexturedMesh667) = PetMeshes.labelled(PetMeshes.moved(hair, 0.47, doubleArrayOf(0.0, 18.0, -14.0))) { SKULL }

    private const val SKULL = 15

    private fun put(
        m: DonatorPetTool.Meshes,
        parts: List<Part>,
        skin: Int?,
    ): TexturedMesh667 {
        val bare = skin?.let { colour -> SKIN.associateWith { colour } }.orEmpty()
        return PetMeshes.rigged(parts.map { PetMeshes.Limb(PetMeshes.recoloured(it.shape(m.read(it.model)), it.colours + bare)) })
    }

    fun figure(
        key: String,
        m: DonatorPetTool.Meshes,
    ): TexturedMesh667 =
        LOOKS.getValue(key).let { look ->
            val body = put(m, look.worn, look.skin)
            val light = look.light ?: return@let body
            val seeing = PetMeshes.rigged(listOf(body, light.eyes()).map { PetMeshes.Limb(it) })
            if (light.glows) QueenMeshes.glowing(m, seeing, light.rim, light.middle) else seeing
        }

    fun head(
        key: String,
        m: DonatorPetTool.Meshes,
    ): TexturedMesh667 = LOOKS.getValue(key).let { it.ownHead?.invoke(m) ?: put(m, it.head, it.skin) }

    /** How a player with nothing special in his hand stands, walks and runs (808 / 819 / 824): the bow and the Voidwaker have no stance of their own. */
    const val PLAIN_BAS = 1426

    /** Item parameter 644 of the Hand cannon and of Zuriel's staff. */
    const val CANNON_BAS = 1603
    const val STAFF_BAS = 28

    /** Karil's own (npc 2028); item parameter 644 of the abyssal dagger, the blessed sword and the scythes. */
    const val KARIL_BAS = 4
    const val DAGGER_BAS = 2214
    const val BLESSED_SWORD_BAS = 2215
    const val SCYTHE_BAS = 1271
}
