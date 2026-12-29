package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * DONATOR-DINGEN 01-03 (night run 2026-12-24): eight new pets made from npcs this cache already has - the six Barrows brothers,
 * a goblin and a sheep. Per pet: a small follower copy of the npc (Pick-up, follower flag, scaled down), its "Upgraded" copy
 * (Store), an inventory item whose icon is the npc's own models merged into one mesh, and the item's "Upgraded" copy.
 *
 * Verbs:
 *  - `build [--apply]`  - items (+ merged meshes) through [ImportBatchOrchestrator], then the 16 npcs on free ids at the end of the
 *    cache, then the rows in pets_667.tsv / pet_upgrades.tsv / pet_item_upgrades.tsv. Safe to run again: what exists is kept.
 *  - `icon [--apply] [--see-through]` - rewrites the merged icon meshes of the items (same model ids) from the npc models, textures and
 *    all ([TexturedMesh667]); run it after `build`, whose own [merge] has no textures.
 *  - `options [--apply]` - rewrites the menu options of the pet npcs that exist (nothing else of them).
 *  - `camera [--apply]` - rewrites the icon camera (item ops 4-8) of the 16 items from [PETS] (tuning after a screenshot).
 *
 * PETS-9-2712 (owner 2026-12-27 "ok helemaal akkoord met de pets"): [UNIQUE], twelve more on the same path, each with its own size, some with
 * a weapon or a talking head made by [PetMeshes]. `build [--only <key>]` makes only what is missing; `meshes [--apply]` rewrites the icon,
 * weapon and head meshes of those that exist (tuning after a screenshot); `figures [--apply]` then their npcs.
 *
 * NOTE: these rows sit AFTER the range [BurdenTrinketTool] numbers by index (npcs 14672.., items 24237..); that tool's `npcs` /
 * `items` verbs refuse to renumber, they must not be "fixed" to cover these eight.
 */
object DonatorPetTool {
    class Pet(
        val key: String,
        val name: String,
        val sourceNpc: Int,
        /** NPCType resize (ops 97/98), 128 = the source npc's own size. */
        val scale: Int,
        val zoom: Int,
        val xan: Int = 60,
        val yan: Int = 1900,
        val xof: Int = 0,
        val yof: Int = 0,
        /** Item opcode 113 (extra light on the icon, signed byte); 0 = none. The Barrows ghosts are dark without it. */
        val ambient: Int = 0,
        /**
         * BARROWS-PETS-2512: the chat head of a pet whose source npc has none (without one the pet had no Talk-to, so nobody could reach
         * its conversations): the brother's own helmet as a player wears it in a dialogue - item opcode 90 (male head) and the item's
         * recolours, read from the 667 cache 2026-12-25 (items 4708, 4716, 4724, 4732, 4745, 4753). -1 = none.
         */
        val headModel: Int = -1,
        val headRecolours: Map<Int, Int> = emptyMap(),
        /** Body models of the source npc the pet leaves out. */
        val without: Set<Int> = emptySet(),
        /** The BAS (how it stands and walks) when not the source's own. */
        bas: Int = -1,
        /** Its name in the table of [QueenPetTool.bas] when that tool made the BAS. */
        madeStance: String? = null,
        /** A weapon the npc has not in its hands, made for its skeleton (with a [figure] only the inventory icon shows it). */
        val weapon: ((Meshes) -> TexturedMesh667)? = null,
        /** The whole npc, weapon and all, on the human skeleton; takes the place of every body model and of the made weapon. */
        val figure: ((Meshes) -> TexturedMesh667)? = null,
        /** A dialogue head for an npc without one, cut from its body; [heads] = models of the cache that serve as they are. */
        val head: ((Meshes) -> TexturedMesh667)? = null,
        val heads: List<Int> = emptyList(),
        /** The merged body as it is turned or trimmed for the inventory icon. */
        val icon: (TexturedMesh667) -> TexturedMesh667 = { it },
        /** One of [UNIQUE]. */
        val unique: Boolean = false,
        /** QUEENS-2712: the see-through body of a pet that can fade away ([QueenPetTool.FORMS]). */
        val faded: ((Meshes) -> TexturedMesh667)? = null,
        /** PETHD-2912: the height of the neck in the icon model's upscaled units, from where the icon's head is drawn larger; 1 = no such head. */
        neck: Int = -1,
    ) {
        /** Item param [WHOLE_BODY_PARAM]: a fighting pet is a man unless he says otherwise, any other pet keeps its shape. */
        val neck: Int = if (neck != -1) neck else if (unique || sourceNpc in 2025..2030) MANS_NECK else 1

        /** Read when the tool asks for it: the server loads this object too and must open no file for that (HostPathTests). */
        val bas: Int by lazy { madeStance?.let { QueenPetTool.bas(it) } ?: bas }

        /**
         * BARROWS-PETS-2 (owner 2026-12-26: they fight players, so players fight them back): the brothers have an Attack option - without
         * it another player could only reach them with a spell. The server refuses it on your own pet and where the owners may not fight.
         */
        val fights: Boolean get() = unique || sourceNpc in 2025..2030

        /** With a burden trinket. PETSPEC-2912 (owner 2026-12-29, names): a fighting pet is "<name> Prime", any other pet stays "Upgraded <name>". */
        val upgradedName: String get() = if (fights) "$name Prime" else "Upgraded $name"

        /** PETSPEC-2912: the opcode 102 headicon of the pets that pray ([gg.rsmod.plugins.content.skills.summoning.PetPrayers]); -1 = none. */
        val headIcon: Int get() = HEAD_ICONS[key] ?: -1

        /** PETGLOED-2912: the graphic of the light on the floor under him ([PetGlowTool]); -1 = none. */
        val glow: Int get() = PetGlowTool.PETS[key]?.first ?: -1
    }

    /**
     * PETHD-2912 (owner 2026-12-29 "super hd wil ik hele pet", "en ook voor toekomstige pets"): the client draws an item with this param as a whole body that
     * fills the icon (RspsHdIcons.WHOLE_BODY_PARAM); the value is [Pet.neck].
     */
    const val WHOLE_BODY_PARAM = 78002
    private const val MANS_NECK = 640

    /** Reads a model of the cache in fine units. */
    fun interface Meshes {
        fun read(model: Int): TexturedMesh667

        /** DUOPETS-2912: [model] of the OSRS source cache in our format; worn in [slot] it is moved from the OSRS body onto the 667 one. */
        fun osrs(
            model: Int,
            slot: Int,
        ): TexturedMesh667 =
            ModernCacheReader(File(OsrsItemImportTool.SOURCE_CACHE)).use { reader ->
                val worn = slot.takeIf { it != GearMeshes.HEAD_MODEL }
                PetMeshes.fine(TexturedMesh667.decode(OsrsModelConversion.convert(reader, model, ArrayList(), worn, if (worn == null) null else false)))
            }

        fun body(vararg models: Int): TexturedMesh667 = TexturedMesh667.merge(models.map { read(it) }, opaque = false)
    }

    /**
     * BARROWS-HOOFD-2612: the face inside Verac's closed helmet (skin, mouth, teeth, eyes) in the helmet's own dark colour 0x2992: his chin
     * came through the visor as a pink line. Nothing of that face belongs in sight.
     */
    val VERAC_FACE: Map<Int, Int> = listOf(0x11C6, 0x0994, 0x0540, 0x189C, 0x2856, 0x2844, 0x947F, 0x053C, 0x950B).associateWith { 0x2992 }

    val PETS =
        listOf(
            Pet(
                "ahrim", "Blighted Ahrim", 2025, 80, 3450, ambient = 80, headModel = 38094,
                headRecolours = mapOf(0x2225 to 0x2910),
            ),
            Pet(
                "dharok", "1 HP Dharok", 2026, 80, 3600, ambient = 80, headModel = 39969,
                headRecolours = mapOf(0x289A to 0x2894, 0x2894 to 0x290C),
            ),
            Pet(
                "guthan", "Vampire Guthan", 2027, 80, 3450, ambient = 80, headModel = 39782,
                headRecolours = mapOf(0x289A to 0x2894, 0x1784 to 0x2B84),
            ),
            Pet(
                "karil", "Karil the Silent", 2028, 80, 3550, ambient = 80, headModel = 39872,
                headRecolours = mapOf(0x289A to 0x2894, 0x2894 to 0x2910, 0x2912 to 0x290C, 0x298E to 0x2A08, 0x2A0A to 0x2B84),
            ),
            Pet(
                "torag", "Tank Torag", 2029, 80, 3450, ambient = 80, headModel = 39896,
                headRecolours = mapOf(0x289A to 0x2894, 0x1784 to 0x2B84),
            ),
            Pet(
                "verac", "Verac the Merciless", 2030, 80, 3650, ambient = 80, headModel = 39735,
                headRecolours = mapOf(0x28AB to 0x2894, 0x28A3 to 0x2910, 0x289A to 0x290C, 0x2916 to 0x2A08, 0x2912 to 0x2B84, 0x298E to 0x2B82) + VERAC_FACE,
            ),
            Pet("goblin", "Pet goblin", 4261, 100, 2500),
            // SPELER-20261226-6 (owner: "pet sheep geen summoning animatie in summoning tab"): the sheep of the farms has no head, the same
            // sheep that talks (npc 1529, the same two models) has 20271.
            Pet("sheep", "Pet sheep", 43, 100, 1600, headModel = 20271),
        )

    /** Perdu's money bag (model 57402), the only thing on label 14 of the dwarf skeleton: the joint his sword hand turns about. */
    private val PERDU_HAND = doubleArrayOf(-96.0, -274.0, 0.0)

    /** How a player with an Armadyl godsword stands and walks: upright, both hands on the hilt (item 11694, param 644). */
    private const val GODSWORD_BAS = 1579

    /** How a player with the Colossal blade stands, walks and runs: HUMAN_WEAPON_GIANT01, imported from OSRS (OsrsBas.COLOSSAL_BLADE). */
    private const val COLOSSAL_BLADE_BAS = 2370

    private val HEAD_ONLY = mapOf(PetMeshes.REST to 1)

    /** The gnome skeleton (base 2649) on the human one (base 0), joint by joint; the right side is x below zero. */
    private val GNOME_RIG =
        mapOf(
            // Right arm: shoulder, upper arm, elbow, forearm, wrist, hand. Then the left one.
            30 to 21, 25 to 21, 28 to 20, 27 to 17, 22 to 17, 24 to 19, 23 to 19, 20 to 207, 21 to 196,
            55 to 25, 49 to 25, 52 to 26, 50 to 23, 46 to 23, 47 to 22, 48 to 22, 44 to 204, 45 to 195,
            // Neck, trunk, waist, hips.
            29 to 2, 32 to 8, 54 to 8, 138 to 8, 53 to 8, 31 to 8, 136 to 8, 255 to 8, 146 to 86, 148 to 29,
            145 to 41, 235 to 41, 166 to 41, 144 to 41, 159 to 41, 165 to 41, 70 to 41, 156 to 41,
            // Right leg: hip, thigh, knee, shin, ankle, heel, foot, toes. Then the left one.
            43 to 42, 40 to 42, 42 to 42, 41 to 44, 37 to 31, 39 to 32, 35 to 48, 36 to 45, 33 to 232, 34 to 234,
            66 to 40, 63 to 40, 65 to 40, 64 to 43, 60 to 37, 61 to 38, 58 to 47, 59 to 46, 56 to 236, 57 to 237,
        )

    /** The dwarf skeleton (base 297) on the human one. */
    private val DWARF_TRUNK = mapOf(0 to 2, 3 to 8, 2 to 8, 16 to 86, 37 to 29, 15 to 29, 17 to 29, 27 to 29)
    private val DWARF_ARMS = mapOf(11 to 21, 12 to 17, 13 to 19, 10 to 207, 9 to 196, 7 to 25, 4 to 23, 5 to 22, 6 to 204, 8 to 195)
    private val DWARF_LEGS =
        mapOf(
            37 to 29, 15 to 29, 17 to 29, 27 to 29, 18 to 41, 28 to 41,
            29 to 44, 31 to 31, 30 to 32, 32 to 45, 33 to 234,
            19 to 43, 20 to 37, 21 to 38, 22 to 46, 23 to 237,
        )

    /** The joints a dwarf has no vertices for: hips, ankles and the balls of the feet, right and left. */
    private val DWARF_JOINTS =
        mapOf(
            42 to doubleArrayOf(-45.0, -285.0, -6.0), 40 to doubleArrayOf(45.0, -285.0, -6.0),
            48 to doubleArrayOf(-40.0, -45.0, 5.0), 47 to doubleArrayOf(40.0, -45.0, 5.0),
            232 to doubleArrayOf(-37.0, -8.0, -25.0), 236 to doubleArrayOf(37.0, -8.0, -25.0),
        )

    private fun gear(
        key: String,
        name: String,
        scale: Int,
        bas: Int = GearMeshes.PLAIN_BAS,
        zoom: Int = 4000,
        yan: Int = 1900,
    ) = Pet(
        key, name, QueenMeshes.SOURCE, scale, zoom, yan = yan, unique = true, bas = bas, figure = { m -> GearMeshes.figure(key, m) }, head = { m -> GearMeshes.head(key, m) },
    )

    private fun funny(
        key: String,
        name: String,
        bas: Int,
        zoom: Int = 4000,
        yan: Int = 1900,
    ) = Pet(
        key, name, QueenMeshes.SOURCE, 80, zoom, yan = yan, unique = true, bas = bas, figure = { m -> FunnyMeshes.figure(key, m) }, head = { m -> FunnyMeshes.head(key, m) },
    )

    /** PETHD-2912: a 667 pet with its own body and chat head, both with rounder shapes ([PetMeshes.rounded]). */
    private fun creature(
        key: String,
        name: String,
        npc: Int,
        scale: Int,
        zoom: Int,
        body: Int,
        head: Int,
        back: Double = 0.0,
    ) = Pet(
        key, name, npc, scale, zoom, yan = 1900, unique = true, neck = 1,
        figure = { m -> PetMeshes.moved(PetMeshes.rounded(m.read(body)), shift = doubleArrayOf(0.0, 0.0, back)) },
        head = { m -> PetMeshes.rounded(m.read(head)) },
    )

    /** The bull's head of Revenant maledictus by its labels, 83 = the lower jaw. */
    private val DICK_HEAD = setOf(77, 78, 80, 81, 83, 84, 85, 86, 87, 88, 91, 92, 93, 94, 95, 97, 98, 175)

    /**
     * PETS-9-2712: the twelve unique pets (server side: UniquePet, same names and scales). The scale is tuned next to 1 HP Dharok: a man is 80,
     * smaller races and monsters come out about as large as the brothers.
     */
    val UNIQUE =
        listOf(
            Pet(
                "lil_chicken", "Lil' Chicken", 3375, 30, 4600, unique = true, neck = 1, yan = 1900,
                head = { m ->
                    val body = m.read(7728)
                    val labels = PetMeshes.labels(body)
                    PetMeshes.head(PetMeshes.cut(body) { labels[it] in 12..16 }, sideways = true)
                },
                icon = { mesh -> PetMeshes.moved(mesh) { v -> doubleArrayOf(v[2], v[1], -v[0]) } },
            ),
            Pet(
                "crazy_gnome", "Crazy Gnome", 159, 65, 2850, unique = true, neck = 1, bas = GODSWORD_BAS,
                figure = { m ->
                    PetMeshes.onHumanRig(
                        listOf(PetMeshes.Limb(m.read(62816), HEAD_ONLY)) + listOf(62820, 62814, 62819, 62815).map { PetMeshes.Limb(m.read(it), GNOME_RIG) },
                        scale = 1.7, weapon = m.read(27731), hilt = doubleArrayOf(-126.0, -356.0, -6.0), weaponScale = 1.4,
                    )
                },
                weapon = { m -> PetMeshes.inHand(m.read(27731), grip = 60, degrees = -55.0, hand = doubleArrayOf(-76.0, -168.0, -8.0), label = 23, shorten = 48) },
            ),
            Pet("durial321", "Durial321", 14463, 80, 3700, unique = true),
            Pet(
                "lil_dick", "Lil' Dick", 15069, 30, 10000, unique = true, neck = 1,
                head = { m ->
                    val body = m.read(28927)
                    val labels = PetMeshes.labels(body)
                    PetMeshes.head(PetMeshes.cut(body) { labels[it] in DICK_HEAD }, height = 1100.0) { label, _ -> label == 83 }
                },
                // Beside the bull the model carries the shields, stones and portals of his attacks.
                icon = { mesh -> PetMeshes.cut(mesh) { kotlin.math.abs(mesh.vertices[it][0]) < 1000 } },
            ),
            Pet(
                // SPELER-20261227-11: his dialogue head (62586) is bare, he wears a wizard's hat (62554). A head of the classic rig is his body's
                // four times as large; 15 is its skull, which the hat sits on.
                "small_mark", "Small Mark", 14464, 80, 3450, unique = true,
                head = { m ->
                    PetMeshes.rigged(
                        listOf(
                            PetMeshes.Limb(m.read(62586)),
                            PetMeshes.Limb(PetMeshes.moved(m.read(62554), 4.0, doubleArrayOf(0.0, 2848.0, 96.0)), mapOf(PetMeshes.REST to 15)),
                        ),
                    )
                },
            ),
            Pet(
                // He carries his dragon scimitar already (model 63350).
                "i_dscim_you", "I DSCIM YOU", 14469, 80, 3450, unique = true,
                head = { m -> PetMeshes.head(m.body(62906, 62972, 54630)) },
            ),
            Pet("cow1337", "Cow1337", 5210, 80, 3450, unique = true),
            Pet(
                "enraged_perdu", "Enraged Perdu", 14394, 73, 3000, unique = true, neck = 1, without = setOf(57402), bas = COLOSSAL_BLADE_BAS,
                figure = { m ->
                    PetMeshes.onHumanRig(
                        listOf(
                            PetMeshes.Limb(m.read(57317), HEAD_ONLY), PetMeshes.Limb(m.read(57351), HEAD_ONLY), PetMeshes.Limb(m.read(57381), DWARF_TRUNK),
                            PetMeshes.Limb(m.read(57399), DWARF_ARMS), PetMeshes.Limb(m.read(57442), mapOf(PetMeshes.REST to 8)),
                            PetMeshes.Limb(m.read(57461), DWARF_LEGS), PetMeshes.Limb(m.read(57462), DWARF_LEGS),
                        ),
                        scale = 1.32, weapon = m.read(64838), hilt = doubleArrayOf(-128.0, -362.0, -3.0),
                        // As large as leaves the point on the ground: he drags it along, as in OSRS (owner: the walk and run of the OSRS Wiki).
                        weaponScale = 0.95, joints = DWARF_JOINTS,
                    )
                },
                weapon = { m -> PetMeshes.counterweight(PetMeshes.inHand(m.read(64838), 120, -20.0, doubleArrayOf(-96.0, -272.0, -10.0), 14), PERDU_HAND, 14) },
            ),
            Pet(
                "battlemage_sara", "Battlemage Sara", 913, 80, 3450, unique = true,
                head = { m -> PetMeshes.head(m.body(217, 250)) { _, at -> at[1] > -20 && at[2] < -150 && at[0] in -260..260 } },
            ),
            Pet(
                "battlemage_zammy", "Battlemage Zammy", 912, 80, 3450, unique = true,
                head = { m ->
                    val hood = m.body(207, 246, 243)
                    PetMeshes.head(PetMeshes.cut(hood) { hood.vertices[it][1] < -655 }) { _, at -> at[1] > 200 && at[2] < -150 && at[0] in -260..260 }
                },
            ),
            Pet(
                "battlemage_guthix", "Battlemage Guthix", 914, 100, 2800, unique = true, neck = 1,
                head = { m -> PetMeshes.head(m.body(62970, 62999)) { _, at -> at[1] > -10 && at[2] < -150 && at[0] in -280..280 } },
            ),
            Pet("stranger", "Backstabber", 1919, 80, 3450, unique = true),
            // QUEENS-2712 (owner 2026-12-27): the two monsters as they are, the two Queens dressed on the human skeleton.
            Pet(
                "hopeless_creature", "Hopeless creature", 3655, 72, 3000, unique = true, neck = 1, yan = 1850, xan = 200,
                head = { m -> QueenMeshes.hopelessHead(m) },
            ),
            Pet(
                "fear_reaper", "Fear reaper", 3649, 64, 5600, unique = true, neck = 1, yan = 1850,
                head = { m -> QueenMeshes.reaperHead(m) },
            ),
            Pet(
                "spooky_queen", "Witch", QueenMeshes.SOURCE, 80, 4000, unique = true, madeStance = "spooky_queen",
                figure = { m -> QueenMeshes.spooky(m) }, head = { m -> QueenMeshes.spookyHead(m) }, icon = QueenMeshes::grounded,
            ),
            Pet(
                "ghost_queen", "Haunted Queen", QueenMeshes.SOURCE, 80, 4000, unique = true, madeStance = "ghost_queen",
                figure = { m -> QueenMeshes.ghost(m, QueenMeshes.GHOSTLY) }, head = { m -> QueenMeshes.ghostHead(m) }, icon = QueenMeshes::grounded,
                faded = { m -> QueenMeshes.ghost(m, QueenMeshes.FADED) },
            ),
            // GEARPETS-2712 (owner 2026-12-27): ten in gear on the human skeleton ([GearMeshes]).
            gear("amlodd", "Amlodd", 80),
            gear("cadarn", "Cadarn", 80),
            gear("crwys", "Crwys", 80),
            gear("iorwerth", "Iorwerth", 80),
            gear("meilyr", "Meilyr", 80),
            gear("trahaearn", "Trahaearn", 80),
            gear("annihilation", "Annihilation", 80),
            gear("morrigan", "Loose Cannon", 80, bas = GearMeshes.CANNON_BAS),
            gear("zuriel", "Slow Death", 80, bas = GearMeshes.STAFF_BAS),
            gear("deadman", "Deadman", 80),
            // PKERPETS-2812 (owner 2026-12-28: "angstaanjagende combatpets echte pkers"): three, two of them an Ankou.
            gear("cold_blooded", "Cold Blooded", 80, bas = GearMeshes.KARIL_BAS),
            gear("holy_smoke", "Holy Smoke", 80, bas = GearMeshes.BLESSED_SWORD_BAS),
            gear("jack", "Jack the Rusher", 80, bas = GearMeshes.SCYTHE_BAS),
            // PETSPEC-2912 (owner 2026-12-29: "volg je advies voor alles ook de voorstelle"): the starter pet, the 667 Bulldog with its own body and head.
            // Owner 2026-12-29 ("bulldog kan iets groter", size E of the four he saw): 2.6 times the 90 he started at.
            // Owner 2026-12-29 ("lijkt iets te dichtbij te followen hij mag 5 procent nog naar achter"): a twentieth of his length further back.
            creature("scrap", "Scrap", 6968, 234, 1100, body = 30448, head = 31219, back = 16.0),
            // SPELER-20261228-23 (owner 2026-12-28: "saradomin bird zamorak bird en guthix bird allemaal combat pets van maken"): the three 667 birds, as large as they are. Full grown (owl, hawk, raptor) since 2026-12-29: the young ones are one bird in three colours.
            creature("holy_pecker", "Holy Pecker", 6951, 128, 2000, body = 30489, head = 31145),
            creature("hot_wing", "Hot Wing", 6954, 128, 2000, body = 30486, head = 31149),
            creature("tweet", "Tweet of Guthix", 6957, 128, 2000, body = 30490, head = 31141),
            // DUOPETS-2912 (owner 2026-12-29, his two screenshots): "Sushi Chef" is to be the second free starter pet; the clown is "knockout en dan iets simpels".
            gear("samurai", "Sushi Chef", 80, bas = GearMeshes.KATANA_BAS),
            gear("clown", "Knockout Bob", 80, bas = GearMeshes.BOXING_BAS),
            // GEKKEPETS-2912 (owner 2026-12-29: "we gaan alle pets nu in een nieuwe chat maken"): seven funny ones ([FunnyMeshes]).
            funny("slippery_steve", "Slippery Steve", FunnyMeshes.APE_BAS),
            funny("nana", "Drive-By Nana", FunnyMeshes.SLED_BAS, yan = 250),
            funny("bank_robber", "Bank Robber", GearMeshes.PLAIN_BAS, zoom = 6200),
            Pet(
                "youre_fired", "You're Fired", 7585, 80, 3300, unique = true, neck = 1, bas = 1519, figure = { m -> FunnyMeshes.figure("youre_fired", m) },
                heads = listOf(FunnyMeshes.YOURE_FIRED_HEAD),
            ),
            funny("broke_billy", "Broke Billy", FunnyMeshes.BEGGAR_BAS),
            funny("headless_billy", "Headless Billy", FunnyMeshes.BEGGAR_BAS),
            funny("death", "Death", FunnyMeshes.CROSSBOW_BAS),
        )

    val ALL = PETS + UNIQUE

    const val CLASSIC_PETS_TABLE = BurdenTrinketTool.CLASSIC_PETS_TABLE
    const val UPGRADES_TABLE = BurdenTrinketTool.UPGRADES_TABLE
    const val ITEM_UPGRADES_TABLE = BurdenTrinketTool.ITEM_UPGRADES_TABLE
    private const val INDEX_ITEM = 19
    private const val INDEX_NPC = NpcOptionsTool.INDEX_NPC

    fun itemIdentity(pet: Pet) = "donator_pet:${pet.key}"

    fun upgradedItemIdentity(pet: Pet) = "donator_pet_upgraded:${pet.key}"

    /** PETSPEC-2912: the admin's button of a fighting pet, with the pet's own icon. */
    fun remoteItemIdentity(pet: Pet) = "donator_pet_remote:${pet.key}"

    /** Soul Split over the Witch, Ruinous Purge over Cold Blooded (gg.rsmod.plugins.api.PrayerIcon). */
    val HEAD_ICONS = mapOf("spooky_queen" to 32, "cold_blooded" to 20)
    /** The other bodies of a pet in [QueenPetTool.FORMS_TABLE], by the start of their name there. */
    private val FORMS = mapOf("Haunted Queen" to "ghost_faded", "Hopeless creature" to "hopeless_")
    const val REMOTES_TABLE = "data/cfg/pets/pet_remotes.tsv"
    val REMOTE_OPTIONS = listOf("Use effect", "Use special")

    class Segment(val opcode: Int, val start: Int, val end: Int)

    /** Every opcode of an NPCType definition with its byte range (terminator excluded); same table as [NpcRenameTool.rename]. */
    fun segments(bytes: ByteArray): List<Segment> {
        val out = ArrayList<Segment>()
        var pos = 0
        fun u8(): Int = bytes[pos++].toInt() and 0xFF
        fun skip(n: Int) {
            pos += n
        }
        fun str() {
            while (bytes[pos] != 0.toByte()) pos++
            pos++
        }
        while (true) {
            val start = pos
            val opcode = u8()
            if (opcode == 0) break
            when (opcode) {
                1 -> skip(u8() * 2)
                2 -> str()
                12 -> skip(1)
                in 30 until 35, in 150 until 155 -> str()
                40, 41 -> skip(u8() * 4)
                42 -> skip(u8())
                60, 160 -> skip(u8() * 2)
                241, 242 -> skip(u8() * 4)
                93, 99, 107, 109, 111, 141, 143, 158, 159, 162 -> {}
                95, 103 -> skip(2)
                97, 98, 102, 122, 123, 137, 138, 139, 142, 127 -> skip(2)
                100, 101, 125, 128, 140, 163, 165, 168, 119 -> skip(1)
                106, 118 -> {
                    skip(4)
                    if (opcode == 118) skip(2)
                    skip((u8() + 1) * 2)
                }
                113, 164, 155 -> skip(4)
                114, 115 -> skip(2)
                121 -> skip(u8() * 3)
                134 -> skip(9)
                135, 136 -> skip(3)
                249 -> {
                    val count = u8()
                    repeat(count) {
                        val isString = u8() == 1
                        skip(3)
                        if (isString) str() else skip(4)
                    }
                }
                else -> error("unknown NPCType opcode $opcode at offset $start")
            }
            out += Segment(opcode, start, pos)
        }
        check(pos == bytes.size) { "trailing ${bytes.size - pos} byte(s) after the terminator" }
        return out
    }

    private fun u16At(
        bytes: ByteArray,
        at: Int,
    ) = ((bytes[at].toInt() and 0xFF) shl 8) or (bytes[at + 1].toInt() and 0xFF)

    /** The npc's body models (op 1). */
    fun models(npc: ByteArray): List<Int> {
        val s = segments(npc).firstOrNull { it.opcode == 1 } ?: return emptyList()
        val count = npc[s.start + 1].toInt() and 0xFF
        return List(count) { u16At(npc, s.start + 2 + it * 2) }
    }

    /** The npc's recolours (op 40): model colour -> shown colour. */
    fun recolours(npc: ByteArray): Map<Int, Int> {
        val s = segments(npc).firstOrNull { it.opcode == 40 } ?: return emptyMap()
        val count = npc[s.start + 1].toInt() and 0xFF
        return (0 until count).associate { u16At(npc, s.start + 2 + it * 4) to u16At(npc, s.start + 4 + it * 4) }
    }

    fun hasChathead(npc: ByteArray) = segments(npc).any { it.opcode == 60 || it.opcode == 242 }

    fun baseOptions(source: ByteArray): Array<String?> =
        if (hasChathead(source)) arrayOf("Talk-to", null, "Pick-up", null, null) else arrayOf(null, null, "Pick-up", null, null)

    /**
     * The follower: the source npc with the pet's name, no combat level, only the pet options, scaled to [Pet.scale] and flagged
     * as a follower (op 141) - everything else (models, colours, animations, size, chat head) is the source's own.
     */
    fun petNpcBytes(
        source: ByteArray,
        pet: Pet,
        /** The colours of the body models: opcode 40 recolours body and head alike, so a colour the body uses keeps its own look. */
        bodyColours: Set<Int> = emptySet(),
        /** The made weapon and head ([Pet.weapon], [Pet.head]) in the cache. */
        weapon: Int? = null,
        head: Int? = null,
    ): ByteArray {
        val ownHead = pet.headModel >= 0 && !hasChathead(source)
        val heads = listOfNotNull(head).ifEmpty { pet.heads }
        val options = if (ownHead || heads.isNotEmpty()) arrayOf("Talk-to", null, "Pick-up", null, null) else baseOptions(source)
        if (pet.fights) options[1] = "Attack"
        val renamed = NpcRenameTool.rename(NpcOptionsTool.withOptions(source, options), pet.name, newLevel = 0).renamed
        val out = ByteArrayOutputStream(renamed.size + 8)
        for (s in segments(renamed)) {
            if (s.opcode == 97 || s.opcode == 98 || s.opcode == 141 || (s.opcode == 102 && pet.headIcon >= 0)) continue
            check(s.opcode != 106 && s.opcode != 118) { "npc ${pet.sourceNpc} has varbit transforms - a copy would turn into another npc" }
            if (pet.unique && s.opcode == 12) continue
            if (heads.isNotEmpty() && (s.opcode == 60 || s.opcode == 242)) continue
            if (pet.bas >= 0 && s.opcode == 127) continue
            if (s.opcode == 1 && (weapon != null || pet.without.isNotEmpty())) {
                val own = if (pet.figure != null) emptyList() else models(source).filter { it !in pet.without }
                out.write(modelList(own + listOfNotNull(weapon), 1, ModelArchive.NPC_WIDE_MODELS))
                continue
            }
            out.write(renamed, s.start, s.end - s.start)
        }
        for (op in intArrayOf(97, 98)) {
            out.write(op)
            out.write((pet.scale ushr 8) and 0xFF)
            out.write(pet.scale and 0xFF)
        }
        if (ownHead) {
            require(pet.headModel <= 0xFFFF && recolours(source).isEmpty()) { "${pet.name}: head model ${pet.headModel} / a source with recolours" }
            fun u16(v: Int) {
                out.write((v ushr 8) and 0xFF)
                out.write(v and 0xFF)
            }
            val colours = pet.headRecolours.filterKeys { it !in bodyColours }
            if (colours.isNotEmpty()) {
                out.write(40)
                out.write(colours.size)
                colours.forEach { (from, to) ->
                    u16(from)
                    u16(to)
                }
            }
            out.write(60)
            out.write(1)
            u16(pet.headModel)
        }
        if (heads.isNotEmpty()) out.write(modelList(heads, 60, ModelArchive.NPC_WIDE_HEADS))
        if (pet.bas >= 0) out.write(byteArrayOf(127, (pet.bas ushr 8).toByte(), pet.bas.toByte()))
        if (pet.headIcon >= 0) out.write(byteArrayOf(102, (pet.headIcon ushr 8).toByte(), pet.headIcon.toByte()))
        if (pet.glow >= 0) out.write(PetGlowTool.param(pet.glow))
        out.write(141)
        out.write(0)
        return out.toByteArray()
    }

    /** A list of models: with [opcode] while all ids fit two bytes, else with the 78 client's [wide] one (four bytes each). */
    internal fun modelList(
        ids: List<Int>,
        opcode: Int,
        wide: Int,
    ): ByteArray {
        val bytes = if (ids.any { ModelArchive.isWide(it) }) 4 else 2
        val out = ByteArrayOutputStream()
        out.write(if (bytes == 4) wide else opcode)
        out.write(ids.size)
        ids.forEach { id -> for (k in bytes - 1 downTo 0) out.write((id ushr (8 * k)) and 0xFF) }
        return out.toByteArray()
    }

    fun upgradedNpcBytes(
        petNpc: ByteArray,
        pet: Pet,
    ): ByteArray {
        val options = BurdenTrinketTool.upgradedOptions(baseOptions(petNpc).toList())
        // The server attacks on option 2 only (OpNpc2Handler), so Store moves to the free place after Pick-up.
        if (pet.fights) {
            options[1] = "Attack"
            options[3] = "Store"
        }
        return NpcRenameTool.rename(NpcOptionsTool.withOptions(petNpc, options), pet.upgradedName).renamed
    }

    /**
     * The npc's models as one untextured version-13 mesh (the 667 encoder writes no complex texture mappings, and every source
     * model has them): vertices in fine units, per-face priorities, colours with the npc's recolours applied. Face alpha is dropped: the
     * mesh is only the inventory icon, and a see-through ghost (the Barrows brothers) draws there as a dark blot.
     */
    fun merge(
        parts: List<ModelData>,
        recolours: Map<Int, Int>,
    ): ModelData {
        val out = ModelData(parts.sumOf { it.vertexCount }, parts.sumOf { it.faceCount }, 0)
        out.version = 13
        val priority = ByteArray(out.faceCount)
        val shading = ByteArray(out.faceCount)
        var v = 0
        var f = 0
        for (mesh in parts) {
            val scale = if (mesh.version < 13) 4 else 1
            for (i in 0 until mesh.vertexCount) {
                out.vertexX[v + i] = mesh.vertexX[i] * scale
                out.vertexY[v + i] = mesh.vertexY[i] * scale
                out.vertexZ[v + i] = mesh.vertexZ[i] * scale
            }
            for (i in 0 until mesh.faceCount) {
                out.faceA[f + i] = mesh.faceA[i] + v
                out.faceB[f + i] = mesh.faceB[i] + v
                out.faceC[f + i] = mesh.faceC[i] + v
                val colour = mesh.faceColour[i].toInt() and 0xFFFF
                out.faceColour[f + i] = (recolours[colour] ?: colour).toShort()
                priority[f + i] = mesh.facePriority?.get(i) ?: mesh.globalPriority
                shading[f + i] = mesh.shadingType?.get(i) ?: 0
            }
            v += mesh.vertexCount
            f += mesh.faceCount
        }
        out.facePriority = priority
        if (parts.any { it.shadingType != null }) out.shadingType = shading
        return out
    }

    fun itemBytes(
        pet: Pet,
        name: String,
        model: Int,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        fun u8(v: Int) = out.write(v and 0xFF)
        fun u16(v: Int) {
            u8(v ushr 8)
            u8(v)
        }
        // A model id above 0xFFFF does not fit opcode 1's u16: the 78 client's wide opcode 240 (g1 target opcode + g4 id) sets it.
        if (ModelArchive.isWide(model)) {
            require(model <= ModelArchive.MAX_MODEL_ID) { "model $model past ${ModelArchive.MAX_MODEL_ID}" }
            u8(ModelArchive.OBJ_WIDE_MODEL); u8(1); u16(model ushr 16); u16(model)
        } else {
            u8(1); u16(model)
        }
        u8(2)
        out.write(name.toByteArray(Charsets.ISO_8859_1))
        u8(0)
        u8(4); u16(pet.zoom)
        u8(5); u16(pet.xan)
        u8(6); u16(pet.yan)
        u8(7); u16(pet.xof and 0xFFFF)
        u8(8); u16(pet.yof and 0xFFFF)
        u8(12); u16(0); u16(1)
        u8(16)
        u8(249); u8(1); u8(0); u8(WHOLE_BODY_PARAM ushr 16); u16(WHOLE_BODY_PARAM); u16(pet.neck ushr 16); u16(pet.neck)
        u8(0)
        return withAmbient(out.toByteArray(), pet.ambient)
    }

    /** [item] with opcode 113 set to [ambient] (0 = no opcode); [item] must not carry the opcode yet. */
    fun withAmbient(
        item: ByteArray,
        ambient: Int,
    ): ByteArray {
        if (ambient == 0) return item
        require(ambient in -128..127 && item.last().toInt() == 0) { "ambient $ambient / item without terminator" }
        return item.copyOf(item.size - 1) + byteArrayOf(113, ambient.toByte(), 0)
    }

    internal fun rows(path: String) = File(path).readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }

    private fun appendRow(
        path: String,
        row: String,
    ) {
        val file = File(path)
        val text = file.readText()
        if (text.lines().any { it == row }) return
        file.writeText(text + (if (text.endsWith("\n")) "" else "\n") + row + "\n")
    }

    internal fun commit(
        mutations: List<CacheMutation>,
        apply: Boolean,
        what: String,
    ): Boolean {
        if (mutations.isEmpty()) {
            println("$what: NOTHING_TO_DO")
            return true
        }
        val transaction = CacheTransaction(targets = OsrsItemImportTool.TARGETS, mutations = mutations)
        val plan = transaction.preflight()
        val errors = transaction.blockingErrors(plan)
        errors.forEach { println("  BLOCKING: $it") }
        check(errors.isEmpty()) { "preflight blocked; nothing written" }
        if (!apply) {
            println("$what: DRY_RUN transaction=${transaction.id} mutations=${mutations.size}")
            return false
        }
        val applied = transaction.apply(plan)
        val problems = transaction.verify()
        if (problems.isNotEmpty()) {
            problems.forEach { println("  VERIFY_FAILURE: $it") }
            println("ROLLED_BACK ${transaction.rollback()}")
            error("transaction ${transaction.id} failed verification and was rolled back")
        }
        println("$what: APPLIED transaction=${applied.transactionId} writes=${applied.applied} VERIFY_OK")
        return true
    }

    private fun dims(m: ModelData): String {
        val s = if (m.version < 13) 4 else 1
        fun span(a: IntArray) = if (a.isEmpty()) 0 else (a.max() - a.min()) * s
        return "x=${span(m.vertexX)} y=${span(m.vertexY)} z=${span(m.vertexZ)}"
    }

    private fun meshes(library: CacheLibrary) =
        Meshes { model ->
            val source = requireNotNull(ModelArchive.read(library, model)) { "model $model missing" }
            PetMeshes.fine(
                TexturedMesh667.decode(source, bare = model == GearMeshes.MAX_CAPE).also { check(TexturedMesh667.decode(it.encode()).sameAs(it)) { "model $model does not survive a round trip" } },
            )
        }

    /** What [UNIQUE] pets add to the cache, by role: the icon mesh always, the weapon and the head where the npc has none. */
    fun madeMeshes(
        pet: Pet,
        npc: ByteArray,
        m: Meshes,
    ): Map<String, ByteArray> {
        val colours = recolours(npc)
        val out = LinkedHashMap<String, TexturedMesh667>()
        val weapon = pet.weapon?.invoke(m)
        if (weapon != null) {
            // The npc's recolours run over all its models, the weapon too.
            check(weapon.colour.none { it in colours }) { "${pet.name}: his recolours would touch the weapon" }
            out["weapon"] = weapon
        }
        // Under the weapon's own model id: a pet has one made model beside its icon and head.
        pet.figure?.let { out["weapon"] = it(m) }
        pet.faded?.let { out["faded"] = it(m) }
        pet.head?.let { out["head"] = it(m) }
        // A figure without a made weapon is the whole pet (the Queens): the source npc only lends its skeleton.
        val body =
            if (pet.figure != null && weapon == null) listOf(out.getValue("weapon"))
            else models(npc).filter { it !in pet.without }.map { m.read(it) } + listOfNotNull(weapon?.let { bare(it) })
        out["model"] = PetMeshes.recoloured(pet.icon(TexturedMesh667.merge(body, opaque = false)), colours)
        return out.mapValues { (role, mesh) ->
            mesh.encode().also { check(TexturedMesh667.decode(it).sameAs(mesh)) { "${pet.name}: the $role mesh does not decode back" } }
        }
    }

    /** Without the faces nobody sees (the counterweights): an icon needs no joints. */
    private fun bare(mesh: TexturedMesh667): TexturedMesh667 {
        val alpha = mesh.alpha ?: return mesh
        val seen = mesh.faces.indices.filter { (alpha[it].toInt() and 0xFF) < 255 }.flatMap { mesh.faces[it].toList() }.toSet()
        return PetMeshes.cut(mesh) { it in seen }
    }

    fun meshIdentity(
        pet: Pet,
        role: String,
    ) = "donator_pet_${if (role == "model") "mesh" else role}:${pet.key}"

    /** The ids the asset map gives the made meshes (their upstream ids are words, which the orchestrator's own reader skips). */
    internal fun madeIds(): Map<String, Int> {
        val pattern = Regex("upstream_id: (donator_pet_(?:mesh|weapon|head|faded):\\S+)\\s+local_id: (\\d+)")
        return pattern.findAll(File(OsrsItemImportTool.ASSET_MAP).readText()).associate { it.groupValues[1] to it.groupValues[2].toInt() }
    }

    private fun build(
        apply: Boolean,
        only: String?,
    ) {
        val chosen = ALL.filter { only == null || it.key == only }
        require(chosen.isNotEmpty()) { "no pet '$only': ${ALL.map { it.key }}" }
        val targets = OsrsItemImportTool.TARGETS
        val assetMap = File(OsrsItemImportTool.ASSET_MAP)
        val sources = HashMap<String, ByteArray>()
        val meshes = HashMap<String, ByteArray>()
        val made = HashMap<String, Map<String, ByteArray>>()
        val direct = HashMap<String, Int>()
        val bodyColours = HashMap<String, Set<Int>>()
        var library = CacheLibrary(targets[0])
        try {
            for (pet in chosen) {
                val npc = requireNotNull(library.data(INDEX_NPC, pet.sourceNpc ushr 7, pet.sourceNpc and 0x7F)) { "npc ${pet.sourceNpc} missing" }
                sources[pet.key] = npc
                val ids = models(npc)
                val recol = recolours(npc)
                check(ids.isNotEmpty()) { "npc ${pet.sourceNpc} has no models" }
                if (pet.unique) {
                    val own = madeMeshes(pet, npc, meshes(library))
                    made[pet.key] = own
                    own.forEach { (role, bytes) ->
                        val mesh = TexturedMesh667.decode(bytes)
                        println("MESH ${pet.name}: $role ${mesh.vertices.size} vertices ${mesh.faces.size} faces ${mesh.spaces.size} texture spaces, ${bytes.size} bytes")
                    }
                    continue
                }
                if (pet.headModel >= 0) {
                    fun colours(model: Int) =
                        Rev667ModelDecoder.decode(requireNotNull(ModelArchive.read(library, model)) { "model $model missing" }, geometryOnly = true)
                            .let { m -> (0 until m.faceCount).map { m.faceColour[it].toInt() and 0xFFFF }.toSet() }
                    val body = ids.flatMap { colours(it) }.toSet()
                    bodyColours[pet.key] = body
                    val head = colours(pet.headModel)
                    println("HEAD ${pet.name}: model ${pet.headModel}, recoloured ${pet.headRecolours.keys.count { it in head && it !in body }}, " +
                        "left as they are because the body has them ${pet.headRecolours.keys.filter { it in head && it in body }.map { "0x%04X".format(it) }}")
                }
                if (ids.size == 1 && recol.isEmpty()) {
                    // One model and no recolour: the item shows the npc's own model, textures and all.
                    direct[pet.key] = ids[0]
                    val m = Rev667ModelDecoder.decode(requireNotNull(ModelArchive.read(library, ids[0])), geometryOnly = true)
                    println("MESH ${pet.name}: npc model ${ids[0]} used as it is (${dims(m)})")
                } else {
                    val parts = ids.map { Rev667ModelDecoder.decode(requireNotNull(ModelArchive.read(library, it)) { "model $it missing" }, geometryOnly = true) }
                    val merged = merge(parts, recol)
                    val bytes = Rev667ModelEncoder.encode(merged)
                    val differences = ModelConvertTool.compare(merged, Rev667ModelDecoder.decode(bytes))
                    check(differences.isEmpty()) { "${pet.name}: the merged mesh does not decode back: $differences" }
                    meshes[pet.key] = bytes
                    println("MESH ${pet.name}: models $ids recolours=${recol.size} -> vertices=${merged.vertexCount} faces=${merged.faceCount} bytes=${bytes.size} (${dims(merged)})")
                }
            }
        } finally {
            library.close()
        }

        // ---- items -------------------------------------------------------------------------------------------------------------
        val mapped = ImportBatchOrchestrator.readExistingMapping(assetMap).itemLocalIdBySourceIdentity
        val itemIds = HashMap<String, Int>()
        val modelIds = HashMap(madeIds())
        val missing = chosen.filter { itemIdentity(it) !in mapped || upgradedItemIdentity(it) !in mapped }
        chosen.flatMap { listOf(itemIdentity(it), upgradedItemIdentity(it)) }.forEach { id -> mapped[id]?.let { itemIds[id] = it } }
        println("ITEMS: ${chosen.size - missing.size} pets already imported, missing ${missing.map { it.name }}")
        if (missing.isNotEmpty()) {
            missing.forEach { pet -> check(itemIdentity(pet) !in mapped && upgradedItemIdentity(pet) !in mapped) { "${pet.name}: only one of the two items is in the asset map" } }
            val census = ModelNamespaceCensusTool.census(targets[0], targets[1], assetMap)
            check(census.physicalDivergentIds.isEmpty() && census.referencedDivergentIds.isEmpty()) { "target caches diverge" }
            val candidates = OsrsItemImportTool.meshModelCandidates(census)
            val batch =
                missing.flatMap { pet ->
                    val own =
                        made[pet.key]?.map { (role, bytes) -> ImportBatchOrchestrator.ModelSource(meshIdentity(pet, role), role, bytes) }
                            ?: listOfNotNull(meshes[pet.key]?.let { ImportBatchOrchestrator.ModelSource(meshIdentity(pet, "model"), "model", it) })
                    fun model(local: Map<String, Int>) = local[meshIdentity(pet, "model")] ?: direct.getValue(pet.key)
                    listOf(
                        ImportBatchOrchestrator.ItemSource(itemIdentity(pet), pet.name, own) { local -> itemBytes(pet, pet.name, model(local)) },
                        ImportBatchOrchestrator.ItemSource(upgradedItemIdentity(pet), pet.upgradedName, own) { local ->
                            itemBytes(pet, pet.upgradedName, model(local))
                        },
                    )
                }
            val result =
                ImportBatchOrchestrator.orchestrate(
                    targets = targets,
                    batch = batch,
                    assetMapFile = assetMap,
                    modelSafeFreeStart = census.safeFreeRange.first,
                    modelSafeFreeEnd = census.safeFreeRange.last,
                    apply = apply,
                    modelCandidates = candidates,
                ) { plan ->
                    plan.items.forEach {
                        itemIds[it.source.sourceIdentity] = it.localId
                        it.models.forEach { m -> modelIds[m.source.sourceIdentity] = m.localId }
                        println("PLAN item ${it.localId} '${it.source.name}' models=${it.models.map { m -> m.localId }} bytes=${it.bytes.size}")
                    }
                }
            println("ITEMS: transaction ${result.transactionId} applied=${result.applyResult != null} finalized=${result.newlyFinalized.size}")
        }

        // ---- npcs --------------------------------------------------------------------------------------------------------------
        val classicRows = rows(CLASSIC_PETS_TABLE)
        val upgradeRows = rows(UPGRADES_TABLE)
        val mutations = ArrayList<CacheMutation>()
        val npcIds = HashMap<String, Pair<Int, Int>>()
        library = CacheLibrary(targets[0])
        try {
            var highest = -1
            for (id in 0 until 40_000) if (library.data(INDEX_NPC, id ushr 7, id and 0x7F) != null) highest = id
            var free = highest + 1
            println("NPCS: highest npc in the cache = $highest")
            for (pet in chosen) {
                val petBytes =
                    petNpcBytes(
                        sources.getValue(pet.key), pet, bodyColours[pet.key].orEmpty(),
                        weapon = if (pet.weapon != null || pet.figure != null) modelIds.getValue(meshIdentity(pet, "weapon")) else null,
                        head = pet.head?.let { modelIds.getValue(meshIdentity(pet, "head")) },
                    )
                val upBytes = upgradedNpcBytes(petBytes, pet)
                val knownNpc = classicRows.firstOrNull { it[0] == pet.name }?.get(2)?.trim()?.toInt()
                val knownUp = knownNpc?.let { base -> upgradeRows.firstOrNull { it[0].trim().toInt() == base }?.get(1)?.trim()?.toInt() }
                val petId = knownNpc ?: free++
                val upId = knownUp ?: free++
                npcIds[pet.key] = petId to upId
                for ((id, bytes, name) in listOf(Triple(petId, petBytes, pet.name), Triple(upId, upBytes, pet.upgradedName))) {
                    val def = gg.rsmod.game.fs.def.NpcDef(id).also { it.decode(io.netty.buffer.Unpooled.wrappedBuffer(bytes)) }
                    check(!pet.unique || def.size == 1) { "npc $id '$name' is ${def.size} tiles wide" }
                    check(def.name == name && def.transforms == null && def.combatLevel <= 0) { "npc $id '$name' decodes as '${def.name}' level ${def.combatLevel}" }
                    check(def.options.any { it.equals("Pick-up", ignoreCase = true) }) { "npc $id '$name' has no Pick-up: ${def.options.toList()}" }
                    val current = library.data(INDEX_NPC, id ushr 7, id and 0x7F)
                    when {
                        current == null ->
                            mutations += CacheMutation(INDEX_NPC, id ushr 7, id and 0x7F, bytes, "DONATOR-DINGEN npc $id = $name (from ${pet.sourceNpc})")
                        current.contentEquals(bytes) -> {}
                        else -> {
                            // Only a pet this tool made itself may be rewritten (a new scale).
                            check(id == knownNpc || id == knownUp) { "npc $id is taken by other content - refusing to overwrite" }
                            mutations +=
                                CacheMutation(INDEX_NPC, id ushr 7, id and 0x7F, bytes, "DONATOR-DINGEN npc $id = $name (rewritten)", CacheItemProbeTool.sha1(current))
                        }
                    }
                    println("PLAN npc $id '$name' options=${def.options.toList().take(5)} size=${def.size} bytes=${bytes.size}")
                }
            }
        } finally {
            library.close()
        }
        val written = commit(mutations, apply, "NPCS")
        if (!apply || !written) return

        // ---- tables ------------------------------------------------------------------------------------------------------------
        for (pet in chosen) {
            val item = itemIds.getValue(itemIdentity(pet))
            val upItem = itemIds.getValue(upgradedItemIdentity(pet))
            val (npc, upNpc) = npcIds.getValue(pet.key)
            appendRow(CLASSIC_PETS_TABLE, "${pet.name}\t$item\t$npc")
            appendRow(UPGRADES_TABLE, "$npc\t$upNpc\t${pet.upgradedName}")
            appendRow(ITEM_UPGRADES_TABLE, "$item\t$upItem\t${pet.upgradedName}")
            println("PET ${pet.name}: item $item / $upItem, npc $npc / $upNpc")
        }
        println("TABLES written: $CLASSIC_PETS_TABLE, $UPGRADES_TABLE, $ITEM_UPGRADES_TABLE")
    }

    /** Rewrites the options of the fighting pets' npcs in place: Attack for the brothers ([Pet.fights]). */
    private fun options(apply: Boolean) {
        val classicRows = rows(CLASSIC_PETS_TABLE)
        val upgradeRows = rows(UPGRADES_TABLE)
        val mutations = ArrayList<CacheMutation>()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            for (pet in PETS.filter { it.fights }) {
                val npc = classicRows.first { it[0] == pet.name }[2].trim().toInt()
                val upgraded = upgradeRows.first { it[0].trim().toInt() == npc }[1].trim().toInt()
                for ((id, options) in listOf(npc to arrayOf("Talk-to", "Attack", "Pick-up", null, null), upgraded to arrayOf("Talk-to", "Attack", "Pick-up", "Store", null))) {
                    val current = requireNotNull(library.data(INDEX_NPC, id ushr 7, id and 0x7F)) { "npc $id missing" }
                    val before = gg.rsmod.game.fs.def.NpcDef(id).also { it.decode(io.netty.buffer.Unpooled.wrappedBuffer(current)) }
                    check(before.name.endsWith(pet.name)) { "npc $id is '${before.name}', not ${pet.name}" }
                    val next = NpcOptionsTool.withOptions(current, options)
                    val after = gg.rsmod.game.fs.def.NpcDef(id).also { it.decode(io.netty.buffer.Unpooled.wrappedBuffer(next)) }
                    check(after.name == before.name && after.size == before.size) { "npc $id does not decode back" }
                    println("PLAN npc $id '${before.name}' ${before.options.toList().take(5)} -> ${after.options.toList().take(5)}")
                    if (!next.contentEquals(current)) {
                        mutations += CacheMutation(INDEX_NPC, id ushr 7, id and 0x7F, next, "BARROWS-PETS-2 npc $id options", CacheItemProbeTool.sha1(current))
                    }
                }
            }
        } finally {
            library.close()
        }
        commit(mutations, apply, "OPTIONS")
    }

    /** PETNAMEN-2712: the follower, its item and both Upgraded copies get the name in [ALL], in place. */
    private fun names(apply: Boolean) {
        val classicRows = rows(CLASSIC_PETS_TABLE)
        val upgradeRows = rows(UPGRADES_TABLE)
        val itemUpgradeRows = rows(ITEM_UPGRADES_TABLE)
        val mutations = ArrayList<CacheMutation>()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            for (pet in ALL) {
                val row = classicRows.first { it[0] == pet.name }
                val item = row[1].trim().toInt()
                val npc = row[2].trim().toInt()
                val upItem = itemUpgradeRows.first { it[0].trim().toInt() == item }[1].trim().toInt()
                val upNpc = upgradeRows.first { it[0].trim().toInt() == npc }[1].trim().toInt()
                // The other bodies of a pet carry its name too ([QueenPetTool]): the Haunted Queen while she fades away.
                val shapes =
                    rows(QueenPetTool.FORMS_TABLE).filter { it[0].startsWith(FORMS[pet.name] ?: return@filter false) }.map {
                        it[1].trim().toInt() to (if (it[0].endsWith("_upgraded")) pet.upgradedName else pet.name)
                    }
                for ((id, name) in listOf(npc to pet.name, upNpc to pet.upgradedName) + shapes) {
                    val current = requireNotNull(library.data(INDEX_NPC, id ushr 7, id and 0x7F)) { "npc $id missing" }
                    val before = gg.rsmod.game.fs.def.NpcDef(id).also { it.decode(io.netty.buffer.Unpooled.wrappedBuffer(current)) }
                    if (before.name == name) continue
                    val next = NpcRenameTool.rename(current, name).renamed
                    val after = gg.rsmod.game.fs.def.NpcDef(id).also { it.decode(io.netty.buffer.Unpooled.wrappedBuffer(next)) }
                    check(after.name == name && after.size == before.size && after.options.toList() == before.options.toList()) { "npc $id does not decode back" }
                    println("PLAN npc $id '${before.name}' -> '$name'")
                    mutations += CacheMutation(INDEX_NPC, id ushr 7, id and 0x7F, next, "PETNAMEN npc $id", CacheItemProbeTool.sha1(current))
                }
                for ((id, name) in listOf(item to pet.name, upItem to pet.upgradedName)) {
                    val current = requireNotNull(library.data(INDEX_ITEM, id ushr 8, id and 0xFF)) { "item $id missing" }
                    val was = ItemDefCodec.readName(current)
                    if (was == name) continue
                    val next = ItemDefCodec.cloneWithOverrides(current, mapOf(2 to name))
                    check(ItemDefCodec.readName(next) == name) { "item $id does not decode back" }
                    println("PLAN item $id '$was' -> '$name'")
                    mutations += CacheMutation(INDEX_ITEM, id ushr 8, id and 0xFF, next, "PETNAMEN item $id", CacheItemProbeTool.sha1(current))
                }
            }
        } finally {
            library.close()
        }
        commit(mutations, apply, "NAMES")
    }

    /** Gives a pet that was made without a head its [Pet.headModel], and Talk-to with it: the follower and its Upgraded copy, in place. */
    private fun heads(apply: Boolean) {
        val mutations = ArrayList<CacheMutation>()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            for (pet in PETS.filter { it.headModel >= 0 }) {
                val npc = rows(CLASSIC_PETS_TABLE).first { it[0] == pet.name }[2].trim().toInt()
                val upgraded = rows(UPGRADES_TABLE).first { it[0].trim().toInt() == npc }[1].trim().toInt()
                val plain = arrayOf("Talk-to", null, "Pick-up", null, null)
                for ((id, options) in listOf(npc to plain, upgraded to BurdenTrinketTool.upgradedOptions(plain.toList()))) {
                    val current = requireNotNull(library.data(INDEX_NPC, id ushr 7, id and 0x7F)) { "npc $id missing" }
                    if (hasChathead(current)) continue
                    val named = NpcOptionsTool.withOptions(current, options)
                    val next = named.copyOf(named.size - 1) + byteArrayOf(60, 1, (pet.headModel ushr 8).toByte(), pet.headModel.toByte(), 0)
                    val after = gg.rsmod.game.fs.def.NpcDef(id).also { it.decode(io.netty.buffer.Unpooled.wrappedBuffer(next)) }
                    check(after.name.endsWith(pet.name) && after.chatheadModels?.toList() == listOf(pet.headModel)) { "npc $id does not decode back" }
                    println("PLAN npc $id '${after.name}' head ${pet.headModel}, ${after.options.toList().take(5)}")
                    mutations += CacheMutation(INDEX_NPC, id ushr 7, id and 0x7F, next, "SPELER-20261226-6 npc $id head", CacheItemProbeTool.sha1(current))
                }
            }
        } finally {
            library.close()
        }
        commit(mutations, apply, "HEADS")
    }

    /** Rewrites the icon camera of the 16 items from [PETS]. */
    private fun camera(apply: Boolean) {
        val mapped = ImportBatchOrchestrator.readExistingMapping(File(OsrsItemImportTool.ASSET_MAP)).itemLocalIdBySourceIdentity
        val mutations = ArrayList<CacheMutation>()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            for (pet in ALL) {
                for (identity in listOf(itemIdentity(pet), upgradedItemIdentity(pet))) {
                    val id = mapped[identity] ?: continue
                    val current = requireNotNull(library.data(INDEX_ITEM, id ushr 8, id and 0xFF)) { "item $id missing" }
                    val next =
                        withAmbient(
                            ItemDefCodec.cloneWithOverrides(
                                current,
                                emptyMap(),
                                shortOverrides = mapOf(4 to pet.zoom, 5 to pet.xan, 6 to pet.yan, 7 to (pet.xof and 0xFFFF), 8 to (pet.yof and 0xFFFF)),
                                removedOpcodes = setOf(113),
                                intParams = mapOf(WHOLE_BODY_PARAM to pet.neck),
                            ),
                            pet.ambient,
                        )
                    if (next.contentEquals(current)) continue
                    println("PLAN item $id '${ItemDefCodec.readName(current)}' camera zoom=${pet.zoom} xan=${pet.xan} yan=${pet.yan} xof=${pet.xof} yof=${pet.yof} ambient=${pet.ambient} neck=${pet.neck}")
                    mutations += CacheMutation(INDEX_ITEM, id ushr 8, id and 0xFF, next, "DONATOR-DINGEN item $id icon camera", CacheItemProbeTool.sha1(current))
                }
            }
        } finally {
            library.close()
        }
        commit(mutations, apply, "CAMERA")
    }

    /** Rewrites the made meshes of the [UNIQUE] pets that exist: same model ids, new shape. A head that is new to a pet gets a free id. */
    private fun remesh(apply: Boolean, only: Set<String> = emptySet()) {
        val ids = madeIds()
        val mutations = ArrayList<CacheMutation>()
        val added = LinkedHashMap<String, ByteArray>()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            for (pet in UNIQUE) {
                if (only.isNotEmpty() && pet.key !in only) continue
                val npc = requireNotNull(library.data(INDEX_NPC, pet.sourceNpc ushr 7, pet.sourceNpc and 0x7F)) { "npc ${pet.sourceNpc} missing" }
                if (ids.keys.none { it.endsWith(":${pet.key}") }) continue
                for ((role, bytes) in madeMeshes(pet, npc, meshes(library))) {
                    val identity = meshIdentity(pet, role)
                    val model = ids[identity]
                    if (model == null) {
                        check(role == "head" || role == "weapon" && pet.figure != null) { "${pet.name} has no $role yet" }
                        added[identity] = bytes
                        continue
                    }
                    val current = requireNotNull(ModelArchive.read(library, model)) { "model $model missing" }
                    if (bytes.contentEquals(current)) continue
                    println("PLAN model $model (${pet.name}, $role) ${current.size} -> ${bytes.size} bytes")
                    mutations += CacheMutation(ModelArchive.MODELS, model, 0, bytes, "PETS-9-2712 $role mesh $model (${pet.name})", CacheItemProbeTool.sha1(current))
                }
            }
        } finally {
            library.close()
        }
        val assetMap = File(OsrsItemImportTool.ASSET_MAP)
        val rows = StringBuilder()
        if (added.isNotEmpty()) {
            val census = ModelNamespaceCensusTool.census(OsrsItemImportTool.TARGETS[0], OsrsItemImportTool.TARGETS[1], assetMap)
            check(census.physicalDivergentIds.isEmpty() && census.referencedDivergentIds.isEmpty()) { "target caches diverge" }
            val candidates = OsrsItemImportTool.meshModelCandidates(census)
            val reserved = HashSet<Int>()
            rows.append("  - name: dialogue heads of pets that already existed (DonatorPetTool meshes)\n    status: IMPORTED_BY_PET_TOOL\n    models:\n")
            for ((identity, bytes) in added) {
                val model = ModelIdAllocator.resolveFromCandidates(identity, "head", emptyMap(), candidates, reserved).also { reserved += it }
                println("PLAN new model $model ($identity) ${bytes.size} bytes")
                mutations += CacheMutation(ModelArchive.MODELS, model, 0, bytes, "PETS-9-2712 $identity")
                rows.append("      - role: head\n        upstream_id: $identity\n        local_id: $model\n")
            }
        }
        if (commit(mutations, apply, "MESHES") && added.isNotEmpty()) assetMap.appendText((if (assetMap.readText().endsWith("\n")) "" else "\n") + rows)
    }

    /** Rewrites the follower and its Upgraded copy of the [UNIQUE] pets whose looks changed: a [Pet.figure] with its size and stance, a new head. */
    private fun figures(apply: Boolean, only: String?) {
        val ids = madeIds()
        val mutations = ArrayList<CacheMutation>()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            for (pet in UNIQUE.filter { only == null || it.key == only }) {
                val source = requireNotNull(library.data(INDEX_NPC, pet.sourceNpc ushr 7, pet.sourceNpc and 0x7F)) { "npc ${pet.sourceNpc} missing" }
                val npc = rows(CLASSIC_PETS_TABLE).first { it[0] == pet.name }[2].trim().toInt()
                val upgraded = rows(UPGRADES_TABLE).first { it[0].trim().toInt() == npc }[1].trim().toInt()
                val plain = petNpcBytes(source, pet, weapon = ids[meshIdentity(pet, "weapon")], head = ids[meshIdentity(pet, "head")])
                for ((id, next) in listOf(npc to plain, upgraded to upgradedNpcBytes(plain, pet))) {
                    val current = requireNotNull(library.data(INDEX_NPC, id ushr 7, id and 0x7F)) { "npc $id missing" }
                    val before = gg.rsmod.game.fs.def.NpcDef(id).also { it.decode(io.netty.buffer.Unpooled.wrappedBuffer(current)) }
                    val after = gg.rsmod.game.fs.def.NpcDef(id).also { it.decode(io.netty.buffer.Unpooled.wrappedBuffer(next)) }
                    check(before.name == after.name && before.size == after.size && before.options.toList() == after.options.toList()) { "npc $id changes more than its looks" }
                    if (next.contentEquals(current)) continue
                    println("PLAN npc $id '${after.name}' ${current.size} -> ${next.size} bytes")
                    mutations += CacheMutation(INDEX_NPC, id ushr 7, id and 0x7F, next, "PETS-9-2712 npc $id on the human skeleton", CacheItemProbeTool.sha1(current))
                }
            }
        } finally {
            library.close()
        }
        commit(mutations, apply, "FIGURES")
    }

    /** Rewrites the merged icon meshes in place (the model id comes from the item's wide model opcode). */
    private fun icon(
        apply: Boolean,
        seeThrough: Boolean,
    ) {
        val mapped = ImportBatchOrchestrator.readExistingMapping(File(OsrsItemImportTool.ASSET_MAP)).itemLocalIdBySourceIdentity
        val mutations = ArrayList<CacheMutation>()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            for (pet in PETS.filter { it.fights }) {
                val npc = requireNotNull(library.data(INDEX_NPC, pet.sourceNpc ushr 7, pet.sourceNpc and 0x7F)) { "npc ${pet.sourceNpc} missing" }
                val ids = models(npc)
                val recol = recolours(npc)
                if (ids.size == 1 && recol.isEmpty()) continue
                val item = requireNotNull(mapped[itemIdentity(pet)]) { "${pet.name} is not imported yet - run build first" }
                val def = requireNotNull(library.data(INDEX_ITEM, item ushr 8, item and 0xFF)) { "item $item missing" }
                check((def[0].toInt() and 0xFF) == ModelArchive.OBJ_WIDE_MODEL && def[1].toInt() == 1) { "item $item does not start with a wide model" }
                val model = (1..4).fold(0) { acc, i -> (acc shl 8) or (def[1 + i].toInt() and 0xFF) }
                val current = requireNotNull(ModelArchive.read(library, model)) { "model $model missing" }
                // BARROWS-PETS-2 (owner 2026-12-26: "de originele maar hogere kwaliteit"): with the npc's own textures; see-through only on request.
                check(recol.isEmpty()) { "${pet.name}: a textured merge keeps the model's own colours" }
                val parts =
                    ids.map { id ->
                        val source = requireNotNull(ModelArchive.read(library, id)) { "model $id missing" }
                        TexturedMesh667.decode(source).also { part ->
                            check(TexturedMesh667.decode(part.encode()).sameAs(part)) { "model $id does not survive a round trip" }
                        }
                    }
                val merged = TexturedMesh667.merge(parts, opaque = !seeThrough)
                val bytes = merged.encode()
                check(TexturedMesh667.decode(bytes).sameAs(merged)) { "${pet.name}: the merged mesh does not decode back" }
                println("MESH ${pet.name}: ${merged.vertices.size} vertices, ${merged.faces.size} faces, ${merged.spaces.size} texture spaces")
                if (bytes.contentEquals(current)) continue
                println("PLAN model $model (${pet.name}, item $item) ${current.size} -> ${bytes.size} bytes")
                mutations += CacheMutation(ModelArchive.MODELS, model, 0, bytes, "DONATOR-DINGEN icon mesh $model (${pet.name})", CacheItemProbeTool.sha1(current))
            }
        } finally {
            library.close()
        }
        commit(mutations, apply, "ICON")
    }

    /** PETSPEC-2912: the praying pets get their headicon, the follower and its copy with a trinket, in place. */
    private fun headIcons(apply: Boolean) {
        val mutations = ArrayList<CacheMutation>()
        val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
        try {
            for (pet in ALL.filter { it.headIcon >= 0 }) {
                val npc = rows(CLASSIC_PETS_TABLE).first { it[0] == pet.name }[2].trim().toInt()
                val upNpc = rows(UPGRADES_TABLE).first { it[0].trim().toInt() == npc }[1].trim().toInt()
                for (id in listOf(npc, upNpc)) {
                    val current = requireNotNull(library.data(INDEX_NPC, id ushr 7, id and 0x7F)) { "npc $id missing" }
                    val out = ByteArrayOutputStream(current.size + 4)
                    segments(current).filter { it.opcode != 102 }.forEach { out.write(current, it.start, it.end - it.start) }
                    out.write(byteArrayOf(102, (pet.headIcon ushr 8).toByte(), pet.headIcon.toByte(), 0))
                    val next = out.toByteArray()
                    if (next.contentEquals(current)) continue
                    val before = gg.rsmod.game.fs.def.NpcDef(id).also { it.decode(io.netty.buffer.Unpooled.wrappedBuffer(current)) }
                    val after = gg.rsmod.game.fs.def.NpcDef(id).also { it.decode(io.netty.buffer.Unpooled.wrappedBuffer(next)) }
                    check(after.name == before.name && after.size == before.size && after.options.toList() == before.options.toList()) { "npc $id does not decode back" }
                    println("PLAN npc $id '${after.name}' headicon ${pet.headIcon}")
                    mutations += CacheMutation(INDEX_NPC, id ushr 7, id and 0x7F, next, "PETSPEC headicon npc $id", CacheItemProbeTool.sha1(current))
                }
            }
        } finally {
            library.close()
        }
        commit(mutations, apply, "HEADICONS")
    }

    /** PETSPEC-2912: a "<name> remote" per fighting pet: a copy of its item with the two buttons, written to [REMOTES_TABLE] (item, pet).
     * [until]: only the pets up to and including that key, so the ids come out in the order the pets were made. */
    private fun remotes(
        apply: Boolean,
        until: String? = null,
    ) {
        val assetMap = File(OsrsItemImportTool.ASSET_MAP)
        val mapped = ImportBatchOrchestrator.readExistingMapping(assetMap).itemLocalIdBySourceIdentity
        val items = rows(CLASSIC_PETS_TABLE).associate { it[0] to it[1].trim().toInt() }
        val last = until?.let { key -> ALL.indexOfFirst { it.key == key }.also { check(it >= 0) { "no pet $key" } } } ?: ALL.lastIndex
        val wanted = ALL.take(last + 1).filter { it.fights }
        val ids = HashMap<String, Int>()
        wanted.forEach { pet -> mapped[remoteItemIdentity(pet)]?.let { ids[pet.name] = it } }
        val missing = wanted.filter { it.name !in ids }
        println("REMOTES: ${ids.size} there already, missing ${missing.map { it.name }}")
        if (missing.isNotEmpty()) {
            val census = ModelNamespaceCensusTool.census(OsrsItemImportTool.TARGETS[0], OsrsItemImportTool.TARGETS[1], assetMap)
            val library = CacheLibrary(OsrsItemImportTool.TARGETS[0])
            val batch =
                try {
                    missing.map { pet ->
                        val base = items.getValue(pet.name)
                        val current = requireNotNull(library.data(INDEX_ITEM, base ushr 8, base and 0xFF)) { "item $base missing" }
                        val named = ItemDefCodec.cloneWithOverrides(current, mapOf(2 to "${pet.name} remote"))
                        val out = ByteArrayOutputStream(named.size + 32)
                        out.write(named, 0, named.size - 1)
                        REMOTE_OPTIONS.forEachIndexed { i, option ->
                            out.write(35 + i)
                            out.write(option.toByteArray(Charsets.ISO_8859_1))
                            out.write(0)
                        }
                        out.write(0)
                        val bytes = out.toByteArray()
                        check(ItemDefCodec.readName(bytes) == "${pet.name} remote") { "${pet.name} remote does not decode back" }
                        ImportBatchOrchestrator.ItemSource(remoteItemIdentity(pet), "${pet.name} remote", emptyList()) { _ -> bytes }
                    }
                } finally {
                    library.close()
                }
            ImportBatchOrchestrator.orchestrate(
                targets = OsrsItemImportTool.TARGETS, batch = batch, assetMapFile = assetMap, modelSafeFreeStart = census.safeFreeRange.first,
                modelSafeFreeEnd = census.safeFreeRange.last, apply = apply, modelCandidates = OsrsItemImportTool.meshModelCandidates(census),
            ) { plan ->
                plan.items.forEach {
                    println("PLAN item ${it.localId} '${it.source.name}' bytes=${it.bytes.size}")
                    ids[it.source.name.removeSuffix(" remote")] = it.localId
                }
            }
        }
        if (!apply) return
        File(REMOTES_TABLE).writeText("# item\tpet - PETSPEC-2912, written by DonatorPetTool remotes\n" + wanted.joinToString("") { "${ids.getValue(it.name)}\t${it.name}\n" })
        println("TABLE written: $REMOTES_TABLE")
    }

    @JvmStatic
    fun main(args: Array<String>) {
        when (args.getOrNull(0)) {
            "build" -> build("--apply" in args, args.indexOf("--only").takeIf { it >= 0 }?.let { args[it + 1] })
            "meshes" -> remesh("--apply" in args, args.indexOf("--only").takeIf { it >= 0 }?.let { args[it + 1].split(',').toSet() } ?: emptySet())
            "figures" -> figures("--apply" in args, args.indexOf("--only").takeIf { it >= 0 }?.let { args[it + 1] })
            "options" -> options("--apply" in args)
            "names" -> names("--apply" in args)
            "headicons" -> headIcons("--apply" in args)
            "remotes" -> remotes("--apply" in args, args.indexOf("--until").takeIf { it >= 0 }?.let { args[it + 1] })
            "camera" -> camera("--apply" in args)
            "heads" -> heads("--apply" in args)
            "icon" -> icon("--apply" in args, "--see-through" in args)
            else -> error("Usage: build [--apply] [--only <key>] | meshes [--apply] | figures [--apply] | options [--apply] | camera [--apply] | icon [--apply] [--see-through]")
        }
    }
}
