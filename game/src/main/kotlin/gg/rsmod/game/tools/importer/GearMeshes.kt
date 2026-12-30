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
    ) {
        /** DUOPETS-2912: [model] is one of the OSRS source cache, worn in this equipment slot; null = a model of our own cache. */
        var osrsSlot: Int? = null
    }

    private fun osrs(
        model: Int,
        slot: Int,
    ) = Part(model, shape = { if (slot == GOWN_SLOT) PetMeshes.longSleeves(it) else it }).also { it.osrsSlot = slot }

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

    /** Two eyes in [eye] with a brighter [heart] at [height] and [depth], [apart] from the middle. The light on the floor: [PetGlowTool]. */
    private class Light(
        val eye: Int,
        val heart: Int,
        val height: Int = -748,
        val depth: Int = -54,
        val apart: Int = 14,
        val width: Int = 11,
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

    /** UITERLIJK-667 (owner 28-12-2026): the rev-667 max cape; with it change Amlodd, Zuriel, Annihilation (helmet) and the Witch (helmet). */
    const val MAX_CAPE = 65300

    /** The rev-667 slayer helmet, worn and in the chat, in the colours of the Red slayer helmet (look667/items.tsv 25973). */
    private const val SLAYER_HELM = 6775
    private const val SLAYER_HELM_HEAD = 39721
    private val RED_SLAYER =
        mapOf(19 to 914, 30 to 914, 31 to 915, 32 to 915, 36 to 918, 40 to 920, 43 to 922, 44 to 923, 48 to 925, 52 to 928, 64 to 7584, 73 to 7588, 82
        to 7593, 93 to 7598, 10378 to 20, 10258 to 12, 10266 to 17, 3217 to 795, 3223 to 804, 3228 to 812, 7483 to 5036, 7496 to 5045)

    // ---- models ------------------------------------------------------------------------------------------------------------------

    /** The dialogue head of the Samurai kasa (item 23590). */
    private const val SAMURAI_HEAD = 52120

    /** An OSRS dialogue head: no worn model, so nothing to move from the OSRS body onto ours. */
    const val HEAD_MODEL = -1

    /** The equipment slot of a body with sleeves. */
    private const val GOWN_SLOT = 4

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

    internal fun hsl(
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
    private const val INFERNAL_CAPE = 33528
    private const val DIZANAS_QUIVER = 35563
    private const val KARILS_CROSSBOW = 6712
    private const val BLESSED_SWORD = 71378

    /** PETWENS-2912 (owner 29-12-2026: "geef hem de gele blessed sara sword van osrs"): the recolours of OSRS item 12809 (ours 26039); without them it is the grey one. */
    private val BLESSED_GOLD = mapOf(43098 to 7097, 43111 to 7114, 43086 to 7114)
    private const val SANGUINE_SCYTHE = 71398

    private val PURPLE_BONES = ankou(hsl(48, 6, 56), 150, 8, 1, 20)
    /** Blood red about him: "verander de gloedkleur van holy smoke". */
    private val BLACK_BONES = ankou(hsl(0, 7, 36), 130, 0, 0, -80)

    /** The skull of his dialogue head is not see-through as the mask is: as black as his other bones. */
    private val BLACK_SKULL: (TexturedMesh667) -> TexturedMesh667 = { mesh ->
        BLACK_BONES(
            PetMeshes.painted(mesh) { face ->
                val colour = mesh.colour[face]
                val alpha = mesh.alpha?.get(face)?.toInt()?.and(0xFF) ?: 0
                (if (colour shr 10 in 10..16) hsl(0, 0, ((colour and 127) - 80).coerceIn(4, 124)) else colour) to alpha
            },
        )
    }

    /** Red eyes deep in the hood; under him the gold of the Witch, [PetGlowTool] (PETWENS-2912, owner: "geef cold blooded een gouden gloed onder hem"). */
    private val HOOD_LIGHT = Light(936, 968, height = -740, depth = -62, apart = 13)

    /** Blood red where the warlock's robes are orange, black where they are brown; a darker pumpkin. */
    private val JACKS_ROBES = mapOf(5058 to 10, 5046 to 14, 4370 to 930, 4365 to 920)
    private val JACKS_PUMPKIN = mapOf(6963 to 5930, 6959 to 5925, 7083 to 5940, 7073 to 5930)

    /** PETWENS-2912 (owner 29-12-2026: "geef zuriel ook een occult necklace aan"): he had it on already, but inside the high collar of his robe. */
    private val OVER_THE_COLLAR: (TexturedMesh667) -> TexturedMesh667 = { PetMeshes.moved(PetMeshes.fine(it), 1.0, doubleArrayOf(0.0, 24.0, -16.0)) }

    private val LOOKS: Map<String, Look> =
        mapOf(
            // Owner 28-12: "zijn hoof zet je op de gene met kariks crossbow" - the reaper hood with the red eyes of the one he dropped.
            "cold_blooded" to
                Look(
                    ankouSet(PURPLE_BONES, hsl(48, 5, 30)).drop(1) + Part(REAPER_HOOD) + Part(KARILS_CROSSBOW) + Part(DIZANAS_QUIVER),
                    head = emptyList(),
                    skin = hsl(48, 5, 30),
                    light = HOOD_LIGHT,
                    ownHead = { m -> PetMeshes.head(PetMeshes.rigged(listOf(m.read(REAPER_HOOD), HOOD_LIGHT.eyes()).map { PetMeshes.Limb(it) })) },
                ),
            "holy_smoke" to
                Look(
                    ankouSet(BLACK_BONES, 8) + Part(BLESSED_SWORD, BLESSED_GOLD) + Part(INFERNAL_CAPE),
                    head = listOf(Part(ANKOU_HEAD, shape = BLACK_SKULL)),
                    skin = 8,
                    light = Light(hsl(0, 7, 50), hsl(0, 7, 80)),
                ),
            "jack" to
                Look(
                    listOf(Part(19177, JACKS_PUMPKIN), Part(42688, JACKS_ROBES), Part(42689, JACKS_ROBES), Part(74928, mapOf(4922 to 8)), Part(INFERNAL_CAPE), Part(SANGUINE_SCYTHE), Part(PRIMORDIAL)),
                    head = listOf(Part(40026, JACKS_PUMPKIN + (55232 to 8))),
                    skin = 8,
                    light = Light(960, 6080, height = -756, depth = -78, apart = 18, width = 14),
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
                        ) + Part(
                            MAX_CAPE,
                            mapOf(62995 to 112, 62987 to 104, 65186 to 110, 65200 to 116, 65214 to 122, 65464 to 43924, 65475 to 43930, 945 to 43924, 972 to 43930),
                        ),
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
                    listOf(Part(SLAYER_HELM, RED_SLAYER)) + listOf(66801, 29538, 66807, 66798, ANGUISH_OR, PRIMORDIAL).map { Part(it) } + ZARYTE +
                        Part(44324, mapOf(38036 to 32906, 38044 to 32910, 38053 to 32790)),
                    head = listOf(Part(SLAYER_HELM_HEAD, RED_SLAYER)),
                ),
            "morrigan" to
                Look(
                    listOf(42636, 42626, 42631, 48465, ANGUISH, PEGASIAN, 249).map { Part(it) } + ZARYTE +
                        Part(20423, mapOf(14494 to 8727, 14610 to 8734, 16536 to 8729, 16656 to 8719)),
                    head = listOf(Part(42656), Part(39254)),
                ),
            "zuriel" to
                Look(
                    listOf(42638, 42627, 42634, 42617, ETERNAL, 249).map { Part(it) } + Part(OCCULT, shape = OVER_THE_COLLAR) + Part(41146, mapOf(908 to 55232)) +
                        Part(33012, mapOf(8119 to 43528, 9152 to 43528)) +
                        Part(
                            MAX_CAPE,
                            mapOf(
                                62995 to 8, 62987 to 6, 65186 to 10, 65200 to 14, 65214 to 20, 65464 to 22, 65475 to 26, 945 to 55207, 972 to 55213,
                                5669 to 49562, 5683 to 49575, 5694 to 49580, 5706 to 49587, 5708 to 49589, 5714 to 49600, 5759 to 49640,
                            ),
                        ),
                    head = listOf(Part(42606), Part(39254)),
                ),
            "deadman" to
                Look(
                    listOf(26632, 66738, 66739, 29538, 66743, 66761, 40942, BLOOD_FURY, 27738, 13307).map { Part(it) } + Part(DEADMAN_CAPE, mapOf(689 to 1860)),
                    head = listOf(Part(39894)),
                ),
            // DUOPETS-2912 (owner 2026-12-29, his screenshot 163823): Samurai kasa, shirt with arms, greaves and boots, yellow Runecrafter gloves, Cooking cape (t) (SPELER-20261229-37; a Slayer cape (t) before),
            // Amulet of avarice and the Ornate katana; the bonuses on that screenshot are exactly those of these items.
            "samurai" to
                Look(
                    listOf(52110, 52135, 52141, 29538, 52068, 52010, 41384, 28940, 249, 5324).map { Part(it) } + Part(18924, mapOf(57280 to 920, 54183 to 929), ::hungOut),
                    head = listOf(osrs(63, HEAD_MODEL), Part(SAMURAI_HEAD)),
                ),
            // DUOPETS-2912 (owner 2026-12-29, his screenshot 171145 "boxing gloves en hij moet de osrs clown pak aan hebben"): the OSRS Clown mask, bow tie, gown,
            // trousers and shoes (22689-22701) and Boxing gloves in yellow (owner 2026-12-29, "gele boxing gloves").
            "clown" to
                Look(
                    listOf(osrs(28478, 0), osrs(28479, 2), osrs(36025, 4), osrs(36024, 7), osrs(36026, 10)) +
                        Part(13317, mapOf(947 to 10174)),
                    head = listOf(osrs(63, HEAD_MODEL), osrs(36039, HEAD_MODEL)),
                ),
        )

    /** A cape that hangs a little further out below the shoulders: his guard sets one leg back, which came through the cloth. */
    private fun hungOut(cape: TexturedMesh667) = PetMeshes.moved(cape) { v -> doubleArrayOf(v[0], v[1], v[2] + (v[1] + 650).coerceAtLeast(0.0) * 0.11) }

    /** The hair of a 667 dialogue head on an OSRS one. */
    private fun onSkull(hair: TexturedMesh667) = PetMeshes.labelled(PetMeshes.moved(hair, 0.47, doubleArrayOf(0.0, 18.0, -14.0))) { SKULL }

    private const val SKULL = 15

    private fun put(
        m: DonatorPetTool.Meshes,
        parts: List<Part>,
        skin: Int?,
    ): TexturedMesh667 {
        val bare = skin?.let { colour -> SKIN.associateWith { colour } }.orEmpty()
        return PetMeshes.rigged(parts.map { PetMeshes.Limb(PetMeshes.recoloured(it.shape(it.osrsSlot?.let { slot -> m.osrs(it.model, slot) } ?: m.read(it.model)), it.colours + bare)) })
    }

    fun figure(
        key: String,
        m: DonatorPetTool.Meshes,
    ): TexturedMesh667 =
        LOOKS.getValue(key).let { look ->
            val body = put(m, look.worn, look.skin)
            val light = look.light ?: return@let body
            PetMeshes.rigged(listOf(body, light.eyes()).map { PetMeshes.Limb(it) })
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
    const val BLESSED_SWORD_BAS = 2215
    const val SCYTHE_BAS = 1271

    /** Item parameter 644 of the Ornate katana (20929) and of the Boxing gloves (7671). */
    const val KATANA_BAS = 2052
    const val BOXING_BAS = 1386
}
