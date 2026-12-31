package gg.rsmod.plugins.content.skills.hunter

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.cfg.Objs

/**
 * OPERATIE FINAL STAP 3/4 (census 28-11, work/claude-scripts/census/hunter/hunter-census.tsv): Hunter as in OSRS. A laid trap
 * catches a REAL creature that walks within [HunterCreatures.LURE_RANGE] of it, so the creature's spawns decide where it can be
 * caught (Feldip, Piscatoris, Rellekka, Uzer - spawns_*.plugin.kts) instead of the old 'best creature for your level anywhere'.
 * Level, experience, loot and the catch-chance curve (low/high out of 256, Skilling success chart) are the OSRS Wiki infoboxes of
 * each creature (Crimson swift, Golden warbler, Copper longtail, Cerulean twitch, Tropical wagtail, Chinchompa (Hunter),
 * Carnivorous chinchompa, Ferret). Experience is the plain OSRS value: the Deadman bracket rate is applied by addXp (N92), the old
 * table had a fixed x3.5-x7 baked in on top of it.
 */
data class HunterCreature(
    val name: String,
    val npcs: Set<Int>,
    val trapItem: Int,
    val caughtObj: Int,
    val level: Int,
    val xp: Double,
    val low: Int,
    val high: Int,
    /** Item to amount range; every entry is always given. */
    val loot: List<Pair<Int, IntRange>>,
    /** Only a trap with this item in it draws the creature (0 = any trap). */
    val bait: Int = 0,
    /** The trap itself is used up by the catch (the imp keeps the magic box). */
    val keepsTrap: Boolean = false,
)

object HunterCreatures {
    /** OSRS: an animal near a laid trap is drawn to it (aggression-style lure, Mod Ash on box traps) and walks to it; the catch roll
     *  happens once it stands next to the trap. Bot proof 28-11: Feldip swifts stand 5-7 tiles from their spawn, so 8. */
    const val LURE_RANGE = 8

    /** Ticks between catch attempts: OSRS box traps try every 3 ticks (Box trap wiki, Mechanics). */
    const val ATTEMPT_TICKS = 3

    /** A caught creature is gone until it respawns at its spawn. */
    const val RESPAWN_TICKS = 25

    const val SNARE_SET = Objs.BIRD_SNARE_19175
    const val SNARE_COLLAPSED = Objs.BIRD_SNARE_19174
    const val BOX_SET = Objs.BOX_TRAP_19187
    const val MAGIC_BOX_SET = Objs.MAGIC_BOX_19223

    /** The object a laid trap item becomes. */
    val SET_OBJECTS = mapOf(
        Items.BIRD_SNARE to SNARE_SET, Items.BOX_TRAP to BOX_SET, Items.MAGIC_BOX to MAGIC_BOX_SET, Items.RABBIT_SNARE to RabbitSnaring.SNARE_SET,
    )

    /** What a box trap can be baited with (donor darkan BoxStyleTrap.VALID_BAITS; monkey nuts bait nothing that lives here). */
    val BAITS = setOf(Items.PAPAYA_FRUIT, Items.RAW_PAWYA_MEAT)

    /** OSRS npc 2912 'Black chinchompa', imported by OsrsNpcImportTool batch hunter-black-chin (29-11) as 667 npc 15379. */
    const val BLACK_CHINCHOMPA_NPC = 15379

    private fun bird(
        name: String,
        npc: Int,
        obj: Int,
        level: Int,
        xp: Double,
        low: Int,
        high: Int,
        feather: Int,
    ) = HunterCreature(
        name, setOf(npc), Items.BIRD_SNARE, obj, level, xp, low, high,
        listOf(Items.BONES to 1..1, Items.RAW_BIRD_MEAT to 1..1, feather to 5..10),
    )

    val ALL =
        listOf(
            bird("Crimson swift", Npcs.CRIMSON_SWIFT, Objs.BIRD_SNARE_19180, 1, 34.0, 100, 420, Items.RED_FEATHER),
            bird("Golden warbler", Npcs.GOLDEN_WARBLER, Objs.BIRD_SNARE_19184, 5, 47.0, 92, 400, Items.YELLOW_FEATHER),
            bird("Copper longtail", Npcs.COPPER_LONGTAIL, Objs.BIRD_SNARE_19186, 9, 61.2, 85, 390, Items.ORANGE_FEATHER),
            bird("Cerulean twitch", Npcs.CERULEAN_TWITCH, Objs.BIRD_SNARE_19182, 11, 64.5, 82, 380, Items.BLUE_FEATHER),
            bird("Tropical wagtail", Npcs.TROPICAL_WAGTAIL, Objs.BIRD_SNARE_19178, 19, 95.2, 75, 370, Items.STRIPY_FEATHER),
            // Ferret: level 27 / 115.2 xp (Wiki Ferret (Hunter)); the Wiki has no success chart, the catch chance 70/310 is the OSRS
            // dbrow hunter_ferret from donor friendscape HunterTrapTables.kt:117 (was our own pick 40/270, DONORS-HERCONTROLE-ALLES-1712).
            HunterCreature(
                "Ferret", setOf(Npcs.FERRET), Items.BOX_TRAP, Objs.SHAKING_BOX_19191, 27, 115.2, 70, 310,
                listOf(Items.FERRET to 1..1),
            ),
            HunterCreature(
                "Grey chinchompa", setOf(Npcs.CHINCHOMPA_5079), Items.BOX_TRAP,
                Objs.SHAKING_BOX, 53, 198.4, 6, 268, listOf(Items.CHINCHOMPA to 1..1),
            ),
            HunterCreature(
                "Red chinchompa", setOf(Npcs.CARNIVOROUS_CHINCHOMPA), Items.BOX_TRAP, Objs.SHAKING_BOX_19190, 63, 265.0, -78, 228,
                listOf(Items.RED_CHINCHOMPA to 1..1),
            ),
            // HUNTER-GATEN 29-11: Black chinchompa (Hunter) - level 73, 315 xp, the same catch rate as the carnivorous chinchompa
            // (OSRS Wiki: 'Carnivorous and Black Chinchompas have the same catch rate'); Wilderness only, so +1 trap (maxTraps).
            HunterCreature(
                "Black chinchompa", setOf(BLACK_CHINCHOMPA_NPC), Items.BOX_TRAP, Objs.SHAKING_BOX_28557, 73, 315.0, -78, 228,
                listOf(Items.BLACK_CHINCHOMPA to 1..1),
            ),
            // HUNTER-GATEN net traps (OSRS Net trap wiki 'Salamander catch chance' chart + the (Hunter) infoboxes). The caught
            // object comes from the young tree ([NetTraps]), not from the creature: caughtObj -1.
            net("Swamp lizard", Npcs.SWAMP_LIZARD, 29, 152.0, 52, 360, Items.SWAMP_LIZARD),
            net("Orange salamander", Npcs.ORANGE_SALAMANDER, 47, 224.0, 16, 288, Items.ORANGE_SALAMANDER),
            net("Red salamander", Npcs.RED_SALAMANDER, 59, 272.0, 0, 240, Items.RED_SALAMANDER),
            net("Black salamander", Npcs.BLACK_SALAMANDER, 67, 319.2, 0, 212, Items.BLACK_SALAMANDER),
            // HUNTER-GATEN deadfall (OSRS Deadfall wiki + kebbit infoboxes: level/xp/loot; donor 2009scape Traps.DEAD_FALL for the
            // 667 'Boulder - Check' objects). low/high: the 'catch chance' chart of each kebbit on the OSRS
            // Wiki (31-12-2026, without bait or smoke); it was our own pick before.
            deadfall("Wild kebbit", Npcs.WILD_KEBBIT, Objs.BOULDER_19218, 23, 128.0, 29, 385, Items.KEBBIT_CLAWS),
            deadfall("Barb-tailed kebbit", Npcs.BARBTAILED_KEBBIT, Objs.BOULDER_19217, 33, 168.0, -220, 1037, Items.BARBTAIL_HARPOON),
            deadfall("Prickly kebbit", Npcs.PRICKLY_KEBBIT, Objs.BOULDER_19215, 37, 204.0, -70, 331, Items.KEBBIT_SPIKE),
            // Audit 30-12: three creatures of the 667 world stood there without a way to catch them, and Aleck sold a magic box that did
            // nothing. Levels, experience, objects, loot and chances: donor darkan BoxHunterType.java + data/npcs/drops/hunter.
            HunterCreature(
                "Wimpy bird", setOf(Npcs.WIMPY_BIRD), Items.BIRD_SNARE, Objs.BIRD_SNARE_29165, 39, 167.0, 60, 321,
                listOf(Items.BONES to 1..1, Items.RAW_BIRD_MEAT to 1..1, Items.WIMPY_FEATHER to 5..10),
            ),
            HunterCreature(
                "Pawya", setOf(Npcs.PAWYA), Items.BOX_TRAP, Objs.SHAKING_BOX_28558, 66, 400.0, 100, 215,
                listOf(Items.RAW_PAWYA_MEAT to 1..1, Items.BONES to 1..1), bait = Items.PAPAYA_FRUIT,
            ),
            HunterCreature(
                "Grenwall", setOf(Npcs.GRENWALL), Items.BOX_TRAP, Objs.SHAKING_BOX_28567, 77, 1100.0, 15, 130,
                listOf(Items.GRENWALL_SPIKES to 18..21, Items.BONES to 1..1), bait = Items.RAW_PAWYA_MEAT,
            ),
            HunterCreature(
                "Imp", setOf(Npcs.IMP), Items.MAGIC_BOX, Objs.MAGIC_BOX_19226, 71, 450.0, 15, 130,
                listOf(Items.IMPINABOX_2 to 1..1), keepsTrap = true,
            ),
            deadfall("Sabre-toothed kebbit", Npcs.SABRETOOTHED_KEBBIT, Objs.BOULDER_19216, 51, 200.0, -434, 820, Items.KEBBIT_TEETH),
        )

    private fun deadfall(
        name: String,
        npc: Int,
        obj: Int,
        level: Int,
        xp: Double,
        low: Int,
        high: Int,
        item: Int,
    ) = HunterCreature(name, setOf(npc), Deadfalls.TRAP_ITEM, obj, level, xp, low, high, listOf(Items.BONES to 1..1, item to 1..1))

    private fun net(
        name: String,
        npc: Int,
        level: Int,
        xp: Double,
        low: Int,
        high: Int,
        item: Int,
    ) = HunterCreature(name, setOf(npc), NetTraps.TRAP_ITEM, -1, level, xp, low, high, listOf(item to 1..1))

    private val byNpc = ALL.flatMap { c -> c.npcs.map { it to c } }.toMap()

    fun byNpc(npc: Int): HunterCreature? = byNpc[npc]

    fun byCaughtObj(obj: Int): HunterCreature? = if (obj < 0) null else ALL.firstOrNull { it.caughtObj == obj }

    /** OSRS Box trap / Bird snare wiki: traps at once by Hunter level (1: 2, 40: 3, 60: 4, 80: 5), one more in the Wilderness. */
    fun maxTraps(
        level: Int,
        wilderness: Boolean,
    ): Int = (if (level >= 80) 5 else if (level >= 60) 4 else if (level >= 40) 3 else 2) + if (wilderness) 1 else 0
}

/**
 * HUNTER-GATEN net traps (OSRS Net trap wiki): 'Set-trap' on a young tree with a rope and a small fishing net (Hunter 29); the tree
 * becomes a set net trap (Dismantle), a caught salamander makes it a full one (Check: salamander + rope + net back). A collapse puts
 * the rope and the net on the ground. 667 cache blocks (ObjectDefProbeTool 28-11): each tree has a 1x2 'Net trap' with option
 * Dismantle (set) and one with option Check (caught); the other two of each block are the springing animations.
 */
data class NetTree(val tree: Int, val set: Int, val caught: Int)

object NetTraps {
    const val LEVEL = 29
    const val TRAP_ITEM = Items.SMALL_FISHING_NET

    val RETURNS = listOf(Items.ROPE, Items.SMALL_FISHING_NET)

    val TREES =
        listOf(
            NetTree(Objs.YOUNG_TREE_19679, Objs.NET_TRAP_19661, Objs.NET_TRAP_19659), // Canifis swamp (swamp lizards)
            NetTree(Objs.YOUNG_TREE_19663, Objs.NET_TRAP_19669, Objs.NET_TRAP_19667), // Ourania (red salamanders)
            NetTree(Objs.YOUNG_TREE_19671, Objs.NET_TRAP_19677, Objs.NET_TRAP_19675),
            NetTree(Objs.YOUNG_TREE_19652, Objs.NET_TRAP_19657, Objs.NET_TRAP_19654),
        )

    fun byTree(id: Int): NetTree? = TREES.firstOrNull { it.tree == id }
}

/**
 * HUNTER-GATEN deadfall (OSRS Deadfall wiki; donor 2009scape DeadfallSetting): 'Set-trap' on a Boulder (19205 / 28935) with a knife
 * and logs (Hunter 23, one log is used up); the boulder becomes a set Deadfall (Dismantle), a caught kebbit makes it the kebbit's
 * 'Boulder - Check' object (HunterCreature.caughtObj). Check = bones + the kebbit's part; the knife stays, the log is gone (also on
 * Dismantle and collapse - our own pick, BUGLIJST sectie 3 DEADFALL-KANS). [NetTree.caught] = -1: the creature decides the object.
 */
object Deadfalls {
    const val LEVEL = 23
    /** Lure marker for [HunterCreature.trapItem]/[Hunter.ActiveTrap.trapItem]: nothing is given back. */
    const val TRAP_ITEM = Items.KNIFE

    val BOULDERS = listOf(NetTree(Objs.BOULDER_19205, Objs.DEADFALL, -1), NetTree(Objs.BOULDER_28935, Objs.DEADFALL_TRAP, -1))

    val LOGS = listOf(
        Items.LOGS, Items.OAK_LOGS, Items.WILLOW_LOGS, Items.TEAK_LOGS, Items.ARCTIC_PINE_LOGS, Items.MAPLE_LOGS,
        Items.MAHOGANY_LOGS, Items.YEW_LOGS, Items.MAGIC_LOGS,
    )

    fun byBoulder(id: Int): NetTree? = BOULDERS.firstOrNull { it.tree == id }
}

/**
 * OSRS butterflies (Ruby harvest, Sapphire glacialis, Snowy knight, Black warlock wiki infoboxes): caught with a butterfly (insect)
 * net; with a butterfly jar the jar becomes the butterfly item, without one it is released (experience only). Only the black warlock
 * page has a success chart (insect net 20/296, magic net 40/316); the other three use the same curve.
 */
data class Butterfly(val name: String, val npc: Int, val jarred: Int, val level: Int, val xp: Double)

object Butterflies {
    val ALL =
        listOf(
            Butterfly("Ruby harvest", Npcs.RUBY_HARVEST, Items.RUBY_HARVEST, 15, 24.0),
            Butterfly("Sapphire glacialis", Npcs.SAPPHIRE_GLACIALIS, Items.SAPPHIRE_GLACIALIS, 25, 34.0),
            Butterfly("Snowy knight", Npcs.SNOWY_KNIGHT, Items.SNOWY_KNIGHT, 35, 44.0),
            Butterfly("Black warlock", Npcs.BLACK_WARLOCK, Items.BLACK_WARLOCK, 45, 54.0),
        )

    fun byNpc(npc: Int): Butterfly? = ALL.firstOrNull { it.npc == npc }
}
