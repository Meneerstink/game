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
    )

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

    private val LOOKS: Map<String, Look> =
        mapOf(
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
    ): TexturedMesh667 = LOOKS.getValue(key).let { put(m, it.worn, it.skin) }

    fun head(
        key: String,
        m: DonatorPetTool.Meshes,
    ): TexturedMesh667 = LOOKS.getValue(key).let { put(m, it.head, it.skin) }

    /** How a player with nothing special in his hand stands, walks and runs (808 / 819 / 824): the bow and the Voidwaker have no stance of their own. */
    const val PLAIN_BAS = 1426

    /** Item parameter 644 of the Hand cannon and of Zuriel's staff. */
    const val CANNON_BAS = 1603
    const val STAFF_BAS = 28
}
