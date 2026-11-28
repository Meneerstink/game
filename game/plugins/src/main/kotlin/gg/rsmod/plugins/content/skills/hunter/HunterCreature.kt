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
            // Ferret: level 27 / 115.2 xp (Wiki Ferret (Hunter)); the Ferret page has NO success chart - 40/270 is our own pick between the
            // tropical wagtail and the grey chinchompa curves (BUGLIJST HUNTER-CORE).
            HunterCreature(
                "Ferret", setOf(Npcs.FERRET), Items.BOX_TRAP, Objs.SHAKING_BOX_19191, 27, 115.2, 40, 270,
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
        )

    private val byNpc = ALL.flatMap { c -> c.npcs.map { it to c } }.toMap()

    fun byNpc(npc: Int): HunterCreature? = byNpc[npc]

    fun byCaughtObj(obj: Int): HunterCreature? = ALL.firstOrNull { it.caughtObj == obj }

    /** OSRS Box trap / Bird snare wiki: traps at once by Hunter level (1: 2, 40: 3, 60: 4, 80: 5), one more in the Wilderness. */
    fun maxTraps(
        level: Int,
        wilderness: Boolean,
    ): Int = (if (level >= 80) 5 else if (level >= 60) 4 else if (level >= 40) 3 else 2) + if (wilderness) 1 else 0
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
