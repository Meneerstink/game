package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import io.netty.buffer.ByteBuf
import io.netty.buffer.Unpooled
import java.io.File
import kotlin.math.roundToInt

/**
 * Imports complete OSRS item definitions (inventory, worn and head meshes, icon camera, menu text,
 * recolours, noted variants) from the pinned OpenRS2 2686 cache into both rev-667 caches
 * (`C:\RSPS\archive\historical-agent-documents\plans\OSRS_IMPORT_CLAUDE_PLAN_2026-09-13.md`, writer claim OSRS-IMPORT).
 *
 * Every write goes through [ImportBatchOrchestrator] -> [CacheTransaction]. Meshes are allocated from
 * a fresh [ModelNamespaceCensusTool] run (proven-free holes above 32767 first, then the append range),
 * shared meshes are written once per batch. Nothing is authored by hand except the explicitly listed
 * rev-667 client params per [Spec], each of which must name its 667 evidence in the batch table.
 *
 * Usage: `<batch> [--apply] [--yml-out=<file>]`. Without `--apply` only plan + preflight run.
 */
object OsrsItemImportTool {
    /**
     * N12: [converted] (a 667 mesh) with OsrsDecalLiftTool's lift applied, or unchanged when no detail face is hidden. A mesh the 667
     * codec does not round-trip exactly is left as it is (the lift tool skips those as well).
     */
    fun decalLifted(converted: ByteArray): ByteArray {
        val model = runCatching { Rev667ModelDecoder.decode(converted) }.getOrNull() ?: return converted
        if (!Rev667ModelEncoder.encode(model).contentEquals(converted)) return converted
        return OsrsDecalLiftTool.liftAll(model)?.let { Rev667ModelEncoder.encode(it.first) } ?: converted
    }

    // N522 bundle 5: RSPS_OSRS_SOURCE_CACHE points one run at another OSRS cache (import-source/openrs2-1276 = build 211, the pre-2023
    // Wilderness boss rework definitions); the pinned 2686 cache stays the default.
    val SOURCE_CACHE = System.getenv("RSPS_OSRS_SOURCE_CACHE")?.takeIf { it.isNotBlank() } ?: RspsPaths.root("import-source/openrs2-2686/cache")
    val TARGETS = listOf(RspsPaths.data("cache"), RspsPaths.root("file-server/cache"))
    val ASSET_MAP = RspsPaths.root("OSRS_IMPORT_MASTER.yml")

    /** Rev-667 bank-note template (item 1216 = `97=1215 98=799`). */
    const val NOTE_TEMPLATE = 799
    private const val ASCENSION_HAND_ITEM = 34714

    /** Spotanim model fields are signed shorts; keep ids <= this for future GFX/projectile meshes. */
    const val SPOTANIM_MODEL_LIMIT = 32767

    /**
     * Model ids for item / npc meshes, in allocation order: proven-free holes above [SPOTANIM_MODEL_LIMIT], then the append range, and
     * only when both are used up the proven-free holes at or below it, highest first. [OsrsFxImportTool] takes spotanim meshes from the
     * low holes lowest first, so the two ends meet only when the whole namespace is full. (2026-09-30: the pet batch needs ~300 meshes
     * while 21 ids above the limit were left, against 3,499 proven-free holes below it.)
     */
    fun meshModelCandidates(census: ModelNamespaceCensusTool.Report): MutableList<Int> =
        (
            census.provenFreeHoles.filter { it > SPOTANIM_MODEL_LIMIT && it <= ModelNamespaceCensusTool.MAX_MODEL_ID }.sorted() +
                census.safeFreeRange.toList() +
                census.provenFreeHoles.filter { it in 1..SPOTANIM_MODEL_LIMIT }.sortedDescending()
        ).toMutableList()

    /** PETHD-2912: the client draws the icon as large and as sharp as the window allows ([DonatorPetTool.WHOLE_BODY_PARAM], 1 = the shape as it is). */
    private val SHARP_ICON = mapOf(DonatorPetTool.WHOLE_BODY_PARAM to 1)

    data class Spec(
        val upstreamId: Int,
        /** Also import the upstream noted variant (the item must carry an upstream notedId). */
        val noted: Boolean = false,
        /** Rev-667 client params (opcode 249); see [BATCHES] for the evidence of each id. */
        val rev667Params: Map<Int, Int> = emptyMap(),
        /** Server `weapon_type` (items.yml); -1 for non-weapons. */
        val weaponType: Int = -1,
        /** Server `attack_audio` (items.yml); -1 when none. */
        val attackAudio: Int = -1,
        /** Rev-667 client string params (opcode 249), e.g. worn-equipment menu options 528.. (server `ItemDef.equipmentMenu`). */
        val rev667StringParams: Map<Int, String> = emptyMap(),
        /** Ledger identity when OSRS gave [upstreamId] to another item later (an import from an older cache); null = `upstream_item:<id>`. */
        val identity: String? = null,
        /** An own item of this server made from [upstreamId]'s model and camera; needs its own [identity], the real OSRS item is not touched. */
        val own: OwnItem? = null,
        /** A costume whose glove goes on where the sleeve ends: colour of the lower forearm 667 draws in between (OSRS has no such strip of arm). */
        val sleeve: Int? = null,
        /** How far the top of the hand of this glove goes up into its cuff: 667 bends the wrist further than OSRS and the cow's hoof came loose. */
        val hoof: Int = 0,
    )

    /**
     * What an own item says and looks like instead of its OSRS source: [name], the backpack [options] before Drop and [colours]
     * (model colour -> new colour, on top of the source's own recolour). [skull] draws the skull on the lid of a Bounty crate that
     * many times as large ([largerSkull]). [lift] = false keeps the mesh without the decal lift: that is for
     * emblems on cloth and pulled the glass of the Super truth serum over its cork. Untradeable, not stackable, no note, no placeholder, not worn.
     */
    class OwnItem(val name: String, val options: List<String>, val colours: Map<Int, Int> = emptyMap(), val lift: Boolean = true, val skull: Double = 1.0) {
        /** The ledger role of the mesh: a changed mesh is never mistaken for the plain import of the same OSRS model. */
        val role = if (skull != 1.0) "model_skull" else if (!lift) "model_unlifted" else "model"

        fun applyTo(def: ModernItemDef) {
            def.name = name
            def.stackable = 0
            def.tradeable = false
            def.geTradeable = false
            def.notedId = -1
            def.members = false
            def.cost = 1
            def.countObj.fill(0)
            def.inventoryOptions.fill(null)
            def.params.clear() // the options and bonuses of the worn bottle
            check(options.size <= 4) { "$name: Drop is the fifth option" }
            options.forEachIndexed { i, option -> def.inventoryOptions[i] = option }
            def.inventoryOptions[4] = "Drop"
            // The bottle can be held in OSRS; here it is only an item in the backpack.
            def.wearPos1 = -1
            def.wearPos2 = -1
            def.wearPos3 = -1
            def.maleModel0 = -1
            def.maleModel1 = -1
            def.maleModel2 = -1
            def.femaleModel0 = -1
            def.femaleModel1 = -1
            def.femaleModel2 = -1
            def.maleHeadModel = -1
            def.maleHeadModel2 = -1
            def.femaleHeadModel = -1
            def.femaleHeadModel2 = -1
            if (colours.isNotEmpty()) {
                val all = def.colorFind.zip(def.colorReplace.toTypedArray()).toMap() + colours
                def.colorFind = all.keys.toIntArray()
                def.colorReplace = all.values.toIntArray()
            }
        }
    }

    /** STORE-ITEMS-2912: colours of the owner's picks (screens/STORE-LAMPEN-2812/kleurtabel.json), only the ones that change. */
    private val STORE_GOLD =
        mapOf(
            16827 to 8783, 16848 to 8804, 16858 to 8814, 22026 to 8862, 22034 to 8870, 22170 to 9006,
            22177 to 9013, 22464 to 9172,
        )

    private val STORE_BLOOD =
        mapOf(
            13537 to 31, 13541 to 32, 16734 to 30, 16827 to 575, 16848 to 596, 16858 to 606,
            21712 to 25, 22026 to 654, 22034 to 662, 22170 to 798, 22177 to 805, 22464 to 964,
        )

    private val STORE_KEY =
        mapOf(
            0 to 948, 5231 to 29, 8128 to 934,
        )

    private val STORE_FORTUNE_KEY =
        mapOf(
            0 to 944, 5231 to 8007, 8128 to 19,
        )

    private fun storeItem(
        source: Int,
        key: String,
        name: String,
        options: List<String>,
        colours: Map<Int, Int> = emptyMap(),
        lift: Boolean = true,
        skull: Double = 1.0,
    ) = Spec(source, identity = "store_item:$key", own = OwnItem(name, options, colours, lift, skull))

    /** The skull and crossbones painted on the lid of a Bounty crate, and the black of its eyes (priority 5; the crate's own black is 0). */
    private const val CRATE_SKULL = 103
    private const val CRATE_EYES_PRIORITY = 5

    /** The skin of a worn mesh, which the client gives the colour of the player's own skin. */
    private const val SKIN = 4550

    /** [Spec.sleeve]: the costume's own bits of skin keep their colour (one shade beside [SKIN]). [Spec.hoof]: the top ring of each hand (labels 27 / 28) goes up. */
    fun costumeMesh(
        mesh: ByteArray,
        sleeve: Boolean,
        hoof: Int,
    ): ByteArray {
        if (!sleeve && hoof == 0) return mesh
        val model = Rev667ModelDecoder.decode(mesh)
        if (sleeve) for (f in 0 until model.faceCount) if (model.faceColour[f].toInt() and 0xFFFF == SKIN) model.faceColour[f] = (SKIN - 1).toShort()
        val labels = model.vertexLabel
        if (hoof > 0 && labels != null) {
            for (label in listOf(27, 28)) {
                val hand = (0 until model.vertexCount).filter { labels[it] == label }
                val top = hand.minOfOrNull { model.vertexY[it] } ?: continue
                hand.filter { model.vertexY[it] <= top + 8 }.forEach { model.vertexY[it] -= hoof }
            }
        }
        return Rev667ModelEncoder.encode(model)
    }

    /** STORE-ITEMS-2912 (owner 29-12): the crate with its skull [times] as large on the lid, so it is still a skull on a 36 x 32 icon. */
    fun largerSkull(
        mesh: ByteArray,
        times: Double,
    ): ByteArray {
        val model = Rev667ModelDecoder.decode(mesh)
        val priority = checkNotNull(model.facePriority) { "a Bounty crate has face priorities" }
        val skull =
            (0 until model.faceCount).filter {
                val colour = model.faceColour[it].toInt() and 0xFFFF
                colour == CRATE_SKULL || colour == 0 && priority[it].toInt() == CRATE_EYES_PRIORITY
            }.toSet()
        fun points(faces: Iterable<Int>) = faces.flatMap { listOf(model.faceA[it], model.faceB[it], model.faceC[it]) }.toSet()
        val moved = points(skull)
        check(skull.isNotEmpty() && points((0 until model.faceCount) - skull).none { it in moved }) { "the skull is not a part of its own" }
        moved.forEach {
            model.vertexX[it] = (model.vertexX[it] * times).roundToInt()
            model.vertexZ[it] = (model.vertexZ[it] * times).roundToInt()
        }
        return Rev667ModelEncoder.encode(model)
    }

    /**
     * Rev-667 client params, evidenced from real 667 item bytes (ItemOpcodeProbe, 2026-09-13):
     * 644 = render animation (Rune sword 1289: 1381), 686 = weapon style interface (sword 5,
     * dagger 2, bow 16), 749/750 = wield requirement skill/level shown client side (Rune sword 0/40,
     * Dragon dagger 0/60, the magic-shortbow-derived Twisted bow 4/50).
     *
     * Lazy (T17): the "pets" batch reads [OsrsPetRoster.SOURCE]; no class initialiser may open a file - plugin code touches this
     * object through the layout holders (LootKeyInterfaceImportTool.TARGETS ...) on every host, and on the VPS the eager table
     * threw ExceptionInInitializerError at every logout.
     */
    val BATCHES: Map<String, List<Spec>> by lazy {
        mapOf(
            // O22 Patchy: existing service's three later cosmetic products, no new region/content.
            // OSRS Wiki Partyhat & specs, Pirate hat & patch, Top hat & monocle; no combat/client params.
            // N72C Lvl-7 Enchant inputs. Names/slots verified in cache 2686; new high ids cannot shift existing worn ranks.
            "n72c-zenyte" to listOf(Spec(19532, noted = true), Spec(19535, noted = true), Spec(19538, noted = true), Spec(19541, noted = true)),
            "patchy-products" to listOf(Spec(12399, noted = true), Spec(12412, noted = true), Spec(12434, noted = true)),
            // DMM2: exact 51-parent order from docs/dmm2-research/preflight-output/bundle-item.txt (cache 2686).
            // Notes/count forms are imported by their parent; existing trinkets retain their local IDs.
            "dmm2-items" to listOf(
                Spec(13307, noted = true), Spec(13317, noted = true), Spec(13318, noted = true), Spec(13319, noted = true),
                Spec(13660, noted = true), Spec(22331, noted = true), Spec(22333, noted = true), Spec(22335, noted = true),
                Spec(26149, noted = true), Spec(28531, noted = true), Spec(28534, noted = true), Spec(28537, noted = true),
                Spec(28540, noted = true), Spec(28543, noted = true), Spec(28545, noted = true), Spec(28547, noted = true),
                Spec(28549, noted = true), Spec(28561, noted = true), Spec(28567, noted = true), Spec(29599, noted = true),
                Spec(29602, noted = true), Spec(29605, noted = true), Spec(29607, noted = true), Spec(29609, noted = true),
                Spec(29611, noted = true), Spec(29613, noted = true), Spec(29615, noted = true), Spec(29617, noted = true),
                Spec(29619, noted = true), Spec(29622, noted = true), Spec(29625, noted = true), Spec(29628, noted = true),
                Spec(33012, noted = true), Spec(33015, noted = true), Spec(33018, noted = true), Spec(33021, noted = true),
                Spec(33023, noted = true), Spec(33025, noted = true), Spec(33027, noted = true), Spec(33029, noted = true),
                Spec(33031, noted = true), Spec(33033, noted = true), Spec(33035, noted = true), Spec(33036, noted = true),
                Spec(33041, noted = true), Spec(33050, noted = true), Spec(33063, noted = true), Spec(33122, noted = true),
                Spec(34422, noted = true), Spec(34425, noted = true), Spec(13658, noted = true),
            ),
            // PROJECT48 DMM-ITEMS (ITEMS.tsv groep A+B, 21-11): nut-items en imbues. Upstream-ids nagekeken tegen de OSRS Wiki.
            "p48-items" to listOf(
                Spec(19564), Spec(22517), Spec(25104), Spec(23946), Spec(24736), Spec(24844), Spec(19707), Spec(13226), Spec(24478),
                Spec(13639), Spec(24482), Spec(25781), Spec(20724), Spec(27641), Spec(25818),
                Spec(13108), Spec(13109), Spec(13110), Spec(13111),
                Spec(11865), Spec(12017), Spec(12018), Spec(12785), Spec(20786), Spec(20787), Spec(20788), Spec(20789), Spec(20790),
            ),
            // OSRS-ONTBREKEND-2012/09 (owner 20-12 'alle slayer helmets in kleur'): the 14 recoloured Slayer helmets and their (i) forms,
            // per colour helmet then (i). Names verified in cache 2686 (RuneLite ItemID): black 19639/19641, green 19643/19645, red
            // 19647/19649, purple 21264/21266, turquoise 21888/21890, hydra 23073/23075, twisted 24370/24444, tztok 25898/25900, vampyric
            // 25904/25906, tzkal 25910/25912, araxyte 29816/29818, hooded 33066/33068, oathplate 33338/33439, radiant 33340/33445.
            "slayer-colours" to listOf(
                19639, 19641, 19643, 19645, 19647, 19649, 21264, 21266, 21888, 21890, 23073, 23075, 24370, 24444,
                25898, 25900, 25904, 25906, 25910, 25912, 29816, 29818, 33066, 33068, 33338, 33439, 33340, 33445,
            ).map { Spec(it) },
            // OSRS-ONTBREKEND-2012/07 + 08 (owner 20-12 'van punt 7 willen we alle boots. van punt 8 willen we alle capes'): boots of
            // stone 23037, brimstone 22951, devout 22954, guardian 21733, granite 21643, aranea 29806; mythical cape 21913, soul cape
            // 25344, music cape 13221 + hood 13223, Saradomin/Zamorak/Guthix max cape + hood 13331-13336, Ardougne max cape 20760 +
            // hood 20764, Mythical max cape 24855 + hood 24857 (RuneLite ItemID, names verified by the preflight).
            "boots-capes" to listOf(
                23037, 22951, 22954, 21733, 21643, 29806, 21913, 25344, 13221, 13223,
                13331, 13332, 13333, 13334, 13335, 13336, 20760, 20764, 24855, 24857,
            ).map { Spec(it) },
            // 21913 above turned out to be the non-wearable Mythical cape (no equip slot; became 25997+6 = 26003, unused): the wearable
            // one is 22114.
            "boots-capes-fix" to listOf(Spec(22114)),
            // OSRS-ONTBREKEND-2012/14a (owner 20-12 'optie 1': the 667 Virtus replaced by OSRS Virtus, dropped by Nex): Virtus mask 26241,
            // robe top 26243, robe bottom 26245 (RuneLite ItemID VIRTUS_MASK / VIRTUS_ROBE_TOP / VIRTUS_ROBE_BOTTOM).
            "virtus" to listOf(Spec(26241), Spec(26243), Spec(26245)),
            // OSRS-ONTBREKEND-2012/13 (20-12): the superior slayer monsters' unique, Eternal gem (gameval SLAYER_ETERNAL_GEM 21270, noted
            // 21271), and what it is cut into, Slayer ring (eternal) (SLAYER_RING_ETERNAL 21268, untradeable, ring slot, no worn model).
            "slayer-superior-items" to listOf(Spec(21270, noted = true), Spec(21268)),
            // OSRS-ONTBREKEND-2012/13: the icon object of the Slayer Rewards unlock 'Bigger and Badder' (dbtable 117 row 6428, column 2).
            "slayer-reward-icons-3" to listOf(Spec(26248)),
            // DONOR-2312-BAZEN-KLEIN: slayerguide_cavekraken, the icon of Krack On (667 has no item of that look).
            "slayer-reward-icons-4" to listOf(Spec(3272)),
            // AUDIT-SLAYER-AFMAKEN (25-12): Warped terrorbird icon of the unlock 'Warped Reality' (dbtable 117 row 6447).
            "slayer-reward-icons-5" to listOf(Spec(28582)),
            // SPELER-20261226-11: the OSRS Slayer guide icons of the monsters that came since: Wyrm, Drake, Hydra, Sulphur lizard, Brutal black dragon,
            // spiritual ranger and warrior (icon ids of cache 2762 dbtable 213).
            "slayer-guide-icons" to listOf(23040, 23041, 23042, 23043, 21391, 11845, 11846).map { Spec(it) },
            // AUDIT-KLEIN-2312 (owner 23-12): Coal bag 12019 / open 24480, Gem bag 12020 / open 24481 and Bonecrusher 13116 (OSRS Wiki ids). The 667
            // items 18337-18339 stay removed with Dungeoneering (owner 11-10).
            "mining-bags" to listOf(Spec(12019), Spec(24480), Spec(12020), Spec(24481), Spec(13116)),
            // WENS-POTION-BARREL-2412 (owner 26-12): Chugging barrel, disassembled 30002 (tradeable, noted) and assembled 30000 (OSRS Wiki ids).
            "chugging-barrel" to listOf(Spec(30002, noted = true), Spec(30000)),
            // Rooftop agility (DONOR-2312-667-EN-SYSTEMEN): Mark of grace 11849, the graceful outfit 11850-11860 and the Amylase pack 12641 of
            // Grace in the Rogues' Den (OSRS Wiki "Grace's Graceful Clothing"; untradeable, no noted forms).
            "graceful" to listOf(11849, 11850, 11852, 11854, 11856, 11858, 11860, 12641).map { Spec(it) },
            // Champions' Challenge (DONOR-2312-667-EN-SYSTEMEN): Champion's cape 21439 and Champion's lamp 22320 (OSRS Wiki; untradeable).
            "champions" to listOf(21439, 22320).map { Spec(it) },
            // Tempoross (OSRS Wiki "Reward pool"): harpoonfish 25564-25566 (never leave the cove), the reward casket, Tome of water (empty and
            // full), Soaked page, Tackle box, Fish barrel (closed and open), Spirit flakes, Big harpoonfish and the Dragon harpoon.
            "tempoross" to listOf(25564, 25565, 25566, 25590, 25576, 25574, 25578, 25580, 25582, 25584, 25588, 25559, 21028).map { Spec(it) },
            // Spirit angler headband, top, waders and boots (25592 / 25594 / 25596 / 25598): Gita Prymes in the Ruins of Unkah makes them.
            "tempoross-outfit" to listOf(25592, 25594, 25596, 25598).map { Spec(it) },
            // OSRS-ONTBREKEND-2012/03+04+05 (owner 20-12): Eye of Ayak 31113 + uncharged 31115, Holy sanguinesti staff 25731 + uncharged
            // 25733 (punt 3); Dinh's blazing bulwark 28682, Ghommal's avernic defender 5 27550 / 6 27552, Green/Blue/Red/Black d'hide shield
            // 22275-22284 (punt 4); Justiciar faceguard/chestguard/legguards 22326-22328, Xerician hat/top/robe 13385-13389 (punt 5).
            // Ids: RuneLite ItemID (gameval for Eye of Ayak).
            "punt-030405" to listOf(
                31113, 31115, 25731, 25733, 28682, 27550, 27552, 22275, 22278, 22281, 22284, 22326, 22327, 22328, 13385, 13387, 13389,
            ).map { Spec(it) },
            // OSRS-ONTBREKEND-2012/01 (owner 20-12 'van punt 1 melee wapens willen we ze allemaal behalve ...'): the melee weapons, ids =
            // RuneLite ItemID / cache 2686 names. 667 classes per OSRS Wiki combat style: 2h Sword = godsword set 7 (render 1579, audio
            // 3846, SBS stands like a godsword), Stab Sword = sword set 5 (render 1381, audio 2500, as Belle's folly), Slash Sword = the
            // scimitar/longsword set 6 (render 1582, audio 2500), Scythe = the 667 Scythe 1419 set 22 (render 1271), Spear = set 14
            // (render 28, as Vesta's spear; the hastas are one-handed), Polearm = halberd set 15 (render 28), Axe = battleaxe set 2
            // (Soulreaper is two-handed: render 1580 of Dharok's greataxe), Blunt / Bludgeon = hammer set 10 (Bludgeon render 27 of the
            // Granite maul). Requirements = upstream 434-437; where upstream has none the Wiki's.
            "punt-01-melee" to meleeBatch(),
            // OSRS-ONTBREKEND-2012/11 (owner 20-12 'van punt 11 willen we alles'): the ornamented OSRS items, their ornament kits (OSRS Wiki:
            // "<kit> on <base>", Dismantle returns both) and the Mystic (dusk) robes (Brimstone chest). Client params and server weapon
            // type / attack audio copy the local base item (ItemParamProbeTool on the server cache 20-12 + items.yml); ids = cache 2686 names.
            "punt-11-ornament" to ornamentBatch(),
            // PROJECT48 SIGILS S-K1 (SIGILS.tsv): alle 65 sigils, volgorde = tabel, per sigil attuned dan unattuned (21-11).
            "p48-sigils" to listOf(
                Spec(25993), Spec(25994), Spec(26011), Spec(26012), Spec(26017), Spec(26018), Spec(26056), Spec(26057),
                Spec(26053), Spec(26054), Spec(25990), Spec(25991), Spec(28489), Spec(28490), Spec(28477), Spec(28478),
                Spec(28498), Spec(28499), Spec(26038), Spec(26039), Spec(28483), Spec(28484), Spec(26047), Spec(26048),
                Spec(28495), Spec(28496), Spec(26101), Spec(26102), Spec(26002), Spec(26003), Spec(26044), Spec(26045),
                Spec(25999), Spec(26000), Spec(26050), Spec(26051), Spec(29678), Spec(29679), Spec(26008), Spec(26009),
                Spec(26098), Spec(26099), Spec(28519), Spec(28520), Spec(26005), Spec(26006), Spec(28513), Spec(28514),
                Spec(26122), Spec(26123), Spec(26080), Spec(26081), Spec(29669), Spec(29670), Spec(29651), Spec(29652),
                Spec(29663), Spec(29664), Spec(29675), Spec(29676), Spec(28486), Spec(28487), Spec(28501), Spec(28502),
                Spec(28504), Spec(28505), Spec(28507), Spec(28508), Spec(29672), Spec(29673), Spec(26131), Spec(26132),
                Spec(29648), Spec(29649), Spec(26128), Spec(26129), Spec(28522), Spec(28523), Spec(29654), Spec(29655),
                Spec(29657), Spec(29658), Spec(29660), Spec(29661), Spec(26020), Spec(26021), Spec(26065), Spec(26066),
                Spec(26143), Spec(26144), Spec(29666), Spec(29667), Spec(26059), Spec(26060), Spec(26113), Spec(26114),
                Spec(28516), Spec(28517), Spec(28510), Spec(28511), Spec(25996), Spec(25997), Spec(26077), Spec(26078),
                Spec(26062), Spec(26063), Spec(26071), Spec(26072), Spec(26116), Spec(26117), Spec(26125), Spec(26126),
                Spec(26134), Spec(26135), Spec(26140), Spec(26141), Spec(28528), Spec(28529), Spec(28492), Spec(28493),
                Spec(28480), Spec(28481), Spec(26095), Spec(26096), Spec(26107), Spec(26108), Spec(26110), Spec(26111),
                Spec(26146), Spec(26147),
            ),
            // SIGIL-FERAL-FIGHTER (eigenaar 04-12, video B0aty DMM 2:58: startkeuze): Sigil of the Feral Fighter attuned + unattuned
            // (gameval ItemID.SIGIL_OF_THE_FERAL_FIGHTER_ATTUNED 26074 / _UNATTUNED 26075), zelfde volgorde als p48-sigils.
            "p48-sigil-feral" to listOf(Spec(26074), Spec(26075)),
            // PROJECT48 DMM-ITEMS groep C (magic damage / ranged strength); ids die niet in cache 2686 staan worden WACHT.
            "p48-items-c" to listOf(
                Spec(30759), Spec(30634), Spec(30064), Spec(30066), Spec(30073), Spec(30076), Spec(30079), Spec(30082),
            ),
            // PROJECT48 DMM-ITEMS C3: Soiled page (charges the Tome of earth), OSRS id 30068 (ItemID.SOILED_PAGE).
            "p48-items-d" to listOf(Spec(30068)),
            // SPELER-20261205-19 / BOSSES-BARROWS-GWD/24: Barrows teleport tablet, OSRS 19629 (gameval TELETAB_BARROWS; cache 2686: stackable,
            // GE, Break/Drop, inventory model 31539). Local 19629 is Powder, so the tool allocates a new local id.
            "p48-barrows-tab" to listOf(Spec(19629)),
            // SPELER-20261205-19/09: the Ancient (gameval TABLET_ANNAKARL..TABLET_SENNTISTEN 12775-12782) and Lunar (LUNAR_TABLET_*_TELEPORT
            // 24949-24963, odd ids) teleport tablets; their Break lands where the spell of the same name does (TeleportSpell).
            "p48-spell-tabs" to (12775..12782).map { Spec(it) } + (24949..24963 step 2).map { Spec(it) },
            // SPELER-20261205-19/10: the Arceuus teleport tablets whose landing area exists on this map (gameval TELETAB_DRAYNOR_MANOR 19615,
            // TELETAB_MIND_ALTAR 19617, TELETAB_SALVE 19619, TELETAB_FENK 19621, TELETAB_WESTARDY 19623, TELETAB_HARMONY 19625,
            // TELETAB_CEMETERY 19627). Not: Arceuus library 19613 / Battlefront 22949 (Kourend) and Volcanic mine 21541 (Fossil Island)
            // - no such map here; Ape atoll 19631 (dungeon landing + Monkey Madness, open).
            "p48-arceuus-tabs" to (19615..19627 step 2).map { Spec(it) },
            // DMM-ITEMS Soulflame horn Entice: hidden hand-object of seqs 12158/12159 (gameval ItemID.SOULFLAME_HORN_SPECIAL_DUMMY 30762),
            // imported before OsrsFxImportTool p48-soulflame so the sequences keep it (cache2762).
            "p48-soulflame-dummy" to listOf(Spec(30762)),
            // p48-gptb-rest: wiki rev15403804 + cache2762. Ancient fabric and base cape already imported by N415.
            "p48-ancient-deadman" to listOf(Spec(34607, rev667Params = mapOf(749 to 6, 750 to 75))),
            // Fractured Archive rewards, cache2762; acquisition awaits the owner. Notes/count models follow parents.
            "p48-archive-weapons" to listOf(
                Spec(34725, rev667Params = mapOf(686 to 1, 687 to 1, 749 to 6, 750 to 85), weaponType = 1,
                    rev667StringParams = mapOf(528 to "Check")),
                Spec(34727, noted = true, rev667Params = mapOf(686 to 1, 749 to 6, 750 to 85), weaponType = 1),
                Spec(ASCENSION_HAND_ITEM), // Hidden hand-object of crossbow firing sequences15113..15116 (cache op7=34714+512).
                Spec(34681, noted = true, rev667Params = mapOf(686 to 17, 749 to 4, 750 to 80), weaponType = 17),
                Spec(34684), Spec(34690), Spec(34696), Spec(34702), Spec(34708), Spec(34669),
            ),
            // N415: OSRS Wiki + cache 2686 MA2 remains/symbol. Local ids come from the importer, never the upstream ids.
            // Ancient fabric/capes are absent in 2686 and intentionally require an isolated newer-source batch.
            "mage-arena" to listOf(Spec(21797), Spec(21798), Spec(21799), Spec(21800)),
            // N415: names/models/options verified read-only in OpenRS2 2762 (build242, 2026-11-11).
            // Explicit isolated RSPS_OSRS_SOURCE_CACHE override is required: 2686 predates these items.
            // No Pete Kayer, Deadman-event cosmetic or unverified darker variant is imported.
            "mage-arena-ancient" to listOf(
                Spec(34625), Spec(34627), Spec(34629),
                Spec(34633, rev667Params = mapOf(749 to 6, 750 to 75)),
                Spec(34635), Spec(34637, rev667Params = mapOf(749 to 6, 750 to 75)), Spec(34641),
            ),
            "pilot" to
                listOf(
                    Spec(12002, noted = true, rev667Params = mapOf(749 to 6, 750 to 70)), // Occult necklace
                    Spec(19720, rev667Params = mapOf(749 to 6, 750 to 70)), // Occult necklace (or)
                    Spec(20065, noted = true), // Occult ornament kit
                    Spec(22477, noted = true), // Avernic defender hilt
                    Spec(22322), // Avernic defender (two requirements: server-side only, like Dragon defender 20072)
                    Spec(22441), // Avernic defender (broken)
                    // Belle's folly: one-handed stab sword (Accurate/Lunge/Slash/Block = 667 sword style set 5).
                    // OSRS uses Ghrazi rapier animations, which do not exist in 667 -> Rune sword render anim
                    // 1381 and sword attack audio 2500 (ADAPTED_TO_667_SWORD_CLASS, recorded in the matrix).
                    Spec(31248, noted = true, rev667Params = mapOf(644 to 1381, 686 to 5, 749 to 0, 750 to 65), weaponType = 5, attackAudio = 2500),
                    Spec(31245, noted = true), // Belle's folly (tarnished)
                ),
            // Batch 2: zenyte jewellery, ornaments, Rancour, Ferocious gloves, Zaryte vambraces, Masori.
            // Client requirement params only where the item has exactly one wield requirement.
            "equipment2" to
                listOf(
                    Spec(19547, noted = true, rev667Params = mapOf(749 to 3, 750 to 75)), // Necklace of anguish
                    Spec(22246, noted = true), // Anguish ornament kit
                    Spec(22249, rev667Params = mapOf(749 to 3, 750 to 75)), // Necklace of anguish (or)
                    Spec(19553, noted = true, rev667Params = mapOf(749 to 3, 750 to 75)), // Amulet of torture
                    Spec(20062, noted = true), // Torture ornament kit
                    Spec(20366, rev667Params = mapOf(749 to 3, 750 to 75)), // Amulet of torture (or)
                    Spec(19544, noted = true, rev667Params = mapOf(749 to 3, 750 to 75)), // Tormented bracelet
                    Spec(23348, noted = true), // Tormented ornament kit
                    Spec(23444, rev667Params = mapOf(749 to 3, 750 to 75)), // Tormented bracelet (or)
                    Spec(29801, noted = true, rev667Params = mapOf(749 to 3, 750 to 90)), // Amulet of rancour
                    Spec(29804), // Amulet of rancour (s)
                    Spec(33534, noted = true), // Etched araxyte fang
                    Spec(22981), // Ferocious gloves
                    Spec(22983, noted = true), // Hydra leather
                    Spec(26235, noted = true), // Zaryte vambraces
                    Spec(19529, noted = true), // Zenyte shard
                    Spec(19496, noted = true), // Uncut zenyte
                    Spec(19493, noted = true), // Zenyte
                    Spec(27226, noted = true), // Masori mask
                    Spec(27229, noted = true), // Masori body
                    Spec(27232, noted = true), // Masori chaps
                    Spec(27235, noted = true), // Masori mask (f)
                    Spec(27238, noted = true), // Masori body (f)
                    Spec(27241, noted = true), // Masori chaps (f)
                    Spec(27269, noted = true), // Armadylean plate
                ),
            // Batch 3: Infernal cape, Mage Arena II imbued god capes, Wilderness rings and their (i), Ring of suffering.
            // Canonical ids only (no Deadman/LMS copies carrying params 59/403).
            // N247 (owner 2026-10-23/24: "bij death raken de items niet broken zoals void"): the OSRS "(broken)" forms of the PvP
            // breakable untradeables (OSRS Wiki "(broken)" table) - before, a broken Void piece kept its own icon and name.
            "broken" to
                listOf(
                    Spec(20445), // Fire cape (broken)
                    Spec(20447), // Fire max cape (broken)
                    Spec(20449), Spec(20451), Spec(20453), Spec(20455), // Bronze / Iron / Steel / Black defender (broken)
                    Spec(20457), Spec(20459), Spec(20461), Spec(20463), // Mithril / Adamant / Rune / Dragon defender (broken)
                    Spec(20465), Spec(20467), // Void knight top (broken), Elite void top (broken)
                    Spec(20469), Spec(20471), // Void knight robe (broken), Elite void robe (broken)
                    Spec(20475), // Void knight gloves (broken)
                    Spec(20477), Spec(20479), Spec(20481), // Void mage / ranger / melee helm (broken)
                    Spec(20513), // Fighter torso (broken)
                    Spec(21289), // Infernal max cape (broken)
                    Spec(28826), Spec(28828), // Dizana's quiver (broken), Blessed Dizana's quiver (broken)
                ),
            "capesrings" to
                listOf(
                    Spec(21295), // Infernal cape
                    Spec(21287), // Infernal cape (broken)
                    Spec(24224), // Infernal cape (l)
                    Spec(21791, rev667Params = mapOf(749 to 6, 750 to 75)), // Imbued saradomin cape
                    Spec(21793, rev667Params = mapOf(749 to 6, 750 to 75)), // Imbued guthix cape
                    Spec(21795, rev667Params = mapOf(749 to 6, 750 to 75)), // Imbued zamorak cape
                    Spec(24236), // Imbued saradomin cape (broken)
                    Spec(24240), // Imbued guthix cape (broken)
                    Spec(24244), // Imbued zamorak cape (broken)
                    Spec(12601, noted = true), // Ring of the gods
                    Spec(12603, noted = true), // Tyrannical ring
                    Spec(12605, noted = true), // Treasonous ring
                    Spec(13202), // Ring of the gods (i)
                    Spec(12691), // Tyrannical ring (i)
                    Spec(12692), // Treasonous ring (i)
                    Spec(19550, noted = true, rev667Params = mapOf(749 to 3, 750 to 75)), // Ring of suffering
                    Spec(19710, rev667Params = mapOf(749 to 3, 750 to 75)), // Ring of suffering (i)
                    // Worn "Check" / "Recoil settings" (OSRS Wiki infobox worn options, owner decision (h) 2026-09-14).
                    Spec(20655, rev667Params = mapOf(749 to 3, 750 to 75), rev667StringParams = mapOf(528 to "Check", 529 to "Recoil settings")), // Ring of suffering (r)
                    Spec(20657, rev667Params = mapOf(749 to 3, 750 to 75), rev667StringParams = mapOf(528 to "Check", 529 to "Recoil settings")), // Ring of suffering (ri)
                ),
            // Lightbearer: no stats or requirements (item page); special energy regeneration lives in SpecialEnergyRegen.
            "lightbearer" to
                listOf(
                    Spec(25975, noted = true), // Lightbearer
                ),
            // Crossbows and dragon bolts. Client params follow the 667 Rune crossbow 9185 (644 render anim 175, 686 crossbow
            // style set 17, 749/750 requirement) and 667 bolts (23/749/750 requirement); OSRS param 23 carries the same
            // requirement level upstream. Weapon type 17 and attack audio 2700 as on the Rune crossbow (ADAPTED_TO_667).
            "crossbows" to
                listOf(
                    Spec(11785, noted = true, rev667Params = crossbowParams(70), weaponType = 17, attackAudio = 2700), // Armadyl crossbow
                    Spec(26374, noted = true, rev667Params = crossbowParams(80), weaponType = 17, attackAudio = 2700), // Zaryte crossbow
                    Spec(21902, noted = true, rev667Params = crossbowParams(64), weaponType = 17, attackAudio = 2700), // Dragon crossbow
                    Spec(21921, noted = true), // Dragon crossbow (u)
                    Spec(21918, noted = true), // Dragon limbs
                    Spec(21952, noted = true), // Magic stock
                    Spec(26372, noted = true), // Nihil horn
                    Spec(26231), // Nihil shard
                    Spec(21905, rev667Params = boltParams(64)), // Dragon bolts
                    Spec(21930), // Dragon bolts (unf)
                ) +
                    (21955..21973 step 2).map { Spec(it, rev667Params = boltParams(64)) } + // gem-tipped dragon bolts
                    (21932..21950 step 2).map { Spec(it, rev667Params = boltParams(64)) }, // dragon bolts (e)
            // Heavy ballista and its javelins. The ballista follows the 667 Hand cannon 15241, the only 667 two-handed
            // crossbow-class weapon with a special (644 render anim 1603, 686 style set 17, 687 special bar, 23/749/750
            // requirement); weapon type 17 and attack audio 2700 as the imported crossbows (ADAPTED_TO_667). The OSRS
            // javelins reuse the upstream ids of the 667 thrown javelins but are imported as separate ammo items; their
            // upstream param 23 is not a wield requirement (Dragon javelin 23 = 60, wiki: none), so no client params.
            // Incomplete/unstrung heavy ballista (19598/19607, OSRS Wiki 2026-09-16 fetch) are the two intermediate
            // steps of the real 3-step assembly (limbs+frame -> incomplete -> +spring -> unstrung -> +tail -> heavy
            // ballista, 30/30/600 XP at 72 Fletching); the original single 4-item CombinationData entry was wrong.
            "ballista" to
                listOf(
                    Spec(19481, noted = true, rev667Params = mapOf(644 to 1603, 686 to 17, 687 to 1, 23 to 75, 749 to 4, 750 to 75), weaponType = 17, attackAudio = 2700),
                    Spec(19589, noted = true), // Heavy frame
                    Spec(19592, noted = true), // Ballista limbs
                    Spec(19601, noted = true), // Ballista spring
                    Spec(19610, noted = true), // Monkey tail
                    Spec(19598, noted = true), // Incomplete heavy ballista
                    Spec(19607, noted = true), // Unstrung heavy ballista
                    Spec(19584), // Javelin shaft
                ) +
                    (19570..19582 step 2).map { Spec(it) } + Spec(21352) + // javelin tips bronze..dragon, amethyst
                    (825..830).flatMap { tier -> listOf(tier, tier + 6, tier + 4817, tier + 4823) }.map { Spec(it) } + // bronze..rune (p)(p+)(p++)
                    listOf(21318, 21320, 21322, 21324, 19484, 19486, 19488, 19490).map { Spec(it) }, // amethyst, dragon
            // Toxic blowpipe. Client params follow the 667 Rune dart 811 (686 thrown style set 18, 23/749/750 requirement,
            // no render anim param) plus 687 = 1 for the special bar (Hand cannon). Weapon type 18 as the 667 darts.
            // The empty blowpipe has no Wield option upstream and gets no client params.
            "blowpipe" to
                listOf(
                    Spec(12926, rev667Params = mapOf(686 to 18, 687 to 1, 23 to 75, 749 to 4, 750 to 75), weaponType = 18), // Toxic blowpipe
                    Spec(12924, noted = true), // Toxic blowpipe (empty)
                    Spec(12922, noted = true), // Tanzanite fang
                    Spec(12934), // Zulrah's scales
                    Spec(25849, rev667Params = mapOf(686 to 18, 23 to 50, 749 to 4, 750 to 50), weaponType = 18), // Amethyst dart
                ),
            // Dragon hunter weapons, each following a 667 weapon of the same class (ItemOpcodeProbe 2026-09-14):
            // crossbow = Rune crossbow 9185 (644 175, 686 17), lance = Zamorakian spear 11716 (644 1581, 686 14; Lunge/
            // Swipe/Pound/Block as the wiki), warhammer = Rune warhammer 1347 (644 1430, 686 10, audio 2504; Pound/Pummel/
            // Block as the wiki) plus 687 special bar. Lance requirement 78 Attack: wiki item page ("now requires level 78
            // Attack"), the cache's 75 is SOURCE_CONFLICT (item page wins; items.yml corrected after generation).
            "dragonhunter" to
                listOf(
                    Spec(21012, noted = true, rev667Params = mapOf(644 to 175, 686 to 17, 23 to 70, 749 to 4, 750 to 70), weaponType = 17, attackAudio = 2700), // Dragon hunter crossbow
                    Spec(22978, noted = true, rev667Params = mapOf(644 to 1581, 686 to 14, 749 to 0, 750 to 78), weaponType = 14), // Dragon hunter lance
                    Spec(13576, noted = true, rev667Params = mapOf(644 to 1430, 686 to 10, 687 to 1, 749 to 2, 750 to 60), weaponType = 10, attackAudio = 2504), // Dragon warhammer
                ),
            // Hunters' sunlight crossbow and its antler bolts. Client params follow the 667 Hunters' crossbow 10156 (644 175,
            // 686 17, 23/749/750 requirement; weapon type 17, attack audio 2700). The client shows the 66 Ranged requirement;
            // the wiki's second requirement (50 Hunter) is server-side only in items.yml. The bolts' upstream param 23 = 50 is
            // not a wield requirement (wiki: 66 Ranged "effectively", through the crossbow), so they carry no client params.
            "sunlight" to
                listOf(
                    Spec(28869, noted = true, rev667Params = mapOf(644 to 175, 686 to 17, 23 to 66, 749 to 4, 750 to 66), weaponType = 17, attackAudio = 2700), // Hunters' sunlight crossbow
                    Spec(28872), // Sunlight antler bolts
                    Spec(28878), // Moonlight antler bolts
                    Spec(28884, noted = true), // Sunlight antler
                    Spec(28887, noted = true), // Moonlight antler
                ),
            // Ava's assembler with its broken and locked variants and Vorkath's head. Client requirement 70 Ranged only:
            // the raw wiki page states no Defence requirement, so the cache's second requirement (Defence 35) is not
            // shown or enforced (the Heavy ballista Defence 33 case).
            "assembler" to
                listOf(
                    Spec(22109, rev667Params = mapOf(749 to 4, 750 to 70)), // Ava's assembler
                    Spec(21914), // Ava's assembler (broken)
                    Spec(24222, rev667Params = mapOf(749 to 4, 750 to 70)), // Ava's assembler (l)
                    Spec(21907), // Vorkath's head
                ),
            // Dizana's quiver, all six upstream variants (uncharged, charged, blessed, each with its Trouver-locked (l)).
            // Single requirement 75 Ranged (434/436) -> client 749/750 as on the Ava's assembler.
            // Worn menu (667 param 528.. = worn option 1.., evidence: 667 Ring of wealth 2572 PARAM_528=Rub = EQUIP_MENU[0]):
            // the charged quivers carry OSRS worn op 451 "Check" in build 240 -> 528; "Fill" is the wiki's Worn Equipment
            // option for the second ammunition slot, absent from the cache params (client-side in OSRS) -> ADAPTED_TO_667.
            "quiver" to
                listOf(28947, 28949, 28951, 28953, 28955, 28957).map {
                    val worn = if (it == 28951 || it == 28953) mapOf(528 to "Check", 529 to "Fill") else mapOf(528 to "Fill")
                    Spec(it, rev667Params = mapOf(749 to 4, 750 to 75), rev667StringParams = worn)
                } +
                    Spec(28924), // Sunfire splinters (wiki: one quiver charge per splinter)
            // Osmumten's fang: one-handed stab weapon whose wiki styles (Stab/Lunge/Slash/Block) are the 667 sword style set
            // 5, so it follows the Rune sword 1289 like Belle's folly (644 1381, audio 2500) plus 687 for Eviscerate.
            "fang" to
                listOf(
                    Spec(26219, noted = true, rev667Params = mapOf(644 to 1381, 686 to 5, 687 to 1, 749 to 0, 750 to 82), weaponType = 5, attackAudio = 2500),
                ),
            // N462 ToA items (GPT-A N462-notities\toa\20-item-manifest.tsv; names/ops/note ids from cache 2686). Weapons:
            //  - Keris partisans: OSRS params 434/436 = Attack 80 on the jewelled ones, none on the plain partisan. OSRS "Partisan" styles are
            //    Stab/Lunge/Pound/Block; the nearest 667 set is the Keris/sword set 5 (Stab/Lunge/Slash/Block) - ONZEKER (Pound = crush),
            //    noted in N462 for the item audit; no special attack (no 687).
            //  - Tumeken's shadow: powered staff class (staffParams), OSRS 434/436 = Magic 85; worn Check comes from upstream param 451.
            //  - Osmumten's fang (or): the fang's own client params (Eviscerate 687) with OSRS 436 = Attack 82.
            "toa-items" to
                listOf(
                    Spec(25979, rev667Params = mapOf(686 to 28), weaponType = 28), // Keris partisan - N631: Partisan style set 28 (PartisanStyleSetTool)
                    Spec(25981, rev667Params = mapOf(686 to 28, 749 to 0, 750 to 80), weaponType = 28), // Keris partisan of breaching
                    Spec(27287, rev667Params = mapOf(686 to 28, 749 to 0, 750 to 80), weaponType = 28), // Keris partisan of corruption
                    Spec(27291, rev667Params = mapOf(686 to 28, 749 to 0, 750 to 80), weaponType = 28), // Keris partisan of the sun
                    Spec(30891, rev667Params = mapOf(686 to 28, 749 to 0, 750 to 80), weaponType = 28), // Keris partisan of amascut
                    Spec(27283), Spec(27285), Spec(27289), Spec(30893), // Breach of the Scarab, Eye of the Corruptor, Jewel of the Sun, Jewel of Amascut
                    Spec(27275, rev667Params = staffParams(85), weaponType = 1), // Tumeken's shadow
                    Spec(27277, noted = true, rev667Params = staffParams(85), weaponType = 1), // Tumeken's shadow (uncharged)
                    Spec(27246, rev667Params = mapOf(644 to 1381, 686 to 5, 687 to 1, 749 to 0, 750 to 82), weaponType = 5, attackAudio = 2500), // Osmumten's fang (or)
                    Spec(27248), // Cursed phalanx
                    Spec(27355, noted = true), // Masori armour set (f)
                    Spec(27377), Spec(27378), Spec(27379), Spec(27380), Spec(27381), // pet remnants
                    Spec(27257), Spec(27259), Spec(27261), Spec(27263), Spec(27265), // Icthlarin's shroud tiers 1-5
                    Spec(27370), // Mask of Rebirth
                    // raid supplies + raid-only items
                    Spec(27314), // Supplies (bag)
                    Spec(27315, noted = true), Spec(27317, noted = true), Spec(27319, noted = true), Spec(27321, noted = true), // Nectar (4)-(1)
                    Spec(27323, noted = true), Spec(27325, noted = true), // Silk dressing (2)/(1)
                    Spec(27327, noted = true), Spec(27329, noted = true), Spec(27331, noted = true), Spec(27333, noted = true), // Tears of Elidinis
                    Spec(27335, noted = true), Spec(27337, noted = true), // Blessed crystal scarab
                    Spec(27339, noted = true), Spec(27341, noted = true), // Liquid adrenaline
                    Spec(27343, noted = true), Spec(27345, noted = true), // Smelling salts
                    Spec(27347, noted = true), Spec(27349, noted = true), // Ambrosia
                    Spec(27351), // Honey locust
                    Spec(27293), Spec(27295), Spec(27296), Spec(27297), // Cache of runes, Water container, Mirror, Neutralising potion
                    Spec(27214), Spec(27216, noted = true), Spec(27219), Spec(27221), Spec(27223), Spec(27225), // dung, fossilised dung, Fang, Big banana, Eldritch ashes, Grain
                    Spec(27368), Spec(27369), // Dawn scarab egg, Ancient key
                    Spec(27300), Spec(27302), Spec(27304), Spec(27306), Spec(27308), Spec(27310), Spec(27312), // ToA books
                ),
            // CoX (owner 2026-11-15 14:3x; dossier COX.txt 'ITEMS BIJ ONS'): every raid item without weapon params (RuneLite gameval ItemID
            // RAIDS_*): wood 20799, vials 20800/20801, fishing bait 20853, fish + bats raw/cooked/burnt 20854-20883, tightrope keystone 20884,
            // cavern grubs 20885, the six raid books 20886/20888/20890/20893/20895/20897 + dark journal 20899, Vespula herb 20892, herbs/seeds
            // 20901-20912, the seven potion families x weak/normal/strong x 4-1 doses 20913-20996, dark relic 21027, mallignum root plank
            // 21036, storage-unit kits 21037-21042, ancient tablet 21046, torn prayer scroll 21047, Xeric's talisman (inert 13392 / 13393).
            // Raid items are untradeable in OSRS: no noted variants. Elder maul / Dinh's bulwark (weapon params + special) come separately.
            "cox-items" to
                (listOf(20799, 20800, 20801) + (20853..20885) + listOf(20886, 20888, 20890, 20892, 20893, 20895, 20897, 20899) + (20901..20996) +
                    listOf(21027, 21036) + (21037..21042) + listOf(21046, 21047, 13392, 13393)).map { Spec(it) },
            // CoX chest commons that the revision-667 cache has under other ids (OSRS 13391 = 667 Brass hand, 13573 = 667 Bowl of honey):
            // Lizardman fang 13391, Saltpetre 13421 (noted on the Wiki table), Dynamite 13573 (noted).
            "cox-commons" to listOf(Spec(13391), Spec(13421, noted = true), Spec(13573, noted = true)),
            // COX-TESTGATEN/18 (owner 07-12 'importeren + uitreiken zoals OSRS'): the 6 CoX collection-log slots that had no local id
            // (cache2686 enum 2139): Metamorphic dust 22386 (Wiki: Ancient chest, Challenge Mode, 1/400) and the Xerician capes from
            // Captain Rimor after 100/500/1000/1500/2000 Challenge Mode completions (Wiki Xeric's guard..champion). All untradeable: no notes.
            "cox-log" to listOf(Spec(22386), Spec(22388), Spec(22390), Spec(22392), Spec(22394), Spec(22396)),
            // N276/03: the 17 Castle Wars collection-log slots (cache2686 enum 2147) that had no local id; all sold by Lanthus (OSRS Wiki
            // Lanthus store table): reward banners 11891/11892, plateskirts 11893-11895, magic hat/top/legs 11898/11896/11897, ranged
            // top/legs/quiver 11899-11901, boots 25163/25167/25171 and full helms 25165/25169/25174. All untradeable: no notes.
            "castlewars-log" to listOf(
                Spec(11891), Spec(11892), Spec(11893), Spec(11894), Spec(11895), Spec(11896), Spec(11897), Spec(11898), Spec(11899),
                Spec(11900), Spec(11901), Spec(25163), Spec(25165), Spec(25167), Spec(25169), Spec(25171), Spec(25174),
            ),
            // CoX antipoisons (Wiki Antipoison (-) / Antipoison potion / Antipoison (+)): RAIDS_VIAL_ANTIPOISON_WEAK/-/STRONG_1-4, untradeable.
            "cox-antipoison" to (25754..25765).map { Spec(it) },
            // CoX weapons (Wiki Elder maul / Dinh's bulwark; tradeable, noted). Two wield requirements = 749/750 + 751/752 (667 Granite maul 4153:
            // 0/50 + 2/50, style set 686 10, special bar 687 1). Elder maul: 'Blunt' styles = the 667 hammer set 10, Attack + Strength 75.
            // Dinh's bulwark: Attack + Defence 75; OSRS styles 'Bulwark' (Pummel / Block) have no 667 set - set 10 until the client set exists
            // (dossier COX.txt, OPEN). Their stances come from BAS 2530 / 2531 (RenderAnimations, cox_raid.plugin.kts), not param 644.
            "cox-weapons" to listOf(
                Spec(21003, noted = true, rev667Params = mapOf(686 to 10, 687 to 1, 749 to 0, 750 to 75, 751 to 2, 752 to 75), weaponType = 10, attackAudio = 2504),
                Spec(21015, noted = true, rev667Params = mapOf(686 to 10, 687 to 1, 749 to 0, 750 to 75, 751 to 1, 752 to 75), weaponType = 10, attackAudio = 2504),
            ),
            // N462 Beneath Cursed Sands (short quest) reward: Circlet of water (uncharged) 26967 and charged 26969 (OSRS Wiki Circlet of water;
            // GPT-A 60-quest.tsv). The Keris partisan comes from toa-items.
            "bcs-items" to listOf(Spec(26967), Spec(26969)),
            // N462 Icthlarin's hood (tier 5), OSRS 27267: "the chest across from the Grouping Obelisk" after 2,000 Normal/Expert raids (Wiki).
            "toa-hood" to listOf(Spec(27267)),
            // N462 07-11 (ChatGPT-B Crondis): Gricoller's can 13353 waters the palm too (OSRS Wiki Palm of Resourcefulness).
            "toa-gricoller" to listOf(Spec(13353)),
            // LAVA-DRAAK-DROPS 24-11: the two 'Always' drops of the Lava dragon (OSRS Wiki Lava dragon): Lava dragon bones 11943 and
            // Lava scale 11992, both tradeable with notes (Wiki). Bury XP 85 = BoneData.
            "lava-dragon" to listOf(Spec(11943, noted = true), Spec(11992, noted = true)),
            // N462 ToA chest commons not imported yet (wiki Chest (Tombs of Amascut): Lily of the Sands 1-46 noted, Blood essence 1-6).
            "toa-commons" to listOf(Spec(27272, noted = true), Spec(26390, noted = true), Spec(26392)), // Lily of the Sands, Blood essence (inactive + active)
            // Voidwaker and its three pieces. The wiki's "slash sword" styles are the 667 scimitar style set 6: Rune scimitar
            // 1333 (644 1582, 686 6, audio 2500) plus 687 for Disrupt; 75 Attack.
            "voidwaker" to
                listOf(
                    Spec(27690, noted = true, rev667Params = mapOf(644 to 1582, 686 to 6, 687 to 1, 749 to 0, 750 to 75), weaponType = 6, attackAudio = 2500), // Voidwaker
                    Spec(27681, noted = true), // Voidwaker hilt
                    Spec(27684, noted = true), // Voidwaker blade
                    Spec(27687, noted = true), // Voidwaker gem
                ),
            // Noxious halberd: two-handed halberd, following the 667 Rune halberd 3202 (644 28, 686 15; weapon type 15, no
            // attack audio) plus 687 for its special; single requirement 80 Attack.
            "noxious" to
                listOf(
                    Spec(29796, noted = true, rev667Params = mapOf(644 to 28, 686 to 15, 687 to 1, 749 to 0, 750 to 80), weaponType = 15), // Noxious halberd
                    Spec(29790), // Noxious point
                    Spec(29792), // Noxious blade
                    Spec(29794), // Noxious pommel
                ),
            // Ancient godsword and the Ancient hilt. Two-handed godsword class of the 667 Armadyl godsword 11694 (644 1579,
            // 686 7, 687 special bar; weapon type 7, attack audio 3846); 75 Attack. The blade is the existing 667 Godsword blade.
            "ancientgs" to
                listOf(
                    Spec(26233, noted = true, rev667Params = mapOf(644 to 1579, 686 to 7, 687 to 1, 749 to 0, 750 to 75), weaponType = 7, attackAudio = 3846), // Ancient godsword
                    Spec(26370, noted = true), // Ancient hilt
                ),
            // Abyssal dagger and its poisoned variants, following the 667 Dragon dagger 1215 (686 5, 687 special bar, no 644
            // render param; weapon type 5, attack audio 2517). 70 Attack for every variant (wiki; upstream only 13265 carries
            // the requirement params, the poisoned copies have identical stats).
            "abyssaldagger" to
                listOf(13265, 13267, 13269, 13271).map {
                    Spec(it, noted = true, rev667Params = mapOf(686 to 5, 687 to 1, 749 to 0, 750 to 70), weaponType = 5, attackAudio = 2517)
                },
            // Tridents (OWNER DECISION 2026-09-14 powered staves option a): the 667 Staff of air 1381 class (644 render 28, 686
            // staff style set 1, weapon type 1; ItemParamProbeTool 2026-09-14), single requirement Magic 75 (Seas) / 78 (Swamp)
            // from upstream 434/436, the upstream worn op 451 "Check" -> 667 worn option 528. No attack audio (built-in spell).
            // Magic fang: Swamp creation component. Kraken tentacle not imported ((e) creation needs Lieve McCracken, absent).
            "tridents" to
                listOf(
                    tridentSpec(11907, 75), // Trident of the Seas (charged)
                    tridentSpec(11905, 75, noted = true), // Trident of the Seas (full)
                    tridentSpec(11908, 75, noted = true), // Uncharged trident
                    tridentSpec(12899, 78), // Trident of the Swamp
                    tridentSpec(12900, 78, noted = true), // Uncharged toxic trident
                    Spec(12932, noted = true), // Magic fang
                    tridentSpec(22288, 75), // Trident of the Seas (e)
                    tridentSpec(22290, 75, noted = true), // Uncharged trident (e)
                    tridentSpec(22292, 78), // Trident of the Swamp (e)
                    tridentSpec(22294, 78, noted = true), // Uncharged toxic trident (e)
                ),
            // Sanguinesti staff: same powered-staff class as the tridents. Wiki: "requires level 82 Magic to wield" - the upstream
            // uncharged staff carries no 434/436 requirement params, so both get 82 Magic here. Worn Check only on the charged
            // staff (upstream 451 "Check"; the uncharged staff has no worn op).
            "sanguinesti" to
                listOf(
                    Spec(22323, rev667Params = staffParams(82), weaponType = 1, rev667StringParams = mapOf(528 to "Check")), // Sanguinesti staff
                    Spec(22481, noted = true, rev667Params = staffParams(82), weaponType = 1), // Sanguinesti staff (uncharged)
                ),
            // Granite maul (ornate handle) and the Ornate maul handle. The 667 Granite maul 4153 already exists with the OSRS stats;
            // the handle version copies its client params (ItemParamProbeTool 2026-09-14: 644 27, 686 10, 687 1, 749/750 0/50,
            // 751/752 2/50) with weapon type 10 and attack audio 2714. The granite clamp ornament versions (12848, 24227) are not
            // in the plan and are not imported; 20557 is a Last Man Standing copy.
            "granitemaul" to
                listOf(
                    Spec(24225, rev667Params = mapOf(644 to 27, 686 to 10, 687 to 1, 749 to 0, 750 to 50, 751 to 2, 752 to 50), weaponType = 10, attackAudio = 2714), // Granite maul (ornate handle)
                    Spec(24229, noted = true), // Ornate maul handle
                ),
            // Tome of Fire / Tome of Water, empty versions and pages. Shield-slot books; "requires level 50 in Magic to wield"
            // (wiki; upstream 434/436 only on the charged tomes, the client requirement is given to both). Worn menu from the
            // upstream worn ops: charged 451 "Check" + 452 "Pages", empty 451 "Pages" -> 667 params 528/529.
            "tomes" to
                listOf(
                    Spec(20714, rev667Params = mapOf(749 to 6, 750 to 50), rev667StringParams = mapOf(528 to "Check", 529 to "Pages")), // Tome of Fire
                    Spec(20716, noted = true, rev667Params = mapOf(749 to 6, 750 to 50), rev667StringParams = mapOf(528 to "Pages")), // Tome of Fire (empty)
                    Spec(20718), // Burnt page
                    Spec(25574, rev667Params = mapOf(749 to 6, 750 to 50), rev667StringParams = mapOf(528 to "Check", 529 to "Pages")), // Tome of Water
                    Spec(25576, noted = true, rev667Params = mapOf(749 to 6, 750 to 50), rev667StringParams = mapOf(528 to "Pages")), // Tome of Water (empty)
                    Spec(25578), // Soaked page
                ),
            // Mystic smoke staff: the 667 Mystic fire staff 1401 class (ItemParamProbeTool 2026-09-14: 644 28, 686 1, 749/750
            // 6/40, 751/752 0/40 = 40 Magic and 40 Attack as upstream 434-437), weapon type 1, staff attack audio 2555.
            // The Smoke battlestaff 11998 is not in the plan and is not imported.
            "smokestaff" to
                listOf(
                    Spec(12000, noted = true, rev667Params = mapOf(644 to 28, 686 to 1, 749 to 6, 750 to 40, 751 to 0, 752 to 40), weaponType = 1, attackAudio = 2555), // Mystic smoke staff
                ),
            // Bow of Faerdhinen and crystal armour. The bow follows the 667 crystal bow 4212 (ItemParamProbeTool 2026-09-14: 686 16,
            // 23 requirement, no 644 render param, two requirements 749/750 + 751/752) with upstream 434-437 = 80 Ranged + 70
            // Agility; weapon type 16 as the 667 crystal bow; attack audio crystal_bow2 1352 (OSRS Wiki sound list, owner C3 2026-10-11 -
            // it was the 667 crystal bow's longbow 2700). Crystal armour: upstream 434/436 = Defence
            // 70, 435/437 = Agility 50 on the active pieces only (the inactive pieces carry no requirement params upstream).
            // Worn "Check" (upstream op 451) on the charged bow and active armour. Canonical ids only: the (c) colour variants
            // 25884-25896 / 33021, the LMS copies 27187 / 33166-33170, the recoloured armour 27697+ and the Gauntlet items are
            // not imported.
            "crystal" to
                listOf(
                    Spec(25865, rev667Params = bowfaParams(), weaponType = 16, attackAudio = 1352, rev667StringParams = mapOf(528 to "Check")), // Bow of Faerdhinen
                    Spec(25862, noted = true, rev667Params = bowfaParams(), weaponType = 16, attackAudio = 1352), // Bow of Faerdhinen (inactive)
                    Spec(25867, rev667Params = bowfaParams(), weaponType = 16, attackAudio = 1352), // Bow of Faerdhinen (c)
                    Spec(23971, rev667Params = crystalArmourParams(), rev667StringParams = mapOf(528 to "Check")), // Crystal helm
                    Spec(23973), // Crystal helm (inactive)
                    Spec(23975, rev667Params = crystalArmourParams(), rev667StringParams = mapOf(528 to "Check")), // Crystal body
                    Spec(23977), // Crystal body (inactive)
                    Spec(23979, rev667Params = crystalArmourParams(), rev667StringParams = mapOf(528 to "Check")), // Crystal legs
                    Spec(23981), // Crystal legs (inactive)
                    Spec(23956, noted = true), // Crystal armour seed
                    Spec(23962), // Crystal shard
                    Spec(25859, noted = true), // Enhanced crystal weapon seed
                ),
            // SPELER-20261210-9/03 (owner 2026-12-10 "we missen veel crystal armour en bow of feardhinen color sets"): the Elven Clan
            // colours of crystal armour (gameval CRYSTAL_*_<CLAN> 27697-27779; Meilyr is the standard colour) and of the corrupted Bow
            // of Faerdhinen (BOW_OF_FAERDHINEN_INFINITE_<CLAN> 25884-25896; Hefin is the standard colour), with the eight crystals that
            // recolour them (PRIF_CLAN_CRYSTAL_* 23927-23941). Same classes and worn Check as batch "crystal".
            "crystal-colours" to
                (23927..23941 step 2).map { Spec(it) } +
                (25884..25896 step 2).map { Spec(it, rev667Params = bowfaParams(), weaponType = 16, attackAudio = 1352) } +
                (27697..27779 step 4).flatMap {
                    listOf(Spec(it, rev667Params = crystalArmourParams(), rev667StringParams = mapOf(528 to "Check")), Spec(it + 2))
                },
            // Magic shortbow (i) and the Magic shortbow scroll. The bow follows the 667 Magic shortbow 861 (ItemParamProbeTool
            // 2026-09-14: 686 16, 687 special bar, 23/749/750 = 50 Ranged), weapon type 16, attack audio 2700.
            "msbi" to
                listOf(
                    Spec(12788, rev667Params = mapOf(686 to 16, 687 to 1, 23 to 50, 749 to 4, 750 to 50), weaponType = 16, attackAudio = 2700), // Magic shortbow (i)
                    Spec(12786, noted = true), // Magic shortbow scroll
                ),
            // Amulet of blood fury and the Blood shard. No wield requirement upstream, no client params.
            "bloodfury" to
                listOf(
                    Spec(24780), // Amulet of blood fury
                    Spec(24777, noted = true), // Blood shard
                ),
            // Staff of the dead and Toxic staff of the dead: the 667 Staff of light 15486 class (ItemParamProbeTool 2026-09-14:
            // 644 28, 686 26, 687 1 special bar, 749/750 0/75, 751/752 6/75 = 75 Attack + 75 Magic as upstream 434-437), server
            // weapon type -1 and attack audio -1 exactly like the 667 Staff of light entry. Worn "Check" on the charged staff
            // (upstream worn ops). Order: SotD 11791 + noted, uncharged 12902 + noted, charged 12904.
            // Step 3 roster batch "ammo2": OSRS ranged ammunition and thrown weapons with ranged strength that have no 667 item.
            // Thrown classes from ItemParamProbeTool 2026-09-14: Rune knife 868 (686 18, weapon type 18, audio 2704), Rune thrownaxe
            // 805 (686 18, 687 1), Red chinchompa 10034 (644 234, 686 19, weapon type 19), Dragon dart 11230 (weapon type 18, audio
            // 2547); one client-side Ranged requirement each (749/750 = upstream 434/436). Ammunition carries no client params.
            // Broad bolts 11875 are not imported: the 667 Broad-tipped bolts 13280 are the same Slayer item.
            // Display-only items that OSRS sequences put in the player's hands (sequence opcodes 6 / 7, OsrsFxImportTool): the off-hand
            // knives of the Dragon knife special "Duality" (HUMAN_DRAGON_TKNIVES_SPEC / _POISON) and the dart of HUMAN_ATLATL_ATTACK_RANGED_01.
            "handitems" to
                listOf(
                    Spec(22812), // Dragon knife (Duality off-hand)
                    Spec(22814), // Dragon knife(p) (Duality off-hand)
                    Spec(29003), // Atlatl dart (in hand during the atlatl attack)
                ),
            "ammo2" to
                listOf(
                    Spec(21316), // Amethyst broad bolts
                    Spec(21326), // Amethyst arrow
                    Spec(21328), // Amethyst fire arrow
                    Spec(21330), // Amethyst fire arrow (lit)
                    Spec(21332), // Amethyst arrow(p)
                    Spec(21334), // Amethyst arrow(p+)
                    Spec(21336), // Amethyst arrow(p++)
                    Spec(21924), // Dragon bolts (p)
                    Spec(21926), // Dragon bolts (p+)
                    Spec(21928), // Dragon bolts (p++)
                    Spec(22804, rev667Params = mapOf(686 to 18, 687 to 1, 749 to 4, 750 to 60), weaponType = 18, attackAudio = 2704), // Dragon knife
                    Spec(22806, rev667Params = mapOf(686 to 18, 687 to 1, 749 to 4, 750 to 60), weaponType = 18, attackAudio = 2704), // Dragon knife(p)
                    Spec(22808, rev667Params = mapOf(686 to 18, 687 to 1, 749 to 4, 750 to 60), weaponType = 18, attackAudio = 2704), // Dragon knife(p+)
                    Spec(22810, rev667Params = mapOf(686 to 18, 687 to 1, 749 to 4, 750 to 60), weaponType = 18, attackAudio = 2704), // Dragon knife(p++)
                    Spec(20849, rev667Params = mapOf(686 to 18, 687 to 1, 749 to 4, 750 to 61), weaponType = 18), // Dragon thrownaxe
                    Spec(11959, rev667Params = mapOf(644 to 234, 686 to 19, 749 to 4, 750 to 65), weaponType = 19), // Black chinchompa
                    Spec(25851, rev667Params = mapOf(686 to 18, 749 to 4, 750 to 50), weaponType = 18, attackAudio = 2547), // Amethyst dart(p)
                    Spec(25855, rev667Params = mapOf(686 to 18, 749 to 4, 750 to 50), weaponType = 18, attackAudio = 2547), // Amethyst dart(p+)
                    Spec(25857, rev667Params = mapOf(686 to 18, 749 to 4, 750 to 50), weaponType = 18, attackAudio = 2547), // Amethyst dart(p++)
                    Spec(33553), // Seeking bronze arrow
                    Spec(33559), // Seeking iron arrow
                    Spec(33565), // Seeking steel arrow
                    Spec(33571), // Seeking mithril arrow
                    Spec(33577), // Seeking adamant arrow
                    Spec(33583), // Seeking rune arrow
                    Spec(33589), // Seeking amethyst arrow
                    Spec(33595), // Seeking dragon arrow
                    Spec(33601), // Seeking broad arrows
                ),
            // Step 3 roster batch "magearmour": light/dark infinity (colour kits 12530/12528), elder chaos druid robes (+ Bounty Hunter
            // (or) kit 27113), Dagon'hai (or) (kit 27121; the base robes exist in 667), ancestral robes (+ twisted kit 24670). Kit ids by
            // Jagex name (RuneLite gameval ItemID). Client requirement params are added after the dry run shows upstream 434-437.
            "magearmour" to
                listOf(
                    Spec(12419), // Light infinity hat
                    Spec(12420), // Light infinity top
                    Spec(12421), // Light infinity bottoms
                    Spec(12457), // Dark infinity hat
                    Spec(12458), // Dark infinity top
                    Spec(12459), // Dark infinity bottoms
                    Spec(12530, noted = true), // Light infinity colour kit
                    Spec(12528, noted = true), // Dark infinity colour kit
                    // Elder chaos pieces: one requirement (upstream 434/436 = 40 Magic) -> client params 749/750.
                    Spec(20517, noted = true, rev667Params = mapOf(749 to 6, 750 to 40)), // Elder chaos top
                    Spec(20520, noted = true, rev667Params = mapOf(749 to 6, 750 to 40)), // Elder chaos robe
                    Spec(20595, noted = true, rev667Params = mapOf(749 to 6, 750 to 40)), // Elder chaos hood
                    Spec(27113), // Elder chaos robes ornament kit
                    Spec(27115, rev667Params = mapOf(749 to 6, 750 to 40)), // Elder chaos top (or)
                    Spec(27117, rev667Params = mapOf(749 to 6, 750 to 40)), // Elder chaos robe (or)
                    Spec(27119, rev667Params = mapOf(749 to 6, 750 to 40)), // Elder chaos hood (or)
                    Spec(27121), // Dagon'hai robes ornament kit
                    Spec(27123), // Dagon'hai hat (or)
                    Spec(27125), // Dagon'hai robe top (or)
                    Spec(27127), // Dagon'hai robe bottom (or)
                    Spec(21018, noted = true), // Ancestral hat
                    Spec(21021, noted = true), // Ancestral robe top
                    Spec(21024, noted = true), // Ancestral robe bottom
                    Spec(24670), // Twisted ancestral colour kit (no upstream noted variant)
                    Spec(24664), // Twisted ancestral hat
                    Spec(24666), // Twisted ancestral robe top
                    Spec(24668), // Twisted ancestral robe bottom
                ),
            // Step 3 roster batch "magegeara" (ids by Jagex name, RuneLite gameval ItemID): wilderness wards + shards + (or) + ward
            // upgrade kit, boot crystals + Eternal/Pegasian/Primordial boots, Avernic treads + all upgrades + demon tears, Twisted
            // buckler, Elidinis' ward family (broken, ward, (f), (or), Menaphite ornament kit), Magus/Venator ring chain (chromium
            // ingot, vestiges, seer/archer icons, magus/venator icons, rings). Kodai wand lines are added with the Master wand class.
            // One client requirement (749/750) only where the item has exactly one wear requirement (wards: 60 Defence).
            "magegeara" to
                listOf(
                    Spec(11924, noted = true, rev667Params = mapOf(749 to 1, 750 to 60)), // Malediction ward
                    Spec(11926, noted = true, rev667Params = mapOf(749 to 1, 750 to 60)), // Odium ward
                    Spec(11928, noted = true), // Odium shard 1
                    Spec(11929, noted = true), // Odium shard 2
                    Spec(11930, noted = true), // Odium shard 3
                    Spec(11931, noted = true), // Malediction shard 1
                    Spec(11932, noted = true), // Malediction shard 2
                    Spec(11933, noted = true), // Malediction shard 3
                    Spec(12802), // Ward upgrade kit
                    Spec(12806, rev667Params = mapOf(749 to 1, 750 to 60)), // Malediction ward (or)
                    Spec(12807, rev667Params = mapOf(749 to 1, 750 to 60)), // Odium ward (or)
                    Spec(13227, noted = true), // Eternal crystal
                    Spec(13229, noted = true), // Pegasian crystal
                    Spec(13231, noted = true), // Primordial crystal
                    Spec(13235, noted = true), // Eternal boots
                    Spec(13237, noted = true), // Pegasian boots
                    Spec(13239, noted = true), // Primordial boots
                    Spec(31088, noted = true), // Avernic treads
                    Spec(31091), // Avernic treads (pr)
                    Spec(31092), // Avernic treads (pe)
                    Spec(31093), // Avernic treads (et)
                    Spec(31094), // Avernic treads (pr)(pe)
                    Spec(31095), // Avernic treads (pr)(et)
                    Spec(31096), // Avernic treads (pe)(et)
                    Spec(31097), // Avernic treads (max)
                    Spec(31111), // Demon tear
                    // Kodai wand: the 667 Master wand 6914 class (ItemParamProbeTool 2026-09-14: 644 1955, 686 1, weapon type 1) with
                    // its one wear requirement 80 Magic; the insignia is used on a 667 Master wand.
                    Spec(21043, noted = true), // Kodai insignia
                    Spec(21006, noted = true, rev667Params = mapOf(644 to 1955, 686 to 1, 749 to 6, 750 to 80), weaponType = 1), // Kodai wand
                    Spec(21000, noted = true), // Twisted buckler
                    // 25983 (gameval ELIDINIS_BROKEN_WARD) decodes as a nameless "Null" definition in build 240: not imported.
                    Spec(25985, noted = true), // Elidinis' ward
                    Spec(27251), // Elidinis' ward (f)
                    Spec(27253), // Elidinis' ward (or)
                    Spec(27255), // Menaphite ornament kit
                    Spec(28276, noted = true), // Chromium ingot
                    Spec(28281), // Magus vestige
                    Spec(28283), // Venator vestige
                    Spec(28304), // Seer icon
                    Spec(28298), // Archer icon
                    Spec(28291), // Magus icon
                    Spec(28289), // Venator icon
                    Spec(28313, noted = true), // Magus ring
                    Spec(28310, noted = true), // Venator ring
                ),
            // Step 3 roster batch "magegearb" (ids by Jagex name, RuneLite gameval ItemID): Staff of Balance (Staff of light class, as
            // the dead staves), Ancient wyvern shield + uncharged, Dragonfire ward + uncharged, Antler guard, Necklace of fangs, Etched
            // elder venator fang + Necklace of rupture, Aquanite tendon + hopper, Mokhaiotl cloth + Confliction gauntlets. Client
            // requirement params only where the wiki gives exactly one wear requirement (antler guard 50 Prayer, rupture 90 Hitpoints,
            // hopper 60 Ranged, gauntlets 90 Hitpoints); the shields and the staff have two.
            "magegearb" to
                listOf(
                    Spec(24144, noted = true, rev667Params = deadStaffParams()), // Staff of Balance
                    Spec(21633), // Ancient wyvern shield
                    Spec(21634), // Ancient wyvern shield (uncharged)
                    Spec(22002), // Dragonfire ward
                    Spec(22003), // Dragonfire ward (uncharged)
                    Spec(31081, noted = true, rev667Params = mapOf(749 to 5, 750 to 50)), // Antler guard
                    Spec(34401, noted = true), // Necklace of fangs
                    Spec(33636, noted = true), // Etched elder venator fang
                    Spec(33639, noted = true, rev667Params = mapOf(749 to 3, 750 to 90)), // Necklace of rupture
                    Spec(32876, noted = true), // Aquanite tendon
                    Spec(32879, noted = true, rev667Params = mapOf(749 to 4, 750 to 60)), // Aquanite hopper
                    Spec(31109), // Mokhaiotl cloth
                    Spec(31106, noted = true, rev667Params = mapOf(749 to 3, 750 to 90)), // Confliction gauntlets
                ),
            // Step 3 roster batch "sceptres" (ids by Jagex name, RuneLite gameval ItemID): Ancient sceptre + Trouver (l) + icon, blood/ice/
            // smoke/shadow ancient sceptres + (l) + quartzes + ANCIENT_SCEPTRE_*_BROKEN, the (l) broken/mangled forms, Dragon hunter wand,
            // Purging staff. Classes from ItemParamProbeTool 2026-09-14: Ancient staff 4675 (644 28, 686 1, weapon type 1, audio 2555) for the
            // sceptres (three wear requirements: no client requirement params), Master wand 6914 for the wand (one requirement: 65 Magic),
            // Battlestaff 1391 (644 28, 686 1, audio 2555) for the Purging staff (two requirements).
            "sceptres" to
                listOf(
                    Spec(27624, noted = true, rev667Params = mapOf(644 to 28, 686 to 1), weaponType = 1, attackAudio = 2555), // Ancient sceptre
                    Spec(27626, rev667Params = mapOf(644 to 28, 686 to 1), weaponType = 1, attackAudio = 2555), // Ancient sceptre (l)
                    Spec(27627), // Ancient icon
                    Spec(28260, noted = true, rev667Params = mapOf(644 to 28, 686 to 1), weaponType = 1, attackAudio = 2555), // Blood ancient sceptre
                    Spec(28262, noted = true, rev667Params = mapOf(644 to 28, 686 to 1), weaponType = 1, attackAudio = 2555), // Ice ancient sceptre
                    Spec(28264, noted = true, rev667Params = mapOf(644 to 28, 686 to 1), weaponType = 1, attackAudio = 2555), // Smoke ancient sceptre
                    Spec(28266, noted = true, rev667Params = mapOf(644 to 28, 686 to 1), weaponType = 1, attackAudio = 2555), // Shadow ancient sceptre
                    Spec(28473, rev667Params = mapOf(644 to 28, 686 to 1), weaponType = 1, attackAudio = 2555), // Blood ancient sceptre (l)
                    Spec(28474, rev667Params = mapOf(644 to 28, 686 to 1), weaponType = 1, attackAudio = 2555), // Ice ancient sceptre (l)
                    Spec(28475, rev667Params = mapOf(644 to 28, 686 to 1), weaponType = 1, attackAudio = 2555), // Smoke ancient sceptre (l)
                    Spec(28476, rev667Params = mapOf(644 to 28, 686 to 1), weaponType = 1, attackAudio = 2555), // Shadow ancient sceptre (l)
                    Spec(28268, noted = true), // Blood quartz
                    Spec(28270, noted = true), // Ice quartz
                    Spec(28272, noted = true), // Shadow quartz
                    Spec(28274, noted = true), // Smoke quartz
                    Spec(28238), // ANCIENT_SCEPTRE_BLOOD_BROKEN
                    Spec(28240), // ANCIENT_SCEPTRE_SMOKE_BROKEN
                    Spec(28242), // ANCIENT_SCEPTRE_ICE_BROKEN
                    Spec(28244), // ANCIENT_SCEPTRE_SHADOW_BROKEN
                    Spec(33827), // Ancient sceptre (l) broken
                    Spec(33829), // Ancient sceptre (l) mangled
                    Spec(33504), // Blood ancient sceptre (l) broken
                    Spec(33506), // Blood ancient sceptre (l) mangled
                    Spec(33508), // Ice ancient sceptre (l) broken
                    Spec(33510), // Ice ancient sceptre (l) mangled
                    Spec(33512), // Smoke ancient sceptre (l) broken
                    Spec(33514), // Smoke ancient sceptre (l) mangled
                    Spec(33516), // Shadow ancient sceptre (l) broken
                    Spec(33518), // Shadow ancient sceptre (l) mangled
                    Spec(30070, noted = true, rev667Params = mapOf(644 to 1955, 686 to 1, 749 to 6, 750 to 65), weaponType = 1), // Dragon hunter wand
                    Spec(29594, noted = true, rev667Params = mapOf(644 to 28, 686 to 1), weaponType = 1, attackAudio = 2555), // Purging staff
                ),
            // Owner-reported bug (2026-09-16): the hand-authored Trouver parchment (local item 22323, items.yml)
            // was never actually run through this import tool, so it never got a real OSRS icon/model - only its
            // name/examine text were authored by hand. OSRS Wiki (fetched 2026-09-16, Exchange:Trouver_parchment):
            // item id 24187, tradeable, noteable, no equip slot.
            "trouver" to
                listOf(
                    Spec(24187, noted = true), // Trouver parchment
                ),
            // Degradation audit 2026-10-04 (OSRS Wiki "Abyssal tentacle"): what the tentacle leaves after 10,000 attacks, on an
            // unprotected death and when dissolved; used on an abyssal whip it makes a new tentacle. OSRS Wiki "Kraken tentacle":
            // item id 12004, tradeable, noteable, not equipable.
            "kraken" to
                listOf(
                    Spec(12004, noted = true), // Kraken tentacle
                ),
            // Step 3 roster batch "bows" (ids by Jagex name, RuneLite gameval ItemID): main-game bows and thrown weapons with ranged
            // strength plus their charge/creation items. Classes: Magic shortbow 861 (686 16, 687 1, 749/750 Ranged) for bows, Dragon
            // knife class for the Tonalztics, Heavy ballista 19481 for the (or). Not imported: Starter bow (Deadman), Nature's recurve/
            // reprisal and King's barrage (League), Spine 33790 and Silvthrill ballista/javelin 33800/33801 (quest-only, The Blood Moon
            // Rises) - owner questions.
            "bows" to
                listOf(
                    Spec(23983, rev667Params = bowParams(70) + mapOf(751 to 16, 752 to 50), weaponType = 16, attackAudio = 2700, rev667StringParams = mapOf(528 to "Check")), // Crystal bow
                    Spec(23985, noted = true, rev667Params = bowParams(70) + mapOf(751 to 16, 752 to 50), weaponType = 16, attackAudio = 2700), // Crystal bow (inactive)
                    Spec(22547, noted = true, rev667Params = bowParams(60), weaponType = 16, attackAudio = 2700), // Craw's bow (u)
                    Spec(22550, rev667Params = bowParams(60), weaponType = 16, attackAudio = 2700, rev667StringParams = mapOf(528 to "Check")), // Craw's bow
                    Spec(27652, noted = true, rev667Params = bowParams(70), weaponType = 16, attackAudio = 2700), // Webweaver bow (u)
                    Spec(27655, rev667Params = bowParams(70), weaponType = 16, attackAudio = 2700, rev667StringParams = mapOf(528 to "Check")), // Webweaver bow
                    Spec(27670, noted = true), // Fangs of Venenatis
                    Spec(21820), // Revenant ether
                    Spec(27610, rev667Params = bowParams(80), weaponType = 16, attackAudio = 2700, rev667StringParams = mapOf(528 to "Check")), // Venator bow
                    Spec(27612, noted = true, rev667Params = bowParams(80), weaponType = 16, attackAudio = 2700), // Venator bow (uncharged)
                    Spec(27614, noted = true), // Venator shard
                    Spec(27616), // Ancient essence
                    Spec(29591, noted = true, rev667Params = bowParams(77), weaponType = 16, attackAudio = 2700), // Scorching bow
                    Spec(29580, noted = true), // Tormented synapse
                    Spec(28919, noted = true, rev667Params = mapOf(686 to 18, 687 to 1, 749 to 4, 750 to 75), weaponType = 18), // Tonalztics of Ralos (uncharged)
                    Spec(28922, rev667Params = mapOf(686 to 18, 687 to 1, 749 to 4, 750 to 75), weaponType = 18, rev667StringParams = mapOf(528 to "Check")), // Tonalztics of Ralos
                    Spec(26711), // Heavy ballista ornament kit
                    Spec(26712, rev667Params = mapOf(644 to 1603, 686 to 17, 687 to 1, 23 to 75, 749 to 4, 750 to 75), weaponType = 17, attackAudio = 2700), // Heavy ballista (or)
                ),
            // Step 3 roster batch "blowpipes" (ids by Jagex name, RuneLite gameval ItemID): Blazing blowpipe (TOXIC_BLOWPIPE_ORNAMENT /
            // _LOADED_ORNAMENT) + TOXIC_BLOWPIPE_ORNAMENT_KIT, and the Sailing camphor/ironwood/rosewood blowpipes (charged + _EMPTY). Class:
            // the Toxic blowpipe spec above. Not imported: Drygore blowpipe 30373/30374 (Demonic Pacts League only - owner question 4).
            "blowpipes" to
                listOf(
                    Spec(28688, rev667Params = mapOf(686 to 18, 687 to 1, 23 to 75, 749 to 4, 750 to 75), weaponType = 18, rev667StringParams = mapOf(528 to "Check")), // Blazing blowpipe
                    Spec(28687, rev667Params = mapOf(686 to 18, 687 to 1, 23 to 75, 749 to 4, 750 to 75), weaponType = 18), // Blazing blowpipe (empty)
                    Spec(28690, noted = true), // Trailblazer reloaded blowpipe ornament kit
                    Spec(31575, rev667Params = mapOf(686 to 18, 23 to 45, 749 to 4, 750 to 45), weaponType = 18, rev667StringParams = mapOf(528 to "Check")), // Camphor blowpipe
                    Spec(31577, noted = true, rev667Params = mapOf(686 to 18, 23 to 45, 749 to 4, 750 to 45), weaponType = 18), // Camphor blowpipe (empty)
                    Spec(31579, rev667Params = mapOf(686 to 18, 23 to 55, 749 to 4, 750 to 55), weaponType = 18, rev667StringParams = mapOf(528 to "Check")), // Ironwood blowpipe
                    Spec(31581, noted = true, rev667Params = mapOf(686 to 18, 23 to 55, 749 to 4, 750 to 55), weaponType = 18), // Ironwood blowpipe (empty)
                    Spec(31583, rev667Params = mapOf(686 to 18, 687 to 1, 23 to 65, 749 to 4, 750 to 65), weaponType = 18, rev667StringParams = mapOf(528 to "Check")), // Rosewood blowpipe
                    Spec(31585, noted = true, rev667Params = mapOf(686 to 18, 687 to 1, 23 to 65, 749 to 4, 750 to 65), weaponType = 18), // Rosewood blowpipe (empty)
                ),
            // Step 3 roster batch "capes" (ids by Jagex name, RuneLite gameval ItemID SKILLCAPE_MAX_*, MA2_*_CAPE_*, AVAS_ASSEMBLER_*): the
            // max cape variants of the imbued god capes, Ava's assembler, the Masori assembler and blessed Dizana's quiver, their hoods,
            // broken and Trouver-locked forms, the imbued god capes (l) and the Masori crafting kit.
            // Night run 2026-09-19 (owner links: Fire / Accumulator / Infernal max cape wiki pages): the three max cape variants not in
            // "capes"; names verified in the pinned OSRS cache (13329/13330 Fire max cape/hood, 13337/13338 Accumulator max cape/hood,
            // 21285/21282 Infernal max cape/hood).
            "maxcapes2" to
                listOf(Spec(13329), Spec(13330), Spec(13337), Spec(13338), Spec(21285), Spec(21282)),
            "capes" to
                listOf(
                    Spec(21776), // Imbued saradomin max cape
                    Spec(21778), // Imbued saradomin max hood
                    Spec(21780), // Imbued zamorak max cape
                    Spec(21782), // Imbued zamorak max hood
                    Spec(21784), // Imbued guthix max cape
                    Spec(21786), // Imbued guthix max hood
                    Spec(24238), // Imbued saradomin max cape (broken)
                    Spec(24242), // Imbued guthix max cape (broken)
                    Spec(24246), // Imbued zamorak max cape (broken)
                    Spec(24232), // Imbued saradomin max cape (l)
                    Spec(24233), // Imbued zamorak max cape (l)
                    Spec(24234), // Imbued guthix max cape (l)
                    Spec(24248), // Imbued saradomin cape (l)
                    Spec(24249), // Imbued guthix cape (l)
                    Spec(24250), // Imbued zamorak cape (l)
                    Spec(21898), // Assembler max cape
                    Spec(21900), // Assembler max hood
                    Spec(21916), // Assembler max cape (broken)
                    Spec(24135), // Assembler max cape (l)
                    Spec(27372, noted = true), // Masori crafting kit
                    Spec(27374, rev667Params = mapOf(749 to 4, 750 to 70, 751 to 1, 752 to 35)), // Masori assembler (434-437: Ranged 70, Defence 35)
                    Spec(27359), // Masori assembler (broken)
                    Spec(27376), // Masori assembler (l)
                    Spec(27363), // Masori assembler max cape
                    Spec(27366), // Masori assembler max hood
                    Spec(27361), // Masori assembler max cape (broken)
                    Spec(27365), // Masori assembler max cape (l)
                    Spec(28902), // Dizana's max cape
                    Spec(28904), // Dizana's max hood
                    Spec(28906), // Dizana's max cape (l)
                    Spec(28830), // Dizana's max cape (broken)
                    Spec(33532), // Dizana's max cape (l) (broken)
                    Spec(33533), // Dizana's max cape (l) (mangled)
                ),
            // Step 4 batch "nightmare" (ids by Jagex name NIGHTMARE_STAFF*, *_ORB): Nightmare staff (72 Magic + 50 Hitpoints), harmonised/
            // volatile/eldritch staves (82 Magic + 50 Hitpoints, untradeable) and the three orbs. Class: the Purging staff / Battlestaff spec
            // (644 28, 686 1, weapon type 1, audio 2555); 687 1 on the two staves with a special attack.
            "nightmare" to
                listOf(
                    Spec(24422, noted = true, rev667Params = mapOf(644 to 28, 686 to 1, 749 to 6, 750 to 72, 751 to 3, 752 to 50), weaponType = 1, attackAudio = 2555), // Nightmare staff
                    Spec(24423, rev667Params = mapOf(644 to 28, 686 to 1, 749 to 6, 750 to 82, 751 to 3, 752 to 50), weaponType = 1, attackAudio = 2555), // Harmonised nightmare staff
                    Spec(24424, rev667Params = mapOf(644 to 28, 686 to 1, 687 to 1, 749 to 6, 750 to 82, 751 to 3, 752 to 50), weaponType = 1, attackAudio = 2555), // Volatile nightmare staff
                    Spec(24425, rev667Params = mapOf(644 to 28, 686 to 1, 687 to 1, 749 to 6, 750 to 82, 751 to 3, 752 to 50), weaponType = 1, attackAudio = 2555), // Eldritch nightmare staff
                    Spec(24511, noted = true), // Harmonised orb
                    Spec(24514, noted = true), // Volatile orb
                    Spec(24517, noted = true), // Eldritch orb
                ),
            // Step 4 batch "moons" (ids by Jagex name, RuneLite gameval ItemID ECLIPSE_MOON_*, FROST_MOON_* = Blue moon, BLOOD_MOON_*, each
            // new / _DEGRADED / _BROKEN; FROSTMOON_SPEAR, DUAL_MACUAHUITL, ECLIPSE_ATLATL, ATLATL_DART). Client requirement params from the
            // wiki set pages (75 Ranged / Magic / Strength + 50 Defence). Weapon classes (ItemParamProbeTool 2026-09-14): Dark bow 11235 for
            // the atlatl (a bow), Verac's flail 4755 (spiked style set) for the dual macuahuitl, the Purging staff staff class for the spear
            // (ADAPTED: the 667 staff style set instead of the OSRS bladed staff set).
            "moons" to
                listOf(
                    Spec(29010, rev667Params = mapOf(749 to 4, 750 to 75, 751 to 1, 752 to 50)), // Eclipse moon helm
                    Spec(29004, rev667Params = mapOf(749 to 4, 750 to 75, 751 to 1, 752 to 50)), // Eclipse moon chestplate
                    Spec(29007, rev667Params = mapOf(749 to 4, 750 to 75, 751 to 1, 752 to 50)), // Eclipse moon tassets
                    Spec(29019, rev667Params = mapOf(749 to 6, 750 to 75, 751 to 1, 752 to 50)), // Blue moon helm
                    Spec(29013, rev667Params = mapOf(749 to 6, 750 to 75, 751 to 1, 752 to 50)), // Blue moon chestplate
                    Spec(29016, rev667Params = mapOf(749 to 6, 750 to 75, 751 to 1, 752 to 50)), // Blue moon tassets
                    Spec(29028, rev667Params = mapOf(749 to 2, 750 to 75, 751 to 1, 752 to 50)), // Blood moon helm
                    Spec(29022, rev667Params = mapOf(749 to 2, 750 to 75, 751 to 1, 752 to 50)), // Blood moon chestplate
                    Spec(29025, rev667Params = mapOf(749 to 2, 750 to 75, 751 to 1, 752 to 50)), // Blood moon tassets
                    Spec(29035, rev667Params = mapOf(749 to 4, 750 to 75, 751 to 1, 752 to 50)), // Eclipse moon helm (degraded)
                    Spec(29031, rev667Params = mapOf(749 to 4, 750 to 75, 751 to 1, 752 to 50)), // Eclipse moon chestplate (degraded)
                    Spec(29033, rev667Params = mapOf(749 to 4, 750 to 75, 751 to 1, 752 to 50)), // Eclipse moon tassets (degraded)
                    Spec(29041, rev667Params = mapOf(749 to 6, 750 to 75, 751 to 1, 752 to 50)), // Blue moon helm (degraded)
                    Spec(29037, rev667Params = mapOf(749 to 6, 750 to 75, 751 to 1, 752 to 50)), // Blue moon chestplate (degraded)
                    Spec(29039, rev667Params = mapOf(749 to 6, 750 to 75, 751 to 1, 752 to 50)), // Blue moon tassets (degraded)
                    Spec(29047, rev667Params = mapOf(749 to 2, 750 to 75, 751 to 1, 752 to 50)), // Blood moon helm (degraded)
                    Spec(29043, rev667Params = mapOf(749 to 2, 750 to 75, 751 to 1, 752 to 50)), // Blood moon chestplate (degraded)
                    Spec(29045, rev667Params = mapOf(749 to 2, 750 to 75, 751 to 1, 752 to 50)), // Blood moon tassets (degraded)
                    Spec(29055, noted = true, rev667Params = mapOf(749 to 4, 750 to 75, 751 to 1, 752 to 50)), // Eclipse moon helm (broken)
                    Spec(29049, noted = true, rev667Params = mapOf(749 to 4, 750 to 75, 751 to 1, 752 to 50)), // Eclipse moon chestplate (broken)
                    Spec(29052, noted = true, rev667Params = mapOf(749 to 4, 750 to 75, 751 to 1, 752 to 50)), // Eclipse moon tassets (broken)
                    Spec(29064, noted = true, rev667Params = mapOf(749 to 6, 750 to 75, 751 to 1, 752 to 50)), // Blue moon helm (broken)
                    Spec(29058, noted = true, rev667Params = mapOf(749 to 6, 750 to 75, 751 to 1, 752 to 50)), // Blue moon chestplate (broken)
                    Spec(29061, noted = true, rev667Params = mapOf(749 to 6, 750 to 75, 751 to 1, 752 to 50)), // Blue moon tassets (broken)
                    Spec(29073, noted = true, rev667Params = mapOf(749 to 2, 750 to 75, 751 to 1, 752 to 50)), // Blood moon helm (broken)
                    Spec(29067, noted = true, rev667Params = mapOf(749 to 2, 750 to 75, 751 to 1, 752 to 50)), // Blood moon chestplate (broken)
                    Spec(29070, noted = true, rev667Params = mapOf(749 to 2, 750 to 75, 751 to 1, 752 to 50)), // Blood moon tassets (broken)
                    Spec(29000, noted = true, rev667Params = mapOf(644 to 303, 686 to 16, 687 to 1, 749 to 4, 750 to 75, 751 to 0, 752 to 50), weaponType = 16), // Eclipse atlatl
                    Spec(28991), // Atlatl dart
                    Spec(28997, noted = true, rev667Params = mapOf(644 to 373, 686 to 8, 687 to 1, 749 to 0, 750 to 70, 751 to 2, 752 to 75), weaponType = 8), // Dual macuahuitl
                    Spec(28988, noted = true, rev667Params = mapOf(644 to 28, 686 to 1, 687 to 1, 749 to 0, 750 to 70, 751 to 6, 752 to 75), weaponType = 1, attackAudio = 2555), // Blue moon spear
                ),
            // Step 4 batch "barks" (ids by Jagex name SWAMPBARK_* / BLOODBARK_*, "greaves" = boots): Swampbark 50 Magic + 50 Defence,
            // Bloodbark 60 Magic + 60 Defence (wiki set pages), client requirement params 749/750 Magic and 751/752 Defence.
            "barks" to
                listOf(
                    Spec(25398, noted = true, rev667Params = mapOf(749 to 6, 750 to 50, 751 to 1, 752 to 50)), // Swampbark helm
                    Spec(25389, noted = true, rev667Params = mapOf(749 to 6, 750 to 50, 751 to 1, 752 to 50)), // Swampbark body
                    Spec(25401, noted = true, rev667Params = mapOf(749 to 6, 750 to 50, 751 to 1, 752 to 50)), // Swampbark legs
                    Spec(25392, noted = true, rev667Params = mapOf(749 to 6, 750 to 50, 751 to 1, 752 to 50)), // Swampbark gauntlets
                    Spec(25395, noted = true, rev667Params = mapOf(749 to 6, 750 to 50, 751 to 1, 752 to 50)), // Swampbark boots
                    Spec(25413, noted = true, rev667Params = mapOf(749 to 6, 750 to 60, 751 to 1, 752 to 60)), // Bloodbark helm
                    Spec(25404, noted = true, rev667Params = mapOf(749 to 6, 750 to 60, 751 to 1, 752 to 60)), // Bloodbark body
                    Spec(25416, noted = true, rev667Params = mapOf(749 to 6, 750 to 60, 751 to 1, 752 to 60)), // Bloodbark legs
                    Spec(25407, noted = true, rev667Params = mapOf(749 to 6, 750 to 60, 751 to 1, 752 to 60)), // Bloodbark gauntlets
                    Spec(25410, noted = true, rev667Params = mapOf(749 to 6, 750 to 60, 751 to 1, 752 to 60)), // Bloodbark boots
                ),
            // Step 4 batch "potions-combat" (OSRS Wiki infobox ids, ascending = 4 to 1 doses; RuneLite gameval _4DOSEBASTION etc.): Super
            // combat potion, the eight divine potions, Bastion and Battlemage potions. Noted variants follow automatically.
            "potions-combat" to
                listOf(12695, 12697, 12699, 12701, 23685, 23688, 23691, 23694, 23697, 23700, 23703, 23706, 23709, 23712, 23715, 23718,
                    23721, 23724, 23727, 23730, 23733, 23736, 23739, 23742, 23745, 23748, 23751, 23754, 22449, 22452, 22455, 22458,
                    22461, 22464, 22467, 22470, 24623, 24626, 24629, 24632, 24635, 24638, 24641, 24644).map { Spec(it, noted = true) },
            // Step 4 batch "potions-venom" (OSRS Wiki infobox ids, ascending = 4 to 1 doses): Anti-venom, Anti-venom+, Extended anti-venom+.
            "potions-venom" to
                listOf(12905, 12907, 12909, 12911, 12913, 12915, 12917, 12919, 29824, 29827, 29830, 29833).map { Spec(it, noted = true) },
            // Owner answer Q10: the Mimic casket (OSRS Wiki "Mimic" infobox id 23184, RuneLite gameval TRAIL_MIMIC_CASKET; untradeable, no note).
            "mimic-casket" to listOf(Spec(23184)),
            // Death's Domain (2026-09-26): the pictures Death's first-death explanation shows (OSRS Wiki "Death (NPC)" transcript
            // tboxes "Gravestone (unobtainable item, 1/2)" and "Death's Coffer (unobtainable item)"; RuneLite gameval ItemID 24418 /
            // 24524 "Gravestone", 24523 "Death's Coffer"). Display-only items: never given to a player.
            "deaths-office-pictures" to listOf(Spec(24418), Spec(24524), Spec(24523)),
            // Step 4 batch "potions-antifire" (owner answer Q8; OSRS Wiki infobox ids, most doses first): Extended antifire, Extended antifire
            // mix (2 doses), Super antifire mix (2), Extended super antifire, Extended super antifire mix (2). The OSRS "Super antifire potion"
            // is the 667 Super antifire (same-name rule: mapped to the main item, not imported).
            "potions-antifire" to
                listOf(11951, 11953, 11955, 11957, 11960, 11962, 21994, 21997, 22209, 22212, 22215, 22218, 22221, 22224).map { Spec(it, noted = true) },
            // Step 4 batch "potions-stamina" (OSRS Wiki infobox ids, ascending = most doses first): Stamina potion, Stamina mix (2 doses),
            // Extended stamina potion, Extreme energy potion, and the Amylase crystal ingredient.
            "potions-stamina" to
                (listOf(12625, 12627, 12629, 12631, 12633, 12635, 31638, 31641, 31644, 31647, 31614, 31617, 31620, 31623).map { Spec(it, noted = true) } +
                    listOf(Spec(12640))),
            // Step 4 batch "potions-brews" (OSRS Wiki infobox ids, ascending = most doses first): Ancient brew, Ancient mix (2 doses),
            // Forgotten brew, Armadyl brew, Menaphite remedy, Prayer regeneration potion, Surge potion, Goading potion.
            "potions-brews" to
                listOf(26340, 26342, 26344, 26346, 26350, 26353, 27629, 27632, 27635, 27638, 31650, 31653, 31656, 31659, 27202, 27205,
                    27208, 27211, 30125, 30128, 30131, 30134, 30875, 30878, 30881, 30884, 30137, 30140, 30143, 30146).map { Spec(it, noted = true) },
            // Step 4 batch "potions-skill" (OSRS Wiki infobox ids): Super fishing potion, Super hunter potion, Haemostatic dressing (4 doses),
            // Haemostatic poultice; hunter's mixes (2 doses) Sapphire glacialis, Snowy knight, Ruby harvest, Black warlock, Sunlight moth,
            // Moonlight moth; Sunlight / Moonlight moth items; Bottled dragonbreath (unpowered) and (powered).
            "potions-skill" to
                listOf(31602, 31605, 31608, 31611, 31626, 31629, 31632, 31635, 31590, 31593, 31596, 31599, 31587, 29180, 29198, 29183, 29201,
                    29186, 29204, 29189, 29207, 29192, 29210, 29195, 29213, 28890, 28893, 22999, 23002).map { Spec(it, noted = true) },
            // Step 4 batch "food-pk": OSRS PK food missing from the 667 definitions. Anglerfish uses its
            // upstream item and note definitions; the server-side healing rule lives in Food/Foods.
            "food-pk" to listOf(Spec(13441, noted = true)),
            // OSRS Looting bag closed/open state pair. The open state (22586) is a separate
            // cache item, not a bank-note variant.
            "looting-bag" to listOf(Spec(11941, noted = true), Spec(22586, noted = false)),
            // Step 4 casket sub-batch "casket-cosmetics": elite / master / Mimic reward wearables absent in 667 that have no item mechanics
            // (OSRS Wiki Reward casket (elite) / (master) / The Mimic drop tables; ids RuneLite gameval ItemID, noted = cert in the nested class).
            "casket-cosmetics" to
                listOf(12437, 23339, 23242, 23270, 12430, 20101, 20095, 20107, 20098, 20104, 20113, 19943, 12355, 20026, 12381, 12385, 12383, 12387,
                    19988, 20140, 20110, 19991, 20059, 19970, 19964, 19961, 19958, 19967, 12540, 20008, 23246, 23252, 12391, 20149, 23258, 23264, 23267,
                    23261, 20146, 20152, 20134, 20023, 20053, 19997, 20128, 20116, 19946, 20032, 12371, 19724, 20020, 19985, 19979, 19976, 19973, 19982,
                    20119, 19949, 12353, 20083, 20092, 20086, 20080, 20089, 12351, 12443, 12441, 20050, 20029, 20122, 19952, 19994, 23249, 12596, 23185,
                    20137, 20131, 12395, 12393, 23273, 12337, 20047, 20041, 20044, 20035, 20038, 20125, 19955, 23255)
                    .map { Spec(it, noted = true, rev667Params = casketCosmeticParams(it)) },
            // The six blessings were first applied with casket-cosmetics (tx-20260914-083647, 23600-23611) while isWearable still ignored
            // their "Equip" option: no wearable cursor opcodes and no items.yml equipment. They were removed through ItemTransactionTool
            // and re-imported here: Holy, Unholy, Peaceful, Honourable, War, Ancient blessing (ammo slot, +1 Prayer).
            "casket-blessings" to listOf(20220, 20223, 20226, 20229, 20232, 20235).map { Spec(it, noted = true) },
            // Casket sub-batch "casket-weapons-tools". Client params follow the 667 analogue of each OSRS combat style (ItemParamProbeTool
            // 2026-09-14): Magic shortbow 861 (bow), Rune longsword 1303 / scimitar 1333 (slash sword), Master wand 6914 (wand), Dragon hatchet
            // 6739 / Rune hatchet 1359 (axe, 770/771 tool skill + level), Dragon pickaxe 15259 / Rune pickaxe 1275, Rune 2h sword 1319, Rune
            // spear 1247, Rune hasta 1247/11377 (741 = 2), Dragon warhammer class 686 10 for the crush-only Blunt / Polestaff styles
            // (ADAPTED_TO_667: 667 has no polestaff or spade style set). Wield requirements from the wiki item pages: 3rd Age 65 Ranged /
            // Attack / Magic, 3rd Age axe and pickaxe 65 Attack (61 Woodcutting / Mining to use), gilded weapons and tools and the Katana 40
            // Attack (41 to use the tools), Dragon cane 60 Attack. SOURCE_GAP: Katana, Gilded spade and Dragon cane have no 667 render
            // analogue, so no 644 is set. Attack audio as the 667 analogue.
            "casket-weapons-tools" to
                listOf(
                    Spec(12424, noted = true, rev667Params = mapOf(686 to 16, 23 to 65, 749 to 4, 750 to 65), weaponType = 16, attackAudio = 2700), // 3rd Age bow
                    Spec(12426, noted = true, rev667Params = mapOf(644 to 1582, 686 to 6, 749 to 0, 750 to 65), weaponType = 6, attackAudio = 2500), // 3rd Age longsword
                    Spec(12422, noted = true, rev667Params = mapOf(644 to 1955, 686 to 1, 749 to 6, 750 to 65), weaponType = 1), // 3rd Age wand
                    Spec(20011, noted = true, rev667Params = mapOf(686 to 2, 687 to 1, 749 to 0, 750 to 65, 770 to 8, 771 to 61), weaponType = 2), // 3rd Age axe
                    Spec(20014, noted = true, rev667Params = mapOf(686 to 4, 687 to 1, 749 to 0, 750 to 65, 770 to 14, 771 to 61), weaponType = 4), // 3rd Age pickaxe
                    Spec(12389, noted = true, rev667Params = mapOf(644 to 1582, 686 to 6, 749 to 0, 750 to 40), weaponType = 6, attackAudio = 2500), // Gilded scimitar
                    Spec(20155, noted = true, rev667Params = mapOf(644 to 124, 686 to 7, 749 to 0, 750 to 40), weaponType = 7, attackAudio = 2503), // Gilded 2h sword
                    Spec(20158, noted = true, rev667Params = mapOf(644 to 28, 686 to 14, 749 to 0, 750 to 40), weaponType = 14), // Gilded spear
                    Spec(20161, noted = true, rev667Params = mapOf(644 to 28, 686 to 14, 741 to 2, 749 to 0, 750 to 40), weaponType = 14), // Gilded hasta
                    Spec(23279, noted = true, rev667Params = mapOf(686 to 2, 749 to 0, 750 to 40, 770 to 8, 771 to 41), weaponType = 2), // Gilded axe
                    Spec(23276, noted = true, rev667Params = mapOf(686 to 4, 749 to 0, 750 to 40, 770 to 14, 771 to 41), weaponType = 4, attackAudio = 2508), // Gilded pickaxe
                    Spec(23282, noted = true, rev667Params = mapOf(686 to 10), weaponType = 10), // Gilded spade
                    Spec(12357, noted = true, rev667Params = mapOf(686 to 6, 749 to 0, 750 to 40), weaponType = 6, attackAudio = 2500), // Katana
                    Spec(12373, noted = true, rev667Params = mapOf(686 to 10, 749 to 0, 750 to 60), weaponType = 10), // Dragon cane
                    Spec(12335, noted = true), // Briefcase (shield slot, no stats)
                ),
            // Casket sub-batch "casket-ornaments": the elite / master ornament kits, their ornamented items (OSRS Wiki: untradeable,
            // "gives no additional bonuses", Dismantle returns base + kit) and the Dragon kiteshield the kiteshield kit needs (absent in 667;
            // "requires 60 Defence"). Ornamented client params copy the 667 base item (ItemParamProbeTool: godswords 644 1579 / 686 7 /
            // 687 1 / 75 Attack, Dragon scimitar 644 1928 / 686 6 / 687 1 / 743 73 / 60 Attack, Dragon sq shield 743 67 / 60 Defence,
            // dragon armour 60 Defence, Dragon defender none - two requirements, server-side). Only the tradeable kits and Dragon kiteshield
            // are noted: the ornamented items are untradeable (the importer notes no untradeable item, as OSRS banks cannot note them).
            "casket-ornaments" to
                listOf(20068, 20071, 20074, 20077, 12534, 12536, 12538, 12532, 22239, 22236, 20143, 20002).map { Spec(it, noted = true) } +
                    listOf(20368, 20370, 20372, 20374).map { Spec(it, rev667Params = mapOf(644 to 1579, 686 to 7, 687 to 1, 749 to 0, 750 to 75), weaponType = 7, attackAudio = 3846) } +
                    listOf(
                        Spec(20000, rev667Params = mapOf(644 to 1928, 686 to 6, 687 to 1, 743 to 73, 749 to 0, 750 to 60), weaponType = 6, attackAudio = 2500), // Dragon scimitar (or)
                        Spec(19722, rev667Params = mapOf(749 to 1, 750 to 60)), // Dragon defender (t): OSRS Wiki "requires level 60 Defence to equip"
                        Spec(12414, rev667Params = mapOf(749 to 1, 750 to 60)), // Dragon chainbody (g)
                        Spec(12415, rev667Params = mapOf(749 to 1, 750 to 60)), // Dragon platelegs (g)
                        Spec(12416, rev667Params = mapOf(749 to 1, 750 to 60)), // Dragon plateskirt (g)
                        Spec(12417, rev667Params = mapOf(749 to 1, 750 to 60)), // Dragon full helm (g)
                        Spec(12418, rev667Params = mapOf(743 to 67, 749 to 1, 750 to 60)), // Dragon sq shield (g)
                        Spec(21895, noted = true, rev667Params = mapOf(749 to 1, 750 to 60)), // Dragon kiteshield
                        Spec(22244, rev667Params = mapOf(749 to 1, 750 to 60)), // Dragon kiteshield (g)
                        Spec(22242, rev667Params = mapOf(749 to 1, 750 to 60)), // Dragon platebody (g)
                    ),
            // Casket sub-batch "casket-teleports": the Treasure Trail teleport scrolls (stackable, "Teleport", no noted variants upstream):
            // Digsite, Feldip hills, Lunar isle, Mort'ton, Pest control, Piscatoris, Iorwerth camp, Mos le'harmless, Lumberyard.
            "casket-teleports" to listOf(12403, 12404, 12405, 12406, 12407, 12408, 12410, 12411, 12642).map { Spec(it) },
            // OSRS cache 2686: Wilderness crabs tablet and Revenant cave scroll; both stack without notes.
            "wildy-teleports" to listOf(Spec(24251), Spec(21802)),
            // Casket sub-batch "casket-misc": cosmetic rewards without stats (OSRS Wiki). Ale of the gods: weapon slot, "combatstyle =
            // Unarmed", speed 4 - 667 WeaponType.NONE (0), no style-set param (ADAPTED); its sway render has no 667 analogue (SOURCE_GAP, no
            // 644). Ring of coins / Ring of nature: ring slot; the transformation into a coin pile / bush needs NPC appearance data that
            // this importer set cannot bring in (BLOCKED), so they import as wearables only.
            "casket-misc" to
                listOf(
                    Spec(20056, noted = true, weaponType = 0), // Ale of the gods
                    Spec(20017, noted = true), // Ring of coins
                    Spec(20005, noted = true), // Ring of nature
                ),
            // RCV-012 decision 3b: Wilderness loot keys (OSRS Wiki "Loot key": tradeable No, noteable No, options Check/Destroy,
            // ids 26651-26655).
            "lootkeys" to listOf(26651, 26652, 26653, 26654, 26655).map { Spec(it) },
            // Owner 2026-09-19 (exact OSRS Deadman breaches): the breach drops this server lacks - Chitin 29643 (dropped noted) and the
            // Trinkets of fairies 28564, avarice 33044, undead 28570 and fortuity (inactive) 33047 (OSRS Wiki infobox ids).
            // Owner 2026-09-19 ("mixed hide, the god book we don't have, the shadow ring, burning amulet"): OSRS Wiki infobox ids -
            // Mixed hide top 29280 / legs 29283 / boots 29286 / cape 29289 (top: 60 Ranged + 50 Defence, the other three no
            // requirement), Book of Darkness 12612 (Zaros god book; the six damaged books and the Ancient pages are already 667
            // items), Ring of shadows charged 28327 / uncharged 28329 (Desert Treasure II reward, untradeable), Burning amulet
            // 21166 (5) / 21169 (4) / 21171 (3) / 21173 (2) / 21175 (1), Spiked manacles 23389.
            "owner0919" to
                listOf(
                    Spec(29280, noted = true, rev667Params = mapOf(749 to 4, 750 to 60, 751 to 1, 752 to 50)), // Mixed hide top
                    Spec(29283, noted = true), // Mixed hide legs
                    Spec(29286, noted = true), // Mixed hide boots
                    Spec(29289, noted = true), // Mixed hide cape
                    Spec(12612), // Book of Darkness (untradeable, not noteable)
                    // Worn "Check" (OSRS worn option 456) -> 667 worn option 528; the five realm teleports have no destination here.
                    Spec(28327, rev667StringParams = mapOf(528 to "Check")), // Ring of shadows (charged)
                    Spec(28329), // Ring of shadows (uncharged)
                    // Worn menu: OSRS worn options 451-453 "Chaos Temple" / "Bandit Camp" / "Lava Maze" -> 667 worn options 528-530.
                    Spec(21166, rev667StringParams = burningAmuletWornOptions()), // Burning amulet (5)
                    Spec(21169, rev667StringParams = burningAmuletWornOptions()), // Burning amulet (4)
                    Spec(21171, rev667StringParams = burningAmuletWornOptions()), // Burning amulet (3)
                    Spec(21173, rev667StringParams = burningAmuletWornOptions()), // Burning amulet (2)
                    Spec(21175, rev667StringParams = burningAmuletWornOptions()), // Burning amulet (1)
                    Spec(23389, noted = true), // Spiked manacles
                ),
            "deadman-breach" to listOf(Spec(29643, noted = true), Spec(28564), Spec(33044), Spec(28570), Spec(33047)),
            // Owner 2026-09-29 ("Marlin, Dark crab, Bluefin, Halibut - we must have them", "the Ultor ring too", Colossal blade): ids
            // from RuneLite gameval ItemID (cooked fish), OSRS Wiki infoboxes. Colossal blade: two-handed sword, 60 Attack, speed 6,
            // no special - the 667 Rune 2h sword class as for the Gilded 2h sword (644 124, 686 7, weapon type 7, audio 2503).
            // The Ursine chainmace / Accursed sceptre components (gameval WBR_CALLISTO_CLAWS 27667, WBR_VETION_SKULL 27673): "Viggora's
            // chainmace (u) and Claws of Callisto" (85 Smithing), "Thammaron's sceptre (u) with the Skull of Vet'ion" (85 Crafting).
            "owner0929b" to listOf(Spec(27667, noted = true), Spec(27673, noted = true)),
            // Serpentine visage 12927 ("charged with a chisel on a serpentine visage", 52 Crafting) and Basilisk jaw 24268 (the Neitiznot
            // faceguard's component) - gameval ItemID.
            "owner0929c" to listOf(Spec(12927, noted = true), Spec(24268, noted = true)),
            // Owner A31 2026-10-11: Amulet of glory(6) does not exist in the 667 cache (11976/11978 are scabarite notes there) - the
            // OSRS item (RuneLite gameval AMULET_OF_GLORY6 11978) and glory(5) 11976, the charge it becomes after one teleport (OSRS
            // 6 -> 5 -> 4), both with noted forms; no wield requirement upstream, no client params.
            "glory6" to listOf(Spec(11978, noted = true), Spec(11976, noted = true)),
            // O26 PROJECT48 23-11: the Fountain of Rune charges dragonstone jewellery to 6 (ring of wealth 5) - wiki 'Fountain of Rune',
            // 'Skills necklace', 'Combat bracelet', 'Ring of wealth'. None of these charges exist in the 667 cache: OSRS gameval
            // AMULET_OF_GLORY_TRIMMED6/5 11964/11966, SKILLS_NECKLACE6/5 11968/11970, COMBAT_BRACELET6/5 11972/11974, RING_OF_WEALTH5 11980.
            "fountain-of-rune-jewellery" to listOf(
                Spec(11964, noted = true), Spec(11966, noted = true), Spec(11968, noted = true), Spec(11970, noted = true),
                Spec(11972, noted = true), Spec(11974, noted = true), Spec(11980, noted = true),
            ),
            "owner0929" to
                listOf(
                    Spec(11936, noted = true), // Dark crab
                    Spec(32352, noted = true), // Marlin
                    Spec(32344, noted = true), // Bluefin
                    Spec(32336, noted = true), // Halibut
                    Spec(28307), // Ultor ring (untradeable)
                    // Owner 2026-09-29 ("the colossal blade has its own attack animation"): the wiki gives it the Barrelchest anchor attack
                    // sound and its walk GIF drags the blade one-handed like the anchor, so it takes the anchor's render set 985 (667
                    // Barrelchest anchor 10887: 644 985) with the 2h-sword styles.
                    Spec(27021, rev667Params = mapOf(644 to 985, 686 to 7, 749 to 0, 750 to 60), weaponType = 7, attackAudio = 3454), // Colossal blade: brain_anchor_attack (OSRS Wiki: anchor sounds since 15 June 2022; owner C2 2026-10-11)
                    // Second round (owner answers 2026-09-29): Bellator 28316, Brimstone 22975, Neitiznot faceguard 24271, Serpentine
                    // helm uncharged 12929 / charged 12931, Amulet of the damned (full) 12851 / used 12853; blighted supplies (manta ray
                    // 24589, anglerfish 24592, karambwan 24595, super restore 24598/24601/24603/24605) - RuneLite gameval ItemID.
                    Spec(28316), // Bellator ring
                    Spec(22975, noted = true), // Brimstone ring
                    Spec(24271, noted = true), // Neitiznot faceguard
                    Spec(12929, noted = true), // Serpentine helm (uncharged)
                    Spec(12931), // Serpentine helm
                    Spec(12851, noted = true), // Amulet of the damned (full)
                    Spec(12853), // Amulet of the damned (used)
                    Spec(24589, noted = true), // Blighted manta ray
                    Spec(24592, noted = true), // Blighted anglerfish
                    Spec(24595, noted = true), // Blighted karambwan
                    Spec(24598, noted = true), // Blighted super restore(4)
                    Spec(24601, noted = true), // Blighted super restore(3)
                    Spec(24603, noted = true), // Blighted super restore(2)
                    Spec(24605, noted = true), // Blighted super restore(1)
                    // Revenant weapons (OSRS Wiki item pages, gameval WILD_CAVE_*): chainmaces in the 667 Dragon mace class (686 8, weapon
                    // type 8, speed 4; Viggora's 60 / Ursine 70 Attack, Ursine has a special); sceptres in the powered-staff class of the
                    // tridents (staffParams; Thammaron's 60 / Accursed 70 Magic), "(a)" = the autocasting variant reached with "Swap".
                    Spec(22542, noted = true, rev667Params = mapOf(686 to 8, 749 to 0, 750 to 60), weaponType = 8), // Viggora's chainmace (u)
                    Spec(22545, rev667Params = mapOf(686 to 8, 749 to 0, 750 to 60), weaponType = 8), // Viggora's chainmace
                    Spec(27657, noted = true, rev667Params = mapOf(686 to 8, 687 to 1, 749 to 0, 750 to 70), weaponType = 8), // Ursine chainmace (u)
                    Spec(27660, rev667Params = mapOf(686 to 8, 687 to 1, 749 to 0, 750 to 70), weaponType = 8), // Ursine chainmace
                    Spec(22552, noted = true, rev667Params = staffParams(60), weaponType = 1), // Thammaron's sceptre (u)
                    Spec(22555, rev667Params = staffParams(60), weaponType = 1), // Thammaron's sceptre
                    Spec(27785, rev667Params = staffParams(60), weaponType = 1), // Thammaron's sceptre (au)
                    Spec(27788, rev667Params = staffParams(60), weaponType = 1), // Thammaron's sceptre (a)
                    Spec(27662, noted = true, rev667Params = staffParams(70) + (687 to 1), weaponType = 1), // Accursed sceptre (u)
                    Spec(27665, rev667Params = staffParams(70) + (687 to 1), weaponType = 1), // Accursed sceptre
                    Spec(27676, rev667Params = staffParams(70) + (687 to 1), weaponType = 1), // Accursed sceptre (au)
                    Spec(27679, rev667Params = staffParams(70) + (687 to 1), weaponType = 1), // Accursed sceptre (a)
                ),
            // Owner 2026-09-23 ("We need the from Deadman's skull it needs to have the option Breach check"): OSRS Wiki "Deadman's
            // skull" id 33065 - options Shop, Unlocks, Swap, Breach Check, Destroy; untradeable, not bankable.
            "deadman-skull" to listOf(Spec(33065)),
            // DONATOR-WAPENS-CHECK punt 09 (owner 03-12 'doen we in de nachtrun'): OSRS Wiki "The dogsword (Deadman Mode)" id 33038 -
            // 2h Sword, 60 Attack, tradeable + noteable, speed 6; client params = the 667 godsword class (Armadyl godsword 11694:
            // 644 1579, 686 7, 687 1 special bar, 749 0) with 750 = its 60 Attack.
            "dogsword" to listOf(Spec(33038, noted = true, rev667Params = mapOf(644 to 1579, 686 to 7, 687 to 1, 749 to 0, 750 to 60), weaponType = 7)),
            // N190 (owner 2026-10-22): the Quartermaster sells a "Rune pouch note" at its OSRS GE price (OSRS Wiki "Rune pouch note",
            // id 24587: tradeable, "Use it on a banker to receive a rune pouch") instead of a 10,000-coin rune pouch.
            "rune-pouch-note" to listOf(Spec(24587)),
            // N98 (owner VRAGEN 29 = C, 2026-10-17): Rigour needs a Dexterous prayer scroll, Augury an Arcane prayer scroll (OSRS Wiki:
            // ids 21034 / 21079, "Read" once to unlock); drops of breach monsters (1/200) and the Deadman's chest (1/10), owner 10-22.
            "prayer-scrolls" to listOf(Spec(21034), Spec(21079)),
            // SPELER-20261210-9/04 (owner 2026-12-10): the Deadeye and Mystic vigour prayer scrolls ("Read" once, untradeable).
            "prayer-scrolls-2" to listOf(Spec(30626), Spec(30627)),
            // Owner 2026-09-26 (death rework): the rune pouch becomes Trouver-lockable - OSRS Wiki "Rune pouch (l)" 24416 and "Divine rune
            // pouch (l)" 27509 (untradeable; a locked pouch keeps the empty pouch on a PvP death, its runes go to the killer).
            "rune-pouch-locked" to listOf(Spec(24416), Spec(27509)),
            // Owner 2026-09-24 ("Importeer Adamant Seeds ... zorg voor correcte werking!"): OSRS Wiki "Adamant seeds" id 29458 -
            // options Plant/Drop, stackable, tradeable, not noteable; planting handled with the Mithril seeds in FlowerSeeds.
            "adamant-seeds" to listOf(Spec(29458)),
            // KQ-PRINCESS-JAR-IMPORT (nachtrun 20-12): boss jars missing here - OSRS Wiki "Jar of sand" 12885 (Kalphite Queen 1/2,000) and
            // "Jar of spirits" 25521 (Corporeal Beast 1/1,000); both tradeable, a note is taken when upstream has one (runelite gameval ItemID).
            // DROPS-ASHES-REST-1712 (22-12): OSRS Fiendish ashes 25766 and Malicious ashes 25772 (tradeable, noteable).
            "demonic-ashes" to listOf(Spec(25766, noted = true), Spec(25772, noted = true)),
            // QUEST-LAMP (owner 22-12): Deadman: Armageddon's generic "Quest lamp". OSRS renamed 28551 to "Fremennik quest lamp" later, so this
            // one comes from the Aug 2024 cache (RSPS_OSRS_SOURCE_CACHE=import-source/openrs2-1884/extract/cache) under its own identity.
            "quest-lamp" to listOf(Spec(28551, identity = "deadman_quest_lamp_2024")),
            // STORE-ITEMS-2912 (owner 29-12): the look of his ten picks for the 78 Store, own items on OSRS models; what they do is decided later.
            "store-items" to listOf(
                storeItem(26260, "poison", "Deadman's Poison", listOf("Drink")),
                storeItem(26260, "gold", "Deadman's Gold", listOf("Drink"), STORE_GOLD),
                storeItem(26260, "blood", "Deadman's Blood", listOf("Drink"), STORE_BLOOD),
                storeItem(9656, "diary", "Deadman's Diary", listOf("Read")),
                storeItem(29531, "brew", "Deadman's Brew", listOf("Drink"), lift = false),
                storeItem(13302, "key", "Deadman Key", emptyList(), STORE_KEY),
                storeItem(13302, "fortune_key", "Deadman's Fortune Key", emptyList(), STORE_FORTUNE_KEY),
                storeItem(28098, "rich_crate", "Dead Rich Crate", listOf("Open", "Rewards"), skull = 1.5),
                // White skull (owner 29-12 "wit"): its own black one is lost on the dark lid of an icon.
                storeItem(28092, "death_crate", "Death Crate", listOf("Open", "Rewards"), mapOf(103 to 100), skull = 1.5),
                storeItem(27622, "cold_chest", "Dead Cold Chest", listOf("Open", "Rewards")),
            ),
            // Deadman: Annihilation's storyline lamps: Fremennik, Elf, Gnome, Mahjarrat 1, Kharidian, Myreque, Dragonkin, Mahjarrat 2 (2686).
            "storyline-lamps" to listOf(28551, 28552, 28553, 28554, 33004, 33005, 33006, 33007).map { Spec(it) },
            // DONOR-2312-BAZEN-KLEIN (owner 23-12): the drops of Zulrah, Vorkath, Cerberus and Kraken that are missing here (RuneLite gameval ItemID):
            // jar of swamp 12936, Zul-andra teleport 12938, tanzanite/magma mutagen 13200/13201, shark lure 30900; dragon bolts (unf) already exist (22435);
            // skeletal visage 22006, jar of decay 22106, dragonbone necklace 22111, wrath talisman 22118, superior dragon bones 22124;
            // smouldering stone 13233, jar of souls 13245, key master teleport 13249; jar of dirt 12007.
            "bosses-1" to
                listOf(12936, 12938, 13200, 13201, 22006, 22106, 22111, 22118, 22124, 13233, 13245, 13249, 12007).map { Spec(it, noted = true) } + Spec(30900),
            // DONOR-2312-BAZEN-KLEIN (owner 23-12): Abyssal Sire: unsired 13273, bludgeon pieces 13274-13276, jar of miasma 13277, the
            // Overseer's book 13279; Grotesque Guardians: brittle key 21724, granite dust 21726, granite cannonball 21728, black tourmaline core
            // 21730, granite gloves 21736, granite ring 21739, jar of stone 21745; jar of smoke 25524 (RuneLite gameval ItemID).
            "bosses-2" to
                listOf(13273, 13277, 21726, 21728, 21730, 21736, 21739, 21745, 25524).map { Spec(it, noted = true) } +
                listOf(13274, 13275, 13276, 13279, 21724).map { Spec(it) },
            // DONOR-2312-BAZEN-KLEIN (owner 23-12): Obor: giant key 20754, hill giant club 20756; Bryophyta: mossy key 22374, her essence
            // 22372, Bryophyta's staff (uncharged) 22368 and charged 22370 (RuneLite gameval ItemID).
            // Restlijst 25-12: the club = two-handed Blunt (40 Attack), carried on the shoulder like a 2h sword (644 = 124); the staff = Staff (30 Attack + 30 Magic): without these
            // params the client showed no requirements, no combat styles and the bare-hand stance.
            "bosses-3" to
                listOf(
                    Spec(20756, noted = true, rev667Params = mapOf(644 to 124, 686 to 10, 687 to 1, 749 to 0, 750 to 40), weaponType = 10, attackAudio = 2504),
                    Spec(22372, noted = true),
                    Spec(22368, noted = true, rev667Params = mapOf(644 to 28, 686 to 1, 749 to 6, 750 to 30, 751 to 0, 752 to 30), weaponType = 1, attackAudio = 2555),
                    Spec(20754), Spec(22374),
                    Spec(22370, rev667Params = mapOf(644 to 28, 686 to 1, 749 to 6, 750 to 30, 751 to 0, 752 to 30), weaponType = 1, attackAudio = 2555),
                ),
            // DONOR-2312-BAZEN-KLEIN (owner 23-12): Dragon metal slice 22100 (adamant dragon) and lump 22103 (rune dragon).
            "bosses-4" to listOf(Spec(22100, noted = true), Spec(22103, noted = true)),
            "boss-jars" to listOf(Spec(12885, noted = true), Spec(25521, noted = true)),
            // N522 bundle 1: OSRS Wiki "Fedora" id 11990 (Crazy archaeologist drop 1/128, head slot, tradeable, noteable).
            "wildy-bosses-1" to listOf(Spec(11990, noted = true)),
            // N522 bundle 3b: OSRS revenant drops that are missing here - OSRS Wiki ids Bracelet of ethereum 21816 / (uncharged) 21817,
            // Amulet of avarice 22557, Ancient crystal 21804 (all tradeable and noteable).
            "rev-caves" to listOf(Spec(21816, noted = true), Spec(21817, noted = true), Spec(22557, noted = true), Spec(21804, noted = true)),
            // Owner 2026-09-19 ("fix everything" - Chitin's use): OSRS Wiki "Blighted overload" ids 29631 (4) / 29634 (3) / 29637 (2)
            // / 29640 (1), noteable, tradeable; drink/mix handled in mechanics/pvp/breach/blighted_overload.plugin.kts.
            "blighted-overload" to listOf(Spec(29631, noted = true), Spec(29634, noted = true), Spec(29637, noted = true), Spec(29640, noted = true)),
            // N522 nachtrun deel 3: Larran's key (OSRS Wiki infobox id 23490, stackable, not noteable) - Krystilia's Wilderness Slayer key.
            // Nachtrun 27-11 (CONSTRUCTION-99 C7): the Mahogany Homes reward shop - Carpenter's helmet/shirt/trousers/boots, Amy's saw
            // (weapon slot, OSRS Wiki infobox), plank sack, supply crate. Untradeable, not noteable.
            // DIARIES-OSRS D3: Kandarin headgear 1-4 (13137-13140, head) and Western banner 1-4 (13141-13144, OSRS Wiki: weapon slot,
            // Polestaff style, speed 5 = the staff settings of 1381: weapon type 1, render 28, style interface 1).
            "diaries" to listOf(Spec(13137), Spec(13138), Spec(13139), Spec(13140)) +
                (13141..13144).map { Spec(it, rev667Params = mapOf(644 to 28, 686 to 1), weaponType = 1, attackAudio = 2555) },
            // DIARIES-OSRS D5 (27-11): Morytania legs 1-4 (13112-13115, legs) and Desert amulet 1-4 (13133-13136, neck) - no 667 item exists.
            "diaries-2" to (13112..13115).map { Spec(it) } + (13133..13136).map { Spec(it) },
            "mahogany-homes" to listOf(Spec(24872), Spec(24874), Spec(24876), Spec(24878), Spec(24880, rev667Params = mapOf(686 to 5), weaponType = 5), Spec(24882), Spec(24884)),
            "larran" to listOf(Spec(23490)),
            // N522 2e: the Slayer Rewards box icons (OSRS dbtable 117 column 2) that have no 667 item of the same look - display only
            // (SlayerRewardsInterfaceImportTool.ICON_IMPORTS: 24641-24648; 23493 is the Larran's key count look already at 24636).
            "slayer-reward-icons" to listOf(4455, 3851, 3064, 6784, 1648, 11844, 1667, 11634).map { Spec(it) },
            // INTERFACES-OSRS-GROOTTE/42 (09-12): the rest of the Slayer Rewards catalogue in the OSRS window - the icons with no 667 item
            // of the same look: Seeing Red 4761 (barrows_interface_ahrim, nameless in 667), Hot Stuff 3903 (cert_reinit; 667 3903 =
            // Picture), Actual Vampyre Slayer / More at Stake 24708 (slayerguide_vampyre, past the 667 range).
            "slayer-reward-icons-2" to listOf(4761, 3903, 24708).map { Spec(it) },
            // SPELER-20261224-32 (owner 24-12 'in alle interfaces van construction wordt er geen voorbeeld getoond'): the OSRS icon objects
            // of the Furniture Creation Menu for the Achievement Gallery and Superior Garden pieces (20617-20652: altars, adventure
            // logs, jewellery boxes, displays, quest list, spirit tree / fairy ring, topiary, pools, themes, fences, benches) and the
            // Obelisk 21788 - display only; PohBuildUi.iconOf finds them by the piece's name.
            "poh-menu-icons" to ((20617..20652) + 21788).map { Spec(it) },
            // N570: Krystilia's other 'unusual loot' - Slayer's enchantment 21257 (stackable, tradeable) and Slayer's staff (e) 21255
            // (untradeable; OSRS Wiki: 75 Magic + 55 Slayer, the Slayer's staff 4170 client params with 752 = 75, weapon type and attack
            // sound of 4170 in items.yml).
            "slayers-enchantment" to listOf(
                Spec(21257),
                Spec(21255, rev667Params = mapOf(644 to 28, 686 to 1, 749 to 18, 750 to 55, 751 to 6, 752 to 75), weaponType = 1, attackAudio = 2555,
                    rev667StringParams = mapOf(528 to "Check")),
            ),
            "deadstaves" to
                listOf(
                    Spec(11791, noted = true, rev667Params = deadStaffParams()), // Staff of the dead
                    Spec(12902, noted = true, rev667Params = deadStaffParams()), // Toxic staff (uncharged)
                    Spec(12904, rev667Params = deadStaffParams(), rev667StringParams = mapOf(528 to "Check")), // Toxic staff of the dead
                ),
            // Blighted sacks (owner addition 2026-09-14): stackable, tradeable consumables without inventory options upstream;
            // they replace the runes of the spells named on their wiki pages (MagicSpells). No client params.
            "blightedsacks" to
                listOf(
                    Spec(24607), // Blighted ancient ice sack
                    Spec(24613), // Blighted entangle sack
                    Spec(24615), // Blighted teleport spell sack
                    Spec(24621), // Blighted vengeance sack
                ),
            // Demonbane melee (OSRS import run 2026-09-17, OSRS Wiki item pages): client class of the 667 Darklight 6746
            // (686 = 6 slash-sword style set, 687 = 1 special bar; ItemParamProbeTool 2026-09-17) and the 667 Dragon claws 14484
            // (686 = 9 claw style set, 687 = 1). Weapon types as items.yml for those two (6 / 9). Wield requirements from the
            // item pages: Arclight 75 Attack, Emberlight 77 Attack, Burning claws 60 Attack.
            "demonbane" to
                listOf(
                    Spec(19675, rev667Params = mapOf(686 to 6, 687 to 1, 749 to 0, 750 to 75), weaponType = 6, rev667StringParams = mapOf(528 to "Check")), // Arclight
                    Spec(30305, rev667Params = mapOf(686 to 6, 687 to 1, 749 to 0, 750 to 75), weaponType = 6, rev667StringParams = mapOf(528 to "Check")), // Arclight (inactive)
                    Spec(19677, noted = true), // Ancient shard
                    Spec(29589, rev667Params = mapOf(686 to 6, 687 to 1, 749 to 0, 750 to 77), weaponType = 6), // Emberlight
                    Spec(29577, noted = true, rev667Params = mapOf(686 to 9, 687 to 1, 749 to 0, 750 to 60), weaponType = 9), // Burning claws
                    Spec(29574, noted = true), // Burning claw
                ),
            // Runes and rune storage (OSRS import run 2026-09-17, OSRS Wiki item pages): wrath and aether runes, aether catalyst,
            // rune pouch, divine rune pouch, thread of Elidinis, and the combination battlestaves missing from 667 (smoke, mist, dust
            // and their mystic staves). Staves use the client class of the imported Mystic smoke staff (667 Lava battlestaff class:
            // 644 = 28 render, 686 = 1 staff styles, Magic + Attack requirement pair), weapon type 1 and staff audio 2555 as items.yml
            // 3053/3054. Levels: battlestaves 30 Attack + 30 Magic, mystic staves 40 + 40 (upstream params 434-437, checked in the plan).
            "runes" to
                listOf(
                    Spec(21880), // Wrath rune
                    Spec(30843), // Aether rune (removed from the game again 2026-09-24, RemovedItems; the ids stay allocated)
                    Spec(30771), // Aether catalyst (removed 2026-09-24, as above)
                    Spec(12791), // Rune pouch
                    Spec(27281), // Divine rune pouch
                    Spec(27279), // Thread of Elidinis
                    Spec(11998, noted = true, rev667Params = mapOf(644 to 28, 686 to 1, 749 to 6, 750 to 30, 751 to 0, 752 to 30), weaponType = 1, attackAudio = 2555), // Smoke battlestaff
                    Spec(20730, noted = true, rev667Params = mapOf(644 to 28, 686 to 1, 749 to 6, 750 to 30, 751 to 0, 752 to 30), weaponType = 1, attackAudio = 2555), // Mist battlestaff
                    Spec(20733, noted = true, rev667Params = mapOf(644 to 28, 686 to 1, 749 to 6, 750 to 40, 751 to 0, 752 to 40), weaponType = 1, attackAudio = 2555), // Mystic mist staff
                    Spec(20736, noted = true, rev667Params = mapOf(644 to 28, 686 to 1, 749 to 6, 750 to 30, 751 to 0, 752 to 30), weaponType = 1, attackAudio = 2555), // Dust battlestaff
                    Spec(20739, noted = true, rev667Params = mapOf(644 to 28, 686 to 1, 749 to 6, 750 to 40, 751 to 0, 752 to 40), weaponType = 1, attackAudio = 2555), // Mystic dust staff
                ),
            // Ornament kits whose base item exists on this server (OSRS import run 2026-09-17, diff of OSRS Wiki "Category:Ornament kits"
            // against items.yml). Each ornamented item copies the client params, weapon type and attack audio of its 667 base item
            // (ItemParamProbeTool 2026-09-17: Dragon boots 11732, Tzhaar-ket-om 6528, Rune scimitar 1333, Abyssal whip 4151, Lava
            // battlestaff 3053, Steam battlestaff 11736, Mystic steam staff 11738; Berserker necklace 11128 and Rune defender 8850 carry none).
            "kits" to
                listOf(
                    Spec(22231, noted = true), // Dragon boots ornament kit
                    Spec(22234, rev667Params = mapOf(749 to 1, 750 to 60)), // Dragon boots (g)
                    Spec(23237, noted = true), // Berserker necklace ornament kit
                    Spec(23240), // Berserker necklace (or)
                    Spec(23227, noted = true), // Rune defender ornament kit
                    Spec(23230), // Rune defender (t)
                    Spec(23232, noted = true), // Tzhaar-ket-om ornament kit
                    Spec(23235, rev667Params = mapOf(644 to 27, 686 to 10, 749 to 2, 750 to 60), weaponType = 10, attackAudio = 2520), // Tzhaar-ket-om (t)
                    Spec(23321, noted = true), // Rune scimitar ornament kit (guthix)
                    Spec(23324, noted = true), // Rune scimitar ornament kit (saradomin)
                    Spec(23327, noted = true), // Rune scimitar ornament kit (zamorak)
                    Spec(23330, rev667Params = mapOf(644 to 1582, 686 to 6, 749 to 0, 750 to 40), weaponType = 6, attackAudio = 2500), // Rune scimitar (guthix)
                    Spec(23332, rev667Params = mapOf(644 to 1582, 686 to 6, 749 to 0, 750 to 40), weaponType = 6, attackAudio = 2500), // Rune scimitar (saradomin)
                    Spec(23334, rev667Params = mapOf(644 to 1582, 686 to 6, 749 to 0, 750 to 40), weaponType = 6, attackAudio = 2500), // Rune scimitar (zamorak)
                    Spec(12769, noted = true), // Frozen whip mix
                    Spec(12771, noted = true), // Volcanic whip mix
                    Spec(12774, rev667Params = mapOf(644 to 1578, 686 to 11, 687 to 1, 749 to 0, 750 to 70), weaponType = 11), // Frozen abyssal whip
                    Spec(12773, rev667Params = mapOf(644 to 1578, 686 to 11, 687 to 1, 749 to 0, 750 to 70), weaponType = 11), // Volcanic abyssal whip
                    Spec(21202, noted = true), // Lava staff upgrade kit
                    Spec(21198, rev667Params = mapOf(644 to 28, 686 to 1, 749 to 6, 750 to 30, 751 to 0, 752 to 30), weaponType = 1, attackAudio = 2555), // Lava battlestaff (or)
                    Spec(12798, noted = true), // Steam staff upgrade kit
                    Spec(12795, rev667Params = mapOf(644 to 28, 686 to 1, 749 to 0, 750 to 30, 751 to 6, 752 to 30), weaponType = 1, attackAudio = 2555), // Steam battlestaff (or)
                    Spec(12796, rev667Params = mapOf(644 to 28, 686 to 1, 749 to 0, 750 to 40, 751 to 6, 752 to 40), weaponType = 1, attackAudio = 2555), // Mystic steam staff (or)
                ),
            // Kits 2 (OSRS import run 2026-09-17): dark bow paints and the painted dark bows (client class of the 667 Dark bow 11235: 23/749/750
            // 60 Ranged, 644 = 303, 686 = 16, 687 = 1; weapon type 16, attack audio 3731), dragon pickaxe upgrade kit / Zalcano shard and both
            // Dragon pickaxe (or) (class of the 667 Dragon pickaxe 15259: 686 = 4, 687 = 1, 749/750 60 Attack, 770/771 = 14/61 Mining; weapon type 4).
            // Breach emblem (owner 2026-09-23): OSRS Wiki "Archaic emblem" - "Tier 5 emblems are also guaranteed from breach monsters
            // if you are eligible for loot and have also dealt 250 or more damage". Tier 5 (12751) has no noted form upstream.
            // Breach Trader stock (owner 2026-09-23 "doe ... de rest"): the five OSRS halos the Annihilation shop sells that this
            // server lacked (OSRS Wiki item pages: 24192 Armadyl, 24195 Bandos, 24198 Seren, 24201 Ancient, 24204 Brassica; head slot,
            // untradeable, +11/+12/+10/+11/-1 defence, +3 prayer).
            "halos" to
                listOf(
                    Spec(24192), // Armadyl halo
                    Spec(24195), // Bandos halo
                    Spec(24198), // Seren halo
                    Spec(24201), // Ancient halo
                    Spec(24204), // Brassica halo
                ),
            "emblems" to
                listOf(
                    Spec(12751), // Archaic emblem (tier 5)
                ),
            // Owner 2026-09-26 (new-player foundation): the Deadman Mode starter chest the intro will hand out. OSRS Wiki
            // "Deadman starter pack": item 22330, untradeable; its contents are data/cfg/new_player.yml starter_chest.
            "starter-pack" to
                listOf(
                    Spec(22330), // Deadman starter pack
                ),
            "kits2" to
                listOf(
                    Spec(12757, noted = true), // Blue dark bow paint
                    Spec(12759, noted = true), // Green dark bow paint
                    Spec(12761, noted = true), // Yellow dark bow paint
                    Spec(12763, noted = true), // White dark bow paint
                    Spec(12765, rev667Params = mapOf(23 to 60, 644 to 303, 686 to 16, 687 to 1, 749 to 4, 750 to 60), weaponType = 16, attackAudio = 3731), // Dark bow (green)
                    Spec(12766, rev667Params = mapOf(23 to 60, 644 to 303, 686 to 16, 687 to 1, 749 to 4, 750 to 60), weaponType = 16, attackAudio = 3731), // Dark bow (blue)
                    Spec(12767, rev667Params = mapOf(23 to 60, 644 to 303, 686 to 16, 687 to 1, 749 to 4, 750 to 60), weaponType = 16, attackAudio = 3731), // Dark bow (yellow)
                    Spec(12768, rev667Params = mapOf(23 to 60, 644 to 303, 686 to 16, 687 to 1, 749 to 4, 750 to 60), weaponType = 16, attackAudio = 3731), // Dark bow (white)
                    Spec(12800, noted = true), // Dragon pickaxe upgrade kit
                    Spec(12797, rev667Params = mapOf(686 to 4, 687 to 1, 749 to 0, 750 to 60, 770 to 14, 771 to 61), weaponType = 4), // Dragon pickaxe (or) (upgrade kit)
                    Spec(23908, noted = true), // Zalcano shard
                    Spec(23677, rev667Params = mapOf(686 to 4, 687 to 1, 749 to 0, 750 to 60, 770 to 14, 771 to 61), weaponType = 4), // Dragon pickaxe (or) (Zalcano)
                ),
            // Owner 2026-09-30 ("import all osrs pets"): every pet item of the 71 OSRS pets, one per variant (OsrsPetRoster).
            "pets" to OsrsPetRoster.load().map { Spec(it.osrsItem) },
            // N446 (owner V13 2026-10-30: Locator orb at Ava without the quest). Untradeable, unnoted; the server side (LocatorOrb)
            // expects 24617 / 24618 (docs/bugs/N446-locator-orb.md).
            "locator_orb" to
                listOf(
                    Spec(22079), // Inert locator orb
                    Spec(22081), // Locator orb
                ),
            // N490 (owner 2026-10-31 17:3x plan): OSRS item 28775 "Ruinous powers" - read once to unlock the Ruinous Powers book
            // (after Desert Treasure II); untradeable, a drop only.
            // DONOR-2312-KOUREND-MONSTERS (owner 23-12): what the Kourend monsters drop in OSRS (Wiki 23-12) and this server lacked.
            // Sarachnis cudgel = the 667 Dragon mace class (686 8, spiked) with 65 Attack; Dragon harpoon = the Dragon dagger class
            // (stab sword) with 60 Attack to wield and 61 Fishing to use; the two necklaces need 70 Prayer.
            // The key of the Grubby Chest in the Forthos Dungeon and the two egg sacs that recolour Sraracha.
            "kourend-grubby" to listOf(Spec(23499, noted = true), Spec(25844), Spec(25846)),
            // OSRS-GEBIED-WERKING-2412 (owner 24-12 'lovakite furnace doet niks', 'alles moet uit de donors gehaald worden'): what the
            // Kourend trees and rocks give - lovakite ore 13356 + bar 13354, redwood logs 19669, juniper logs 13355.
            "kourend-skilling" to listOf(Spec(13356, noted = true), Spec(13354, noted = true), Spec(19669, noted = true), Spec(13355, noted = true)),
            // OSRS-GEBIED-WERKING-2412 (owner 24-12: a Slayer master at 1309,3784 = Konar quo Maten): her Brimstone key 23083 (stackable, not
            // noteable) and the broken dragon hasta 22963 of the Brimstone chest.
            "konar" to listOf(Spec(23083), Spec(22963, noted = true)),
            // GE-SETS-3112 (owner 31-12 "Ja, allemaal"): the set items the Grand Exchange clerk makes, only of armour whose pieces are in the
            // game: Ancestral robes set, Justiciar armour set, Masori armour set (f). GeSetsCacheTool puts them in the sets window.
            "ge-sets" to listOf(Spec(21049, noted = true), Spec(22438, noted = true), Spec(27355, noted = true)),
            // ABYSSAL-BRACELET-3112 (owner 31-12 "Ja, erbij"): Abyssal bracelet (5) to (1). OSRS keeps them on the ids where 667 has the
            // Forinthry brace (out of the game since 4-11), so they get new ids here. Run after "ge-sets": the ids follow each other.
            "abyssal-bracelet" to listOf(11095, 11097, 11099, 11101, 11103).map { Spec(it, noted = true) },
            // LIJST-2412-RESTEN: what the Kourend monsters and shops give and this world did not have - Xerician fabric 13383, raw boar meat 25833,
            // cursed amulet of magic 29486 (necromancers) and the Lizardkicker ale 25826 (The Cloak and Stagger).
            "kourend-resten" to listOf(Spec(13383, noted = true), Spec(25833, noted = true), Spec(29486, noted = true), Spec(25826, noted = true)),
            // KOUREND-RESTEN-2512: the Arceuus Library (Book of Arcane Knowledge 13513, the fifteen books the customers ask for) and the volcanic
            // sulphur 13571 of the Lovakengj sulphur mine. Untradeable, unnoted.
            "kourend-library" to (listOf(13513) + (13524..13537).toList() + listOf(19637, 13571)).map { Spec(it) },
            // FISHING-CONTROLE-2412 points 26 + 29 (owner 24-12 'alle fishing moet t volledig doen'): raw / cooked / burnt anglerfish and
            // sandworms (Port Piscarilius, 82 Fishing) and the sacred eel (Zul-Andra, 87 Fishing). Plain inventory items, no worn model.
            "fishing-2412" to listOf(Spec(13439, noted = true), Spec(13441, noted = true), Spec(13443, noted = true), Spec(13431), Spec(13339),
                // points 28, 14/15, 53, 55, 56: infernal eel (Mor Ul Rek, 80 Fishing); crystal harpoon + inactive (70 Attack, 71 Fishing)
                // and infernal harpoon + uncharged (60 Attack, 75 Fishing), both the Dragon harpoon class (see kourend-grubby); the
                // angler outfit (Fishing Trawler); fish barrel + open form and spirit flakes (Tempoross).
                Spec(21293),
                Spec(23762, rev667Params = mapOf(644 to 1381, 686 to 5, 687 to 1, 749 to 0, 750 to 70, 770 to 10, 771 to 71), weaponType = 5, attackAudio = 2500),
                Spec(23764, rev667Params = mapOf(644 to 1381, 686 to 5, 687 to 1, 749 to 0, 750 to 70, 770 to 10, 771 to 71), weaponType = 5, attackAudio = 2500),
                Spec(21031, rev667Params = mapOf(644 to 1381, 686 to 5, 687 to 1, 749 to 0, 750 to 60, 770 to 10, 771 to 75), weaponType = 5, attackAudio = 2500),
                Spec(21033, rev667Params = mapOf(644 to 1381, 686 to 5, 687 to 1, 749 to 0, 750 to 60, 770 to 10, 771 to 75), weaponType = 5, attackAudio = 2500),
                Spec(13258), Spec(13259), Spec(13260), Spec(13261),
                Spec(25582), Spec(25584), Spec(25588),
                // LIJST 24-12 punt 7: slayerguide icon of the Slayer unlock 'Reptile Got Ripped' (dbrow 6423; 667 has no item of that look).
                Spec(3260),
            ),
            "kourend-items" to
                listOf(
                    Spec(22780, noted = true), // Wyrm bones
                    Spec(22783, noted = true), // Drake bones
                    Spec(22786, noted = true), // Hydra bones
                    Spec(22960, noted = true), // Drake's tooth
                    Spec(22957, noted = true), // Drake's claw
                    Spec(22973), // Hydra's eye
                    Spec(22971), // Hydra's fang
                    Spec(22969), // Hydra's heart
                    Spec(22988, noted = true), // Hydra tail
                    Spec(22966, noted = true), // Hydra's claw
                    Spec(23077), // Alchemical hydra heads
                    Spec(23064, noted = true), // Jar of chemicals
                    Spec(22111, noted = true, rev667Params = mapOf(749 to 5, 750 to 70)), // Dragonbone necklace
                    Spec(22986, rev667Params = mapOf(749 to 5, 750 to 70)), // Bonecrusher necklace
                    Spec(21028, noted = true, rev667Params = mapOf(644 to 1381, 686 to 5, 687 to 1, 749 to 0, 750 to 60, 770 to 10, 771 to 61), weaponType = 5, attackAudio = 2500), // Dragon harpoon
                    Spec(19679), // Dark totem base
                    Spec(19681), // Dark totem middle
                    Spec(19683), // Dark totem top
                    Spec(19685), // Dark totem
                    Spec(21275), // Dark claw
                    Spec(19701, noted = true), // Jar of darkness
                    Spec(23528, noted = true, rev667Params = mapOf(686 to 8, 749 to 0, 750 to 65), weaponType = 8), // Sarachnis cudgel
                    Spec(23525, noted = true), // Jar of eyes
                    Spec(23517, noted = true), // Giant egg sac(full)
                    Spec(23520), // Giant egg sac
                ),
            "ruinous-book" to
                listOf(
                    Spec(28775), // Ruinous powers
                ),
            // AAPJES-2912 (owner 2026-12-29: "alle 6 de osrs aapjes ! zsm zo hoogst mogelijke kwaliteit"): the six monkeys of Monkey Madness II that ride on one's back.
            "monkeys" to
                listOf(
                    Spec(24862, rev667Params = SHARP_ICON), // Karamjan monkey
                    Spec(24863, rev667Params = SHARP_ICON), // Zombie monkey
                    Spec(24864, rev667Params = SHARP_ICON), // Maniacal monkey
                    Spec(24865, rev667Params = SHARP_ICON), // Skeleton monkey
                    Spec(24866, rev667Params = SHARP_ICON), // Kruk jr
                    Spec(24867, rev667Params = SHARP_ICON), // Princely monkey
                ),
            // GRAPPIG-2912 (owner 2026-12-29: "importeer 50 hilarische dingen jij mag zelf kiezen waaronder zoiezo de clown outfit"). First the sequences
            // (OsrsFxImportTool funny50-seq) and stances (OsrsBasImportTool). 644 = stance; 686 / weapon type 12 = the 667 Rubber chicken and Easter carrot;
            // the beach gloves are the 667 Boxing gloves (7671: 644 1386, 59 1, 686 9, type 9) in another colour.
            "funny50" to
                listOf(
                    Spec(22689), // Clown mask
                    Spec(22692), // Clown bow tie
                    Spec(22695), // Clown gown
                    Spec(22698), // Clown trousers
                    Spec(22701), // Clown shoes
                    Spec(11919), // Cow mask
                    Spec(12956), // Cow top
                    Spec(12957), // Cow trousers
                    Spec(12958, hoof = 32), // Cow gloves
                    Spec(12959), // Cow shoes
                    Spec(20433), // Evil chicken feet
                    Spec(20436), // Evil chicken wings
                    Spec(20439), // Evil chicken head
                    Spec(20442), // Evil chicken legs
                    Spec(21847), // Snow imp costume head
                    Spec(21849, sleeve = 38119), // Snow imp costume body
                    Spec(21851), // Snow imp costume legs
                    Spec(21853), // Snow imp costume tail
                    Spec(21855), // Snow imp costume gloves
                    Spec(21857), // Snow imp costume feet
                    Spec(23312), // Sandwich lady hat
                    Spec(23315), // Sandwich lady top
                    Spec(23318), // Sandwich lady bottom
                    Spec(13663, sleeve = 2378), // Bunny top
                    Spec(13664), // Bunny legs
                    Spec(13665), // Bunny paws
                    Spec(13182), // Bunny feet
                    Spec(23448), // Bunnyman mask
                    Spec(25840), // Banana hat
                    Spec(25502), // Banana cape
                    Spec(25500, rev667Params = mapOf(644 to bas(4646), 686 to 12), weaponType = 12), // Cursed banana
                    Spec(11705, rev667Params = BOXING, weaponType = 9), // Beach boxing gloves
                    Spec(11706, rev667Params = BOXING, weaponType = 9), // Beach boxing gloves
                    Spec(25606), // Propeller hat
                    Spec(24975), // Headless head
                    Spec(27804), // Cake hat
                    Spec(28788), // Snowglobe helmet
                    Spec(26254), // Saucepan
                    Spec(25314, rev667Params = mapOf(644 to bas(4193))), // Giant boulder
                    Spec(26649, rev667Params = mapOf(644 to bas(9341))), // Skis
                    Spec(20590, rev667Params = mapOf(686 to 12), weaponType = 12), // Stale baguette
                    Spec(25604), // Gregg's eastdoor
                    Spec(24537, rev667Params = mapOf(644 to bas(8642), 686 to 12), weaponType = 12), // Carrot sword
                    Spec(20836, rev667Params = mapOf(644 to bas(4193))), // Giant present
                    Spec(23285), // Mole slippers
                    Spec(23288), // Frog slippers
                    Spec(23297), // Jester cape
                    Spec(13679), // Cabbage cape
                    Spec(23300), // Shoulder parrot
                    Spec(13288), // Anti-panties
                ),
        )
    }

    private val BOXING = mapOf(644 to 1386, 59 to 1, 686 to 9)

    /** The stance set (BASType) [OsrsBasImportTool] made for the OSRS stand sequence [ready]; -1 stops the batch in [main]. */
    private fun bas(ready: Int): Int = OsrsFxImportTool.existingFx(File(ASSET_MAP))["bas:$ready"] ?: -1

    /**
     * 687 = 1 shows the special attack bar (CS2 1136 / interface 884:19, proven at the Twisted bow gate; the 667 Hand
     * cannon, which has a special, carries it) - every imported weapon with a special needs it.
     */
    private fun crossbowParams(requiredRanged: Int) = mapOf(644 to 175, 686 to 17, 687 to 1, 23 to requiredRanged, 749 to 4, 750 to requiredRanged)

    /** 667 Magic shortbow 861 class (ItemParamProbeTool 2026-09-14): bow style set 16, special bar, one Ranged requirement. */
    /**
     * Client wield requirement (749 skill / 750 level) for casket cosmetics with exactly one requirement (OSRS Wiki item pages): gilded
     * boots / chainbody / med helm / sq shield 40 Defence; gilded coif, gilded d'hide chaps / vambraces, Rangers' tunic / tights, Ranger
     * gloves 40 Ranged; 3rd Age plateskirt 65 Defence; 3rd Age druidic robe bottoms and 3rd Age cloak 65 Prayer; Holy wraps 31 Prayer;
     * Black d'hide chaps (g) / (t) 70 Ranged. Two-requirement bodies (Black d'hide body (g) / (t), Gilded d'hide body) stay server-side.
     */
    private fun casketCosmeticParams(upstreamId: Int): Map<Int, Int> =
        when (upstreamId) {
            12391, 20149, 20146, 20152 -> mapOf(749 to 1, 750 to 40)
            23258, 23267, 23261, 12596, 23249, 19994 -> mapOf(749 to 4, 750 to 40)
            23242 -> mapOf(749 to 1, 750 to 65)
            23339, 12437 -> mapOf(749 to 5, 750 to 65)
            19997 -> mapOf(749 to 5, 750 to 31)
            12383, 12387 -> mapOf(749 to 4, 750 to 70)
            else -> emptyMap()
        }

    private fun bowParams(requiredRanged: Int) = mapOf(686 to 16, 687 to 1, 23 to requiredRanged, 749 to 4, 750 to requiredRanged)

    private fun boltParams(requiredRanged: Int) = mapOf(23 to requiredRanged, 749 to 4, 750 to requiredRanged)

    private fun tridentSpec(
        upstreamId: Int,
        requiredMagic: Int,
        noted: Boolean = false,
    ) = Spec(
        upstreamId,
        noted = noted,
        rev667Params = staffParams(requiredMagic),
        weaponType = 1,
        rev667StringParams = mapOf(528 to "Check"),
    )

    /**
     * The OSRS worn-equipment menu of [def]: upstream string params 451..455 (worn ops 1..5) become the 667 worn options 528..532
     * (evidence: 667 Ring of wealth 2572 PARAM_528=Rub = EQUIP_MENU[0]). Owner 2026-09-18 ("both the dizana and ava miss options
     * when right-clicking them in the worn equipment tab - they need the same options as OSRS"): the tool used to carry worn ops
     * only when a spec listed them by hand, so e.g. every assembler lost its worn "Commune". A spec's own 528.. entries still
     * win (ADAPTED options such as the quiver's "Fill").
     */
    fun upstreamWornOps(def: ModernItemDef): Map<Int, String> =
        (0 until 5).mapNotNull { op ->
            (def.params[451 + op] as? String)?.takeIf { it.isNotBlank() }?.let { 528 + op to it }
        }.toMap()

    /** 667 crystal bow 4212 class: bow style set 16, requirement 23, 80 Ranged + 70 Agility (Bow of Faerdhinen wiki). */
    private fun bowfaParams() = mapOf(686 to 16, 23 to 80, 749 to 4, 750 to 80, 751 to 16, 752 to 70)

    /** Crystal armour: 70 Defence + 50 Agility (upstream 434-437) shown client side. */
    private fun crystalArmourParams() = mapOf(749 to 1, 750 to 70, 751 to 16, 752 to 50)

    /** 667 Staff of light 15486 class (ItemParamProbeTool 2026-09-14). */
    private fun deadStaffParams() = mapOf(644 to 28, 686 to 26, 687 to 1, 749 to 0, 750 to 75, 751 to 6, 752 to 75)

    /** Burning amulet worn menu (OSRS Wiki infobox worn options): the three Wilderness teleports, 667 worn options 528-530. */
    private fun burningAmuletWornOptions() = mapOf(528 to "Chaos Temple", 529 to "Bandit Camp", 530 to "Lava Maze")

    /**
     * OSRS-ONTBREKEND-2012/01 melee weapons (see the "punt-01-melee" comment for the class choice). [req] = attack level (skill 0) and,
     * when set, the second requirement (skill, level) shown as 751/752. [special] adds the special bar (687).
     */
    private fun meleeSpec(
        upstreamId: Int,
        set: Int,
        render: Int?,
        audio: Int,
        attack: Int?,
        second: Pair<Int, Int>? = null,
        special: Boolean = false,
        worn: Map<Int, String> = emptyMap(),
    ): Spec {
        val params = linkedMapOf<Int, Int>()
        render?.let { params[644] = it }
        params[686] = set
        if (special) params[687] = 1
        attack?.let { params[749] = 0; params[750] = it }
        second?.let { params[751] = it.first; params[752] = it.second }
        return Spec(upstreamId, rev667Params = params, weaponType = set, attackAudio = audio, rev667StringParams = worn)
    }

    private fun meleeBatch(): List<Spec> {
        val check = mapOf(528 to "Check")
        val twoH = { id: Int, w: Map<Int, String> -> meleeSpec(id, 7, 1579, 3846, 75, special = true, worn = w) }
        val stab = { id: Int, att: Int?, spec: Boolean -> meleeSpec(id, 5, 1381, 2500, att, special = spec) }
        val slash = { id: Int, att: Int?, spec: Boolean, w: Map<Int, String> -> meleeSpec(id, 6, 1582, 2500, att, special = spec, worn = w) }
        val scythe = { id: Int, w: Map<Int, String> -> meleeSpec(id, 22, 1271, -1, 80, 2 to 90, worn = w) }
        val spear = { id: Int, att: Int? -> meleeSpec(id, 14, 28, -1, att, special = true) }
        return listOf(
            twoH(12808, emptyMap()), twoH(12809, check), // Sara's blessed sword (full), Saradomin's blessed sword
            stab(22324, 80, false), stab(25734, 80, false), // Ghrazi rapier, Holy ghrazi rapier
            scythe(22325, check), scythe(22486, emptyMap()), scythe(25736, check), scythe(25738, emptyMap()), // Scythe + Holy
            scythe(25739, check), scythe(25741, emptyMap()), // Sanguine scythe of vitur (+ uncharged)
            slash(23995, 80, false, check), slash(23997, 80, false, emptyMap()), // Blade of Saeldor, (inactive)
            slash(24551, 80, false, emptyMap()), // Blade of Saeldor (c) and the seven clan colours
            slash(25870, 80, false, emptyMap()), slash(25872, 80, false, emptyMap()), slash(25874, 80, false, emptyMap()),
            slash(25876, 80, false, emptyMap()), slash(25878, 80, false, emptyMap()), slash(25880, 80, false, emptyMap()),
            slash(25882, 80, false, emptyMap()),
            meleeSpec(13263, 10, 27, -1, 70, 2 to 70, special = true), // Abyssal bludgeon (two-handed, Granite maul render)
            spear(11889, 70), // Zamorakian hasta
            spear(22731, 60), spear(22734, 60), spear(22737, 60), spear(22740, 60), spear(22743, 60), // Dragon hasta, (p), (p+), (p++), (kp)
            stab(21009, 60, true), // Dragon sword
            meleeSpec(21742, 10, null, 2504, 50, 2 to 50, special = true), // Granite hammer
            meleeSpec(21646, 6, 1582, 2500, 50, 2 to 50), // Granite longsword
            meleeSpec(23987, 15, 28, -1, 70, 16 to 50, special = true, worn = check), // Crystal halberd (70 Attack + 50 Agility)
            meleeSpec(23989, 15, 28, -1, 70, 16 to 50), // Crystal halberd (inactive)
            meleeSpec(28338, 2, 1580, -1, 80, 2 to 80, special = true), // Soulreaper axe (two-handed)
            slash(24617, 78, true, emptyMap()), // Vesta's blighted longsword (Wiki: 78 Attack, as Vesta's longsword)
            meleeSpec(20727, 2, null, -1, 65, 18 to 55), // Leaf-bladed battleaxe (65 Attack + 55 Slayer)
            slash(30955, 60, true, emptyMap()), // Arkan blade
            stab(30957, 55, false), // Earthbound tecpatl
            stab(33243, 70, true), // Infernal tecpatl (league reward; Wiki: 70 Attack)
            meleeSpec(29889, 10, null, -1, 55), // Glacial temotli (Blunt)
            slash(29084, 55, false, emptyMap()), // Sulphur blades
            meleeSpec(30369, 5, 28, -1, 70, special = true), // Sunlight spear (Wiki: Stab Sword styles; league reward, 70 Attack)
            spear(33722, 50), // Sunspear
        )
    }

    private fun ornamentBatch(): List<Spec> {
        val whip = mapOf(644 to 1578, 686 to 11, 687 to 1, 749 to 0, 750 to 70)
        val mystic = mapOf(749 to 6, 750 to 40, 751 to 1, 752 to 20)
        val armadyl = mapOf(749 to 1, 750 to 70, 751 to 4, 752 to 70)
        val bandos = mapOf(749 to 1, 750 to 65)
        val torso = mapOf(749 to 1, 750 to 40, 954 to 1)
        val preach = mapOf(528 to "Preach")
        val check = mapOf(528 to "Check")
        val swamp = mapOf(644 to 28, 686 to 1, 749 to 6, 750 to 78)
        val seas = mapOf(644 to 28, 686 to 1, 749 to 6, 750 to 75)
        return listOf(
            // Kits: Shattered relics variety / void / mystic, Dragon claws, Dragon warhammer, Armadyl armour, Bandos armour, Elder maul,
            // Bounty hunter (Fighter torso + Helm of Neitiznot), Demonic staff (Iban's staff), Demonic trident.
            Spec(26421, noted = true), Spec(26479, noted = true), Spec(26541, noted = true), Spec(26707), Spec(26709), Spec(26713),
            Spec(26717), Spec(27098, noted = true), Spec(28017, noted = true), Spec(33308, noted = true), Spec(33311, noted = true),
            // Mystic (dusk) hat, robe top, robe bottom, gloves, boots (tradeable Brimstone chest robes; params of the 667 Mystic set).
            Spec(23047, noted = true, rev667Params = mystic), Spec(23050, noted = true, rev667Params = mystic),
            Spec(23053, noted = true, rev667Params = mystic), Spec(23056, noted = true, rev667Params = mystic),
            Spec(23059, noted = true, rev667Params = mystic),
            // Void knight top/robe/gloves, Elite void top/robe, Void mage/ranger/melee helm (or) and the (l)(or) copies (no params).
            Spec(26463), Spec(26465), Spec(26467), Spec(26469), Spec(26471), Spec(26473), Spec(26475), Spec(26477),
            Spec(27000), Spec(27001), Spec(27002), Spec(27003), Spec(27004), Spec(27005), Spec(27006), Spec(27007),
            Spec(26482, rev667Params = whip, weaponType = 11), // Abyssal whip (or)
            Spec(26484, rev667Params = whip, weaponType = 11, rev667StringParams = check), // Abyssal tentacle (or)
            Spec(26486, rev667Params = mapOf(23 to 61, 644 to 175, 686 to 17, 749 to 4, 750 to 61), weaponType = 17, attackAudio = 2700), // Rune crossbow (or)
            // Book of Balance / Darkness / Law / War, Holy book, Unholy book (or): the 667 god books' "Preach" (Darkness: "Read").
            Spec(26488, rev667StringParams = preach), Spec(26490, rev667StringParams = mapOf(528 to "Read")), Spec(26492, rev667StringParams = preach),
            Spec(26494, rev667StringParams = preach), Spec(26496, rev667StringParams = preach), Spec(26498, rev667StringParams = preach),
            // Mystic hat / robe top / robe bottom / gloves / boots (or).
            Spec(26531, rev667Params = mystic), Spec(26533, rev667Params = mystic), Spec(26535, rev667Params = mystic),
            Spec(26537, rev667Params = mystic), Spec(26539, rev667Params = mystic),
            Spec(26708, rev667Params = mapOf(686 to 9, 687 to 1, 749 to 0, 750 to 60), weaponType = 9), // Dragon claws (or)
            Spec(26710, rev667Params = mapOf(644 to 1430, 686 to 10, 687 to 1, 749 to 2, 750 to 60), weaponType = 10, attackAudio = 2504), // Dragon warhammer (or)
            Spec(26714, rev667Params = armadyl), Spec(26715, rev667Params = armadyl), Spec(26716, rev667Params = armadyl), // Armadyl (or)
            Spec(26718, rev667Params = bandos), Spec(26719, rev667Params = bandos), Spec(26720, rev667Params = bandos), // Bandos (or)
            Spec(27100, rev667Params = mapOf(686 to 10, 687 to 1, 749 to 0, 750 to 75, 751 to 2, 752 to 75), weaponType = 10, attackAudio = 2504), // Elder maul (or)
            Spec(28067, rev667Params = torso), Spec(28069, rev667Params = torso), // Fighter torso (or), Fighter torso (l)(or)
            Spec(28070, rev667Params = mapOf(743 to 118, 749 to 1, 750 to 55)), // Helm of Neitiznot (or)
            Spec(33330, rev667Params = mapOf(644 to 28, 686 to 1), weaponType = 1, attackAudio = 2555), // Iban's staff (o)
            // Trident of the Swamp (o), Uncharged toxic trident (o), Swamp (e) (o), Uncharged toxic (e) (o); Seas (o), Seas (full) (o),
            // Seas (e) (o), Uncharged trident (e) (o).
            Spec(33314, rev667Params = swamp, weaponType = 1, rev667StringParams = check), Spec(33316, rev667Params = swamp, weaponType = 1, rev667StringParams = check),
            Spec(33318, rev667Params = swamp, weaponType = 1, rev667StringParams = check), Spec(33320, rev667Params = swamp, weaponType = 1, rev667StringParams = check),
            Spec(33322, rev667Params = seas, weaponType = 1, rev667StringParams = check), Spec(33323, rev667Params = seas, weaponType = 1, rev667StringParams = check),
            Spec(33326, rev667Params = seas, weaponType = 1, rev667StringParams = check), Spec(33328, rev667Params = seas, weaponType = 1, rev667StringParams = check),
        )
    }

    /** 667 Staff of air 1381 class: render animation 28, staff style set 1, one Magic requirement shown client side. */
    private fun staffParams(requiredMagic: Int) = mapOf(644 to 28, 686 to 1, 749 to 6, 750 to requiredMagic)

    /**
     * Worn in-game only when a Wear/Wield/Equip option exists; OSRS materials such as Magic stock carry a wearPos without one. OSRS
     * blessings use "Equip" (OSRS Wiki Holy blessing: "equipable = Yes", "options = Equip, Drop", slot ammo); the Ring of 3rd Age
     * has "Wear" but no wearPos ("equipable = No").
     */
    fun isWearable(def: ModernItemDef): Boolean = def.wearPos1 >= 0 && def.inventoryOptions.any { it == "Wear" || it == "Wield" || it == "Equip" }

    private class Entry(
        val identity: String,
        val name: String,
        val def: ModernItemDef,
        val spec: Spec,
        val notedOf: Entry? = null,
        /** A nameless OSRS count (stack-size) variant referenced by a parent's opcodes 100-109. */
        val isCount: Boolean = false,
    ) {
        var localId = -1
        var noted: Entry? = null
    }

    /**
     * Owner answer 2026-09-14 "same-name duplicate copies: map to the main item (do not import each copy)". OSRS copy definition ->
     * the local main item (LMS / cosmetic copies, the beta-world Magus / Venator ring definitions, moon-armour copies). The 667 spelling
     * differs for a few ("3rd Age" = "Third-age", "Ahrim's robetop" = "Ahrim's robe top", "Mage's book" = "Mages' book",
     * "Seers ring (i)" = "Seers' ring (i)"). Not copies: 12806 / 12807 (Malediction / Odium ward (or)), 28310 / 28313 (the real rings).
     */
    val SAME_NAME_COPIES: Map<Int, Int> =
        mapOf(
            20576 to 10338, 20577 to 10340, 20598 to 4712, 20599 to 4714, 21207 to 22802, 23624 to 15018, 25258 to 15018,
            26767 to 15018, 23626 to 22929, 23644 to 22911, 23652 to 6889, 24123 to 23003, 25517 to 23084, 25518 to 22876,
            27157 to 22798, 27174 to 22862, 27178 to 23854, // 27178 = the second "Spiked manacles" copy; its main item was imported 2026-09-19 (batch owner0919)
             27175 to 22864, 27176 to 22866, 27177 to 23482, 27179 to 23568, 27180 to 10380,
            27181 to 10372, 27182 to 10388, 27183 to 10342, 27184 to 22685, 27185 to 8850, 27186 to 22413, 27187 to 22736,
            27189 to 4755, 27190 to 4757, 27191 to 3842, 27192 to 22490, 27193 to 22878, 27194 to 22880, 29843 to 23096,
            29844 to 23097, 29845 to 23095, 29846 to 23099, 29847 to 23100, 29848 to 23098, 29849 to 23137, 25486 to 22946,
            25487 to 22948,
            27188 to 25840, // NACHT-OSRS-SAME-NAME-COPIES 18-12: Light ballista main item imported 17-12 (25840 = OSRS 19478)
        )
    // Not copies although the planning roster listed them: 21634 (Ancient wyvern shield), 22003 (Dragonfire ward) and 29037-29045
    // (moon armour) are the definitions batches magegearb and moons imported (OsrsSameNameCopiesTests).

    /** Same-name copies whose main item does not exist on this server (nothing to map to; not imported either). */
    val SAME_NAME_COPIES_WITHOUT_MAIN: Map<Int, String> =
        mapOf(
            28555 to "Starter bow: no main item in items.yml",
        )

    @JvmStatic
    fun main(args: Array<String>) {
        val batchName = args.firstOrNull { !it.startsWith("--") } ?: error("Usage: <batch> [--apply] [--yml-out=<file>]")
        val specs = if (batchName == "clue") {
            val roster = args.firstOrNull { it.startsWith("--clue-roster=") }?.substringAfter('=')
                ?: error("clue requires --clue-roster=<reviewed import-items.tsv>")
            File(roster).readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { line ->
                val fields = line.split('\t')
                require(fields.size == 3 && fields[1] in listOf("true", "false")) { "Invalid CLUE roster row: $line" }
                Spec(fields[0].toInt(), noted = fields[1].toBoolean())
            }.also { require(it.isNotEmpty() && it.map { spec -> spec.upstreamId }.distinct().size == it.size) }
        } else BATCHES[batchName] ?: error("Unknown batch '$batchName' (known: ${BATCHES.keys}).")
        specs.firstOrNull { it.upstreamId in SAME_NAME_COPIES || it.upstreamId in SAME_NAME_COPIES_WITHOUT_MAIN }?.let {
            error("upstream ${it.upstreamId} is a same-name copy (owner answer: map to the main item, do not import)")
        }
        check(specs.none { it.rev667Params[644] == -1 }) { "a stance of '$batchName' is not imported yet: run OsrsBasImportTool first" }
        val apply = "--apply" in args
        val ymlOut = args.firstOrNull { it.startsWith("--yml-out=") }?.substringAfter('=')
        val dropped = mutableListOf<String>()

        ModernCacheReader(File(SOURCE_CACHE)).use { reader ->
            val itemFiles = reader.files(ModernCacheReader.INDEX_CONFIG, ModernCacheReader.CONFIG_GROUP_ITEM)
            fun decodeItem(id: Int) =
                try {
                    ModernItemDefDecoder.decode(id, itemFiles[id] ?: error("upstream item $id missing"))
                } catch (t: IllegalArgumentException) {
                    // Name the item: an unknown upstream opcode otherwise fails the whole batch without saying which id.
                    if (System.getenv("OSRS_ITEM_HEXDUMP") != null) {
                        println("HEXDUMP $id ${itemFiles[id]?.joinToString(" ") { b -> "%02x".format(b) }}")
                    }
                    throw IllegalArgumentException("upstream item $id: ${t.message}", t)
                }

            val entries = mutableListOf<Entry>()
            val countUpstreamIds = mutableSetOf<Int>()
            specs.forEach { spec ->
                val def = decodeItem(spec.upstreamId).also { spec.own?.applyTo(it) }
                spec.sleeve?.let {
                    def.colorFind += SKIN
                    def.colorReplace += it
                }
                // Count variants are real OSRS item definitions (their own stack meshes); they are imported as
                // nameless local items before their parent so the parent's opcodes 100-109 can point at them.
                def.countObj.filter { it != 0 && countUpstreamIds.add(it) }.forEach { countId ->
                    val countDef = decodeItem(countId)
                    entries += Entry("upstream_item:$countId", "${def.name} count $countId", countDef, Spec(countId), isCount = true)
                }
                val base = Entry(spec.identity ?: "upstream_item:${spec.upstreamId}", def.name, def, spec)
                entries += base
                if (spec.noted && def.notedId < 0) {
                    // Untradeable items have no noted variant upstream: nothing to import for the note, reported instead of stopping.
                    println("NOTE ${def.name} (${spec.upstreamId}) has no upstream noted variant; only the item is imported")
                } else if (spec.noted) {
                    val notedDef = decodeItem(def.notedId)
                    check(notedDef.notedTemplate >= 0) { "upstream ${def.notedId} is not a note of ${spec.upstreamId}" }
                    val note = Entry("upstream_item:${def.notedId}", "${def.name} (noted)", notedDef, spec, notedOf = base)
                    base.noted = note
                    entries += note
                }
            }

            val census = ModelNamespaceCensusTool.census(TARGETS[0], TARGETS[1], File(ASSET_MAP))
            check(census.physicalDivergentIds.isEmpty() && census.referencedDivergentIds.isEmpty()) { "target caches diverge" }
            check(census.untracedReferenceTypes.isEmpty()) { "untraced model reference types: ${census.untracedReferenceTypes}" }
            val candidates = meshModelCandidates(census)
            println("CENSUS proven_free_holes=${census.provenFreeHoles.size} item_candidates=${candidates.size} safe_free=${census.safeFreeCount}")

            val existing = ImportBatchOrchestrator.readExistingMapping(File(ASSET_MAP))
            var next = ImportBatchOrchestrator.nextFreeItemId(TARGETS)
            entries.forEach { it.localId = existing.itemLocalIdBySourceIdentity[it.identity] ?: next++ }
            // Re-running a batch rewrites already-imported items in place: the orchestrator REPLACEs only when the live
            // cache still holds exactly the bytes read here, identical rebuilds are NO_OPs.
            val currentItemSha1 =
                CacheLibrary(TARGETS[0]).let { library ->
                    try {
                        entries.filter { existing.itemLocalIdBySourceIdentity.containsKey(it.identity) }
                            .associate { entry -> entry.identity to CacheItemProbeTool.itemData(library, entry.localId)?.let { CacheItemProbeTool.sha1(it) } }
                    } finally {
                        library.close()
                    }
                }

            val convertedModels = mutableMapOf<Triple<Int, Int?, Boolean?>, ByteArray>()
            fun convertModel(
                modelId: Int,
                wornSlot: Int? = null,
                female: Boolean? = null,
            ): ByteArray =
                // One conversion for every importer (OsrsModelConversion): texture colour, imported textures, decode-compare, and
                // for a worn mesh the move onto the 667 body (OsrsBodyFrame). N12: then the A5 decal lift (OsrsDecalLiftTool) - a
                // detail face OSRS paints over a cloth face by priority is lifted in front of it, so a new import never brings back
                // hidden emblems (before, only a separate run of that tool did this).
                convertedModels.getOrPut(Triple(modelId, wornSlot, female)) { decalLifted(OsrsModelConversion.convert(reader, modelId, dropped, wornSlot, female)) }
            val forearmPieces by lazy {
                CacheLibrary(TARGETS[0]).let { library ->
                    try {
                        WornForearm.pieces(library)
                    } finally {
                        library.close()
                    }
                }
            }

            val batch =
                entries.map { entry ->
                    val base = entry.notedOf
                    val expectedSha1 = currentItemSha1[entry.identity]
                    if (base != null) {
                        ImportBatchOrchestrator.ItemSource(entry.identity, entry.name, emptyList(), expectedSha1) { _ -> notedBytes(base.localId) }
                    } else {
                        val modelIds = entry.def.modelDependencies().values.distinct()
                        val worn = wornModels(entry.def)
                        val own = entry.spec.own
                        fun converted(model: Int): ByteArray {
                            if (own != null && !own.lift) return OsrsModelConversion.convert(reader, model, dropped, null, null)
                            if (own != null && own.skull != 1.0) return largerSkull(convertModel(model), own.skull)
                            // The crossbow animation dummy has no equip slot, but op7 uses its worn models as a weapon.
                            val slot = if (model in worn) {
                                if (entry.spec.upstreamId == ASCENSION_HAND_ITEM) 3 else entry.def.wearPos1
                            } else null
                            // A hands mesh worn by both genders counts as male (hand position, OsrsBodyFrame; forearm fit), as
                            // OsrsWristTool does.
                            val handsFemale = model !in setOf(entry.def.maleModel0, entry.def.maleModel1, entry.def.maleModel2)
                            val gender =
                                when (slot) {
                                    OsrsBodyFrame.LEGS_SLOT -> wornFemale(entry.def, model)
                                    OsrsWristFit.HANDS_SLOT -> handsFemale
                                    else -> null
                                }
                            val bytes = convertModel(model, slot, gender).let { mesh ->
                                if (slot == null) mesh else costumeMesh(mesh, entry.spec.sleeve != null, entry.spec.hoof)
                            }
                            if (slot != OsrsWristFit.HANDS_SLOT) return bytes
                            // The cuff of an OSRS glove sits inside the thicker 667 forearm unless fitted (OsrsWristFit).
                            return OsrsWristFit.fitBytes(bytes, forearmPieces.first { it.female == handsFemale })
                        }
                        val fullSlots = if (removesArms(entry.def)) forearmPieces.filter { piece ->
                            val ids = if (piece.female) listOf(entry.def.femaleModel0, entry.def.femaleModel1, entry.def.femaleModel2)
                                else listOf(entry.def.maleModel0, entry.def.maleModel1, entry.def.maleModel2)
                            ids.all { it >= 0 } && WornForearm.leavesForearmGap(ids.map { Rev667ModelDecoder.decode(converted(it)) }, piece.kitForearmEnd)
                        } else emptyList()
                        val merged = fullSlots.associateBy { if (it.female) entry.def.femaleModel0 else entry.def.maleModel0 }
                        check(merged.size == fullSlots.size) { "${entry.name}: one primary wear model shared by both genders needs separate identities" }
                        check(entry.def.inventoryModel !in merged) { "${entry.name}: forearm merge must not change the inventory model" }
                        val models = modelIds.map { model ->
                            val piece = merged[model]
                            ImportBatchOrchestrator.ModelSource("upstream_model:$model",
                                if (piece == null) (own?.role ?: "model") else "clue_body_forearm_${if (piece.female) "female" else "male"}",
                                if (piece == null) converted(model) else ClueForearmModel.appendBytes(converted(model), piece))
                        }
                        val forearm = if (removesArms(entry.def)) forearmOps(entry.def, forearmPieces - fullSlots.toSet(), ::converted) else emptyMap()
                        forearm.values.forEach { piece ->
                            check(models.none { it.sourceIdentity == piece.sourceIdentity }) { "${entry.name}: model id clash with ${piece.sourceIdentity}" }
                        }
                        val allModels =
                            models + forearm.values.distinct().map { ImportBatchOrchestrator.ModelSource(it.sourceIdentity, WornForearm.ROLE, it.bytes) }
                        // Where a weapon or shield sits in the woman's hand (OsrsGripFit).
                        val femaleGrip =
                            if (entry.def.wearPos1 in setOf(OsrsGripFit.WEAPON_SLOT, OsrsGripFit.SHIELD_SLOT) && entry.def.maleModel0 >= 0 && entry.def.femaleModel0 >= 0) {
                                OsrsGripFit.femaleOffset(
                                    entry.def.wearPos1,
                                    entry.def.femaleOffset,
                                    Rev667ModelDecoder.decode(converted(entry.def.maleModel0)),
                                    Rev667ModelDecoder.decode(converted(entry.def.femaleModel0)),
                                )
                            } else null
                        ImportBatchOrchestrator.ItemSource(entry.identity, entry.name, allModels, expectedSha1) { local ->
                            encodeItem(
                                entry.def,
                                { upstream -> local.getValue("upstream_model:$upstream") },
                                entry.noted?.localId,
                                entry.spec.rev667Params,
                                dropped,
                                countItem = { upstream -> entries.first { it.identity == "upstream_item:$upstream" }.localId },
                                rev667StringParams = upstreamWornOps(entry.def) + entry.spec.rev667StringParams,
                                extraWornModels = forearm.mapValues { (_, piece) -> local.getValue(piece.sourceIdentity) },
                                femaleGrip = femaleGrip,
                            )
                        }
                    }
                }

            val result =
                ImportBatchOrchestrator.orchestrate(
                    targets = TARGETS,
                    batch = batch,
                    assetMapFile = File(ASSET_MAP),
                    modelSafeFreeStart = census.safeFreeRange.first,
                    modelSafeFreeEnd = census.safeFreeRange.last,
                    apply = apply,
                    modelCandidates = candidates,
                ) { plan ->
                    plan.items.zip(entries).forEach { (planned, entry) ->
                        check(planned.localId == entry.localId) { "${entry.name}: planned ${planned.localId} != expected ${entry.localId}" }
                        println(
                            "PLAN item ${planned.localId} '${entry.name}' <- ${entry.identity} bytes=${planned.bytes.size} " +
                                "models=${planned.models.map { "${it.source.sourceIdentity}->${it.localId}" }}",
                        )
                        println("  OPCODES ${ItemDefCodec.describeOpcodes(planned.bytes).joinToString(" ")}")
                        if (entry.notedOf == null && !entry.isCount) println("  UPSTREAM_PARAMS ${entry.def.params.toSortedMap()}")
                    }
                }
            dropped.distinct().forEach { println("DROPPED $it") }
            println("TRANSACTION ${result.transactionId} applied=${result.applyResult != null} finalized=${result.newlyFinalized.size} recovered=${result.recoveredAndFinalized.size}")

            // N462 12-11: --yml-only writes the items.yml entries of an already-imported batch without a cache write (the ToA batches
            // were imported without their items.yml, so e.g. Tumeken's shadow had no equipment metadata and could not be wielded).
            if ((apply || "--yml-only" in args) && ymlOut != null) {
                val library = CacheLibrary(TARGETS[0])
                val ranks =
                    try {
                        entries.filter { it.notedOf == null && !it.isCount && isWearable(it.def) }
                            // IMPORT-YML-RING-APPEARANCE (25-11): a wear slot + "Wear" is not enough - the client only ranks items
                            // with a worn model (opcode 23/25, or a lent/bought copy of one). A ring has none, and its "rank" is then
                            // the NEXT wearable's (Zenyte ring got the Zenyte amulet's 7055); such items get 0, like Berserker ring.
                            .associate {
                                val rank = WornAppearanceRankTool.rank(library, it.localId)
                                it.localId to (if (rank.targetQualifies) rank.rank else 0)
                            }
                    } finally {
                        library.close()
                    }
                // Count variants are client-side stack visuals, not player-facing items: no items.yml metadata.
                File(ymlOut).writeText(entries.filterNot { it.isCount }.joinToString("") { itemsYml(it, ranks[it.localId]) })
                println("YML_WRITTEN $ymlOut ranks=$ranks")
            }
        }
    }

    /**
     * Item opcode 114 / npc opcode 101 (contrast). Both clients decode the same signed byte times 5 (OSRS client
     * `ItemComposition`/`NPCComposition.decode`: `contrast = readByte() * 5`, open-osrs runescape-client; 2011scape-client
     * `ObjType.decode`: `contrast = g1b() * 5`, `NPCType.decode`: `diffusion = g1b() * 5`) and light with the same
     * `contrast + 768` (items) / `+ 850` (npcs) term, so the byte is copied unchanged. Until 2026-09-30 it was divided by 5
     * (read from RuneLite's cache `ItemLoader`, which keeps the raw byte): every imported item and npc had a fifth of its
     * OSRS contrast.
     */
    fun rev667Contrast(osrsContrast: Int): Int = osrsContrast.coerceIn(-128, 127)

    /** OSRS item lighting: `toModel(ambient + 64, contrast + 768, -50, -10, -50)` (open-osrs `ItemComposition`). */
    const val ITEM_CONTRAST_BASE = 768

    /** OSRS npc lighting: `toModel(ambient + 64, contrast + 850, -30, -50, -30)` (open-osrs `NPCComposition`; 667 `NPCType` the same). */
    const val NPC_CONTRAST_BASE = 850

    /**
     * Item opcode 113 / npc opcode 100 (ambient). The byte means something different in the two clients:
     *  - OSRS adds it to the directional light: lightness = L * (ambient + 64 + D cos a) >> 7 with
     *    D = 65536 / (contrastBase + 5 * contrastByte) (RuneLite `ItemSpriteFactory.light`: `dot / (var7 * magnitude) + ambient`,
     *    var7 = |light| * contrast >> 8, face normals scaled to 256 - the light length cancels);
     *  - every 667 toolkit multiplies the colour by it before lighting: lightness = L * (ambient + 64) >> 7, then the
     *    directional shading (2011scape-client `Model_Sub2.method4985` -> `Static468.method7648` for GL, `JavaModel` for
     *    software: `(colour & 0x7F) * ambient >> 7`).
     * Copying the OSRS byte therefore scales a 667 model by (ambient + 64) / 64 instead of shifting it: Blighted super
     * restore (OSRS ambient -55) was drawn at 9/64 = 14 % lightness - black (owner 2026-09-30).
     *
     * No 667 byte reproduces the additive term at every angle (the lighting models differ), so this matches the OSRS
     * brightness ratio against a neutral (ambient 0) model at the mean angle of the lit hemisphere (cos a = 1/2):
     * (a' + 64) / 64 = (a + 64 + D/2) / (64 + D/2). ADAPTED, not SOURCE: the mapping is derived, the inputs are sourced.
     */
    fun rev667Ambient(
        osrsAmbient: Int,
        osrsContrast: Int,
        contrastBase: Int,
    ): Int {
        if (osrsAmbient == 0) return 0
        val halfDirectional = 32768.0 / (contrastBase + osrsContrast * 5)
        return (64.0 * osrsAmbient / (64.0 + halfDirectional)).roundToInt().coerceIn(-128, 127)
    }

    /**
     * Whether the player's arms kit is left out while [def] is worn (667 `remove_arms`): OSRS wearPos2/3 = 6, as in OSRS. The
     * body then draws the arms itself down to mid-forearm; the lower forearm OSRS takes from the hands kit is added by
     * [WornForearm] (owner 2026-09-30: forearms under Eclipse / Crystal / Masori invisible).
     */
    fun removesArms(def: ModernItemDef): Boolean = 6 in setOf(def.wearPos2, def.wearPos3)

    /** Whether worn [model] of [def] is a female wear model; a mesh worn by both genders is refused (its fit differs per gender). */
    fun wornFemale(
        def: ModernItemDef,
        model: Int,
    ): Boolean {
        val female = model in setOf(def.femaleModel0, def.femaleModel1, def.femaleModel2)
        val male = model in setOf(def.maleModel0, def.maleModel1, def.maleModel2)
        check(female != male) { "${def.name}: worn mesh $model is ${if (female) "both a male and a female" else "neither a male nor a female"} wear model" }
        return female
    }

    /**
     * Worn-mesh opcode -> [WornForearm.Piece] for an OSRS item that hides the arms: the 667 bare forearm, per gender, when the
     * item's own worn meshes of that gender ([converted] = the mesh as written, on the 667 body) leave the lower forearm bare.
     */
    fun forearmOps(
        def: ModernItemDef,
        pieces: List<WornForearm.Piece>,
        converted: (Int) -> ByteArray,
    ): Map<Int, WornForearm.Piece> =
        pieces.mapNotNull { piece ->
            val ids = if (piece.female) listOf(def.femaleModel0, def.femaleModel1, def.femaleModel2) else listOf(def.maleModel0, def.maleModel1, def.maleModel2)
            val used = piece.wornOps.zip(ids).filter { it.second >= 0 }.map { it.first }.toSet()
            val meshes = ids.filter { it >= 0 }.map { Rev667ModelDecoder.decode(converted(it)) }
            WornForearm.opcodeFor(piece, used, meshes)?.let { it to piece }
        }.toMap()

    /**
     * The meshes an item draws on the player (male/female 0-2), which [OsrsBodyFrame] moves onto the 667 body. The inventory
     * model and the chathead models are not worn geometry; a mesh the item also uses as its inventory model is left alone.
     */
    fun wornModels(def: ModernItemDef): Set<Int> =
        setOf(def.maleModel0, def.maleModel1, def.maleModel2, def.femaleModel0, def.femaleModel1, def.femaleModel2)
            .filter { it >= 0 && it != def.inventoryModel }
            .toSet()

    /** Opcode 125/126 payload (x, y, z signed bytes) for an OSRS worn y offset, or null when there is none. */
    fun wornOffsetBytes(offset: Int): ByteArray? {
        if (offset == 0) return null
        require(offset in -128..127) { "worn offset $offset does not fit the 667 signed byte" }
        return byteArrayOf(0, offset.toByte(), 0)
    }

    private fun notedBytes(baseLocalId: Int): ByteArray =
        byteArrayOf(97, (baseLocalId ushr 8).toByte(), baseLocalId.toByte(), 98, (NOTE_TEMPLATE ushr 8).toByte(), NOTE_TEMPLATE.toByte(), 0)

    /** Rev-667 ObjType stream (2011scape-client `ObjType.decode`) from a decoded OSRS definition. */
    fun encodeItem(
        def: ModernItemDef,
        model: (Int) -> Int,
        notedLocalId: Int?,
        rev667Params: Map<Int, Int>,
        dropped: MutableList<String>,
        countItem: (Int) -> Int = { error("count variant $it has no local item") },
        rev667StringParams: Map<Int, String> = emptyMap(),
        extraWornModels: Map<Int, Int> = emptyMap(),
        /** Opcode 126 payload of a weapon or shield ([OsrsGripFit]); null = the plain OSRS byte. */
        femaleGrip: ByteArray? = null,
    ): ByteArray {
        val out: ByteBuf = Unpooled.buffer()
        fun u16(code: Int, value: Int) {
            out.writeByte(code)
            out.writeShort(value and 0xFFFF)
        }
        // N415: a model id above 0xFFFF (archive MODELS_EXT) does not fit opcode N's u16: the 78 client's wide opcode 240 sets that
        // field (g1 target opcode + g4 id), as ItemDefCodec writes it. A plain u16 silently truncated 66079 to 543 (wrong mesh).
        fun model16(code: Int, value: Int) {
            if (ModelArchive.isWide(value)) {
                require(value <= ModelArchive.MAX_MODEL_ID) { "model $value past ${ModelArchive.MAX_MODEL_ID}" }
                out.writeByte(ModelArchive.OBJ_WIDE_MODEL)
                out.writeByte(code)
                out.writeInt(value)
            } else u16(code, value)
        }
        fun str(code: Int, value: String) {
            out.writeByte(code)
            out.writeBytes(value.toByteArray(Charsets.ISO_8859_1))
            out.writeByte(0)
        }

        check(def.textureFind.isEmpty()) { "${def.name}: retexture tables use OSRS texture ids and are not mapped yet" }

        if (def.inventoryModel > 0) model16(1, model(def.inventoryModel))
        str(2, def.name)
        u16(4, def.zoom2d)
        u16(5, def.xan2d)
        u16(6, def.yan2d)
        if (def.zan2d != 0) u16(95, def.zan2d)
        u16(7, def.xOffset2d)
        u16(8, def.yOffset2d)
        when (def.stackable) {
            0 -> {}
            1 -> out.writeByte(11)
            // ModernItemDefDecoder stores OSRS opcode 160 as stackable=2. Its meaning is not established (it appears on
            // Deadman/LMS copies and on Ring of suffering (r)/(ri), which do not stack in-game), so it is not encoded.
            2 -> dropped += "${def.name}: OSRS opcode 160 (meaning unverified) not encoded"
            else -> error("${def.name}: stackable=${def.stackable} has no 667 equivalent")
        }
        out.writeByte(12)
        out.writeInt(def.cost)
        if (def.members) out.writeByte(16)
        listOf(
            23 to def.maleModel0, 24 to def.maleModel1, 25 to def.femaleModel0, 26 to def.femaleModel1,
            78 to def.maleModel2, 79 to def.femaleModel2, 90 to def.maleHeadModel, 91 to def.femaleHeadModel,
            92 to def.maleHeadModel2, 93 to def.femaleHeadModel2,
        ).filter { it.second >= 0 }.also { own ->
            extraWornModels.keys.forEach { code -> check(own.none { it.first == code }) { "${def.name}: opcode $code is already a worn mesh" } }
        }.forEach { (code, id) -> model16(code, model(id)) }
        // Local meshes the item wears besides its own (WornForearm): opcode -> local model id.
        extraWornModels.forEach { (code, id) -> model16(code, id) }
        def.groundOptions.forEachIndexed { i, op -> if (op != null) str(30 + i, op) }
        def.inventoryOptions.forEachIndexed { i, op -> if (op != null) str(35 + i, op) }
        if (def.colorFind.isNotEmpty()) {
            out.writeByte(40)
            out.writeByte(def.colorFind.size)
            def.colorFind.indices.forEach {
                out.writeShort(def.colorFind[it])
                out.writeShort(def.colorReplace[it])
            }
        }
        // Opcodes 100-109 (ObjType.decode: countobj u16 + countco u16) -> local ids of the imported count variants.
        def.countObj.indices.filter { def.countObj[it] != 0 }.forEach { i ->
            out.writeByte(100 + i)
            out.writeShort(countItem(def.countObj[i]))
            out.writeShort(def.countCo[i])
        }
        if (def.geTradeable) out.writeByte(65)
        if (notedLocalId != null) u16(97, notedLocalId)
        if (def.resizeX != 128) u16(110, def.resizeX)
        if (def.resizeY != 128) u16(111, def.resizeY)
        if (def.resizeZ != 128) u16(112, def.resizeZ)
        val ambient = rev667Ambient(def.ambient, def.contrast, ITEM_CONTRAST_BASE)
        if (ambient != def.ambient) dropped += "${def.name}: ambient ${def.ambient} -> $ambient (OSRS additive -> 667 multiplicative lighting)"
        if (ambient != 0) {
            out.writeByte(113)
            out.writeByte(ambient)
        }
        if (def.contrast != 0) {
            val contrast = rev667Contrast(def.contrast)
            if (contrast != 0) {
                out.writeByte(114)
                out.writeByte(contrast)
            }
        }
        if (def.team != 0) {
            out.writeByte(115)
            out.writeByte(def.team)
        }
        // OSRS translates the worn mesh by (0, offset, 0) in OSRS units. Rev 667 opcode 125/126 (`ObjType.manwearyoff` /
        // `womanwearyoff`) is a signed byte the client multiplies by 4 into its fine units - exactly the OSRS unit - so the byte
        // IS the OSRS offset. Owner 2026-09-29 (OSRS gear clipping): this used to write offset / 4, so every female ballista,
        // blowpipe, ward, tome and bow sat 8 instead of 24 units lower. A weapon or shield of the woman: OsrsGripFit.
        listOf(125 to wornOffsetBytes(def.maleOffset), 126 to (femaleGrip ?: wornOffsetBytes(def.femaleOffset))).forEach { (code, payload) ->
            payload?.let {
                out.writeByte(code)
                out.writeBytes(it)
            }
        }
        if (isWearable(def)) {
            // Cursor opcodes every wearable 667 item carries (Rune sword, Amulet of fury, Dragon defender).
            out.writeByte(127)
            out.writeByte(2)
            out.writeShort(45)
            out.writeByte(129)
            out.writeByte(1)
            out.writeShort(51)
        }
        if (rev667Params.isNotEmpty() || rev667StringParams.isNotEmpty()) {
            // 667 ObjType opcode 249: count, then per param a string flag (1 = string), a medium id and the value.
            out.writeByte(249)
            out.writeByte(rev667Params.size + rev667StringParams.size)
            rev667Params.forEach { (id, value) ->
                out.writeByte(0)
                out.writeMedium(id)
                out.writeInt(value)
            }
            rev667StringParams.forEach { (id, value) ->
                out.writeByte(1)
                out.writeMedium(id)
                out.writeBytes(value.toByteArray(Charsets.ISO_8859_1))
                out.writeByte(0)
            }
        }
        out.writeByte(0)
        val bytes = ByteArray(out.readableBytes())
        out.readBytes(bytes)
        out.release()
        return bytes
    }

    private fun itemsYml(
        entry: Entry,
        appearanceId: Int?,
    ): String {
        val def = entry.def
        val sb = StringBuilder()
        sb.append("- id: ${entry.localId}\n")
        if (entry.notedOf != null) {
            sb.append("  name: \"${entry.notedOf.def.name}\"\n")
            sb.append("  examine: \"Swap this note at any bank for the equivalent item.\"\n")
            sb.append("  tradeable: ${entry.notedOf.def.tradeable}\n")
            sb.append("  weight: 0.0\n")
            sb.append("  equipment: null\n")
            return sb.toString()
        }
        fun p(id: Int) = (def.params[id] as? Int) ?: 0
        sb.append("  name: \"${def.name}\"\n")
        sb.append("  examine: \"${def.examine ?: ""}\"\n")
        sb.append("  tradeable: ${def.tradeable}\n")
        sb.append("  weight: ${def.weight / 1000.0}\n")
        if (!isWearable(def)) {
            sb.append("  equipment: null\n")
            return sb.toString()
        }
        val reqs =
            listOf(434 to 436, 435 to 437).filter { def.params.containsKey(it.first) && def.params.containsKey(it.second) }
                .joinToString(", ") { "{'skill': ${p(it.first)}, 'level': ${p(it.second)}}" }
        sb.append("  equipment:\n")
        sb.append("    equip_slot: ${def.wearPos1}\n")
        // OSRS wearPos2/3 name the body parts a worn item hides: 5 = shield slot (two-handed, 667 equip_type 5 as on
        // the Twisted bow), 6 = arms, 8 = hair, 11 = jaw - the 667 remove_arms/remove_head/remove_beard flags
        // (Rune platebody: arms; Rune full helm: head + beard; Berserker helm: head).
        val hidden = setOf(def.wearPos2, def.wearPos3)
        sb.append("    equip_type: ${if (5 in hidden) 5 else -1}\n")
        sb.append("    appearance_id: ${checkNotNull(appearanceId)}\n")
        sb.append("    remove_head: ${8 in hidden}\n    remove_beard: ${11 in hidden}\n    remove_arms: ${removesArms(def)}\n")
        if (9 in hidden) sb.append("    remove_hands: true\n")
        sb.append("    weapon_type: ${entry.spec.weaponType}\n")
        sb.append("    attack_speed: ${if (def.params.containsKey(14)) p(14) else 4}\n")
        listOf("attack_stab", "attack_slash", "attack_crush", "attack_magic", "attack_ranged", "defence_stab", "defence_slash", "defence_crush", "defence_magic", "defence_ranged")
            .forEachIndexed { i, key -> sb.append("    $key: ${p(i)}\n") }
        sb.append("    summoning: 0\n")
        sb.append("    melee_strength: ${p(10)}\n")
        sb.append("    prayer: ${p(11)}\n")
        // Gear carries ranged strength in param 189 (Twisted bow 20, Necklace of anguish 5); ammunition (wearPos 13) in
        // param 12 (Dragon bolts 122 = OSRS Wiki "Dragon bolts" +122).
        // Thrown weapons and the Toxic blowpipe carry it in param 12 on the weapon slot too (Dragon dart 35, Amethyst dart
        // 28, Toxic blowpipe 20 = OSRS Wiki item pages), so 189 wins only when present.
        val rangedStrength = if (def.params.containsKey(189)) p(189) else p(12)
        sb.append("    ranged_strength: $rangedStrength\n")
        // Param 299 is magic damage in tenths of a percent (Occult necklace 50 = 5 %, Seers ring (i) 5 = 0.5 %);
        // items.yml keeps that precision as a decimal percentage.
        sb.append("    magic_damage: ${p(299) / 10.0}\n")
        sb.append("    attack_audio: ${entry.spec.attackAudio}\n")
        if (reqs.isNotEmpty()) sb.append("    skill_reqs: [$reqs]\n")
        sb.append("    absorb_melee: 0\n    absorb_magic: 0\n    absorb_ranged: 0\n")
        return sb.toString()
    }
}
