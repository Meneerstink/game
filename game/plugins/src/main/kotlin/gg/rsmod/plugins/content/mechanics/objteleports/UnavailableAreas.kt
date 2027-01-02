package gg.rsmod.plugins.content.mechanics.objteleports

import gg.rsmod.plugins.api.cfg.Objs

/**
 * SWEEP-LOCS-LADDERS 04/06/08/09 (owner 09-12 klikvraag 10, ladders to areas not in our map: 'Nette melding geven' - a text like
 * 'This area is not available yet.' instead of 'Nothing interesting happens.'): stairs and ladders whose OSRS destination (mejrs
 * data_osrs transports) lies in a map square or minigame we do not have. The op stays, the player gets this line and stays put.
 *  - 20226 Barbarian Outpost ladder -> Barbarian Assault lobby 2593,5261 (no minigame, no return ladder 20227 in the 667 map)
 *  - 26017 Seers' Village courthouse stairs -> the trial instance 1821,4271 (King's Ransom; no safe return yet)
 *  - 11309 ship's ladder at Mos Le'Harmless 3678,2948,1 -> the lower deck 3677,2948,0 (only water in the 667 map)
 * When an area is imported, its row moves to the object-teleport table and leaves this list.
 */
object UnavailableAreas {
    const val MESSAGE = "This area is not available yet."

    /** Loc id -> its op (lower case, as the 667 cache names it). */
    val LOCS: Map<Int, String> = linkedMapOf(
        Objs.LADDER_20226 to "climb-down",
        Objs.STAIRS_26017 to "climb-down",
        Objs.SHIPS_LADDER_11309 to "climb-down",
        // 01-01-2027: entrances clicked by bots, nothing happened; no OSRS or donor route on any tile. 52849-52863 are the
        // resource dungeons of Dungeoneering, the others belong to quests we do not have.
        Objs.CAVE_ENTRANCE_41900 to "enter", 39204 to "enter", Objs.HATCHWAY to "enter", 44203 to "enter", 61575 to "enter", 61578 to "enter",
        Objs.ENTRANCE_57050 to "enter", 52639 to "climb-into", 30062 to "climb-down", Objs.HOLE_27186 to "enter", Objs.TRAPDOOR_52309 to "enter",
        Objs.CRACK to "enter", Objs.CRACK_5794 to "enter", Objs.CRACK_5795 to "enter", Objs.CRACK_5796 to "enter", Objs.CRACK_5797 to "enter",
        Objs.CRACK_5798 to "enter", Objs.CRACK_21800 to "enter",
        12771 to "enter", 30561 to "enter", 48496 to "climb-down", 12031 to "enter", 20979 to "enter", 23096 to "enter",
        61137 to "squeeze-through", 12944 to "push",
        43014 to "enter", // SPELER-20270102-29: the Uzer Mastaba, the pyramid of Missing My Mummy
    ) + (Objs.MYSTERIOUS_ENTRANCE_52849..Objs.MYSTERIOUS_ENTRANCE_52863).associateWith { "enter" }

    /** Scenery of a minigame that is not open, as [UnavailableNpcs]: All Fired Up. */
    val MINIGAME_LOCS: Map<Int, String> = linkedMapOf(
        Objs.UNLIT_BEACON to "add-logs", Objs.UNLIT_BEACON_38433 to "add-logs", Objs.UNLIT_BEACON_38437 to "add-logs",
    ) + (Objs.CHEST_55344..Objs.CHEST_55357).associateWith { "open" } + // one next to every beacon
        // 01-01-2027, clicked by bots: the chests of Shades of Mort'ton, the doors of the Mage Training Arena and the Theatre of Blood.
        (Objs.BRONZE_CHEST..4130).associateWith { "open" } + (Objs.TELEKINETIC_TELEPORT..Objs.EXIT_TELEPORT).associateWith { "enter" } +
        mapOf(10721 to "enter", 64063 to "enter")

    /** Scenery of something else we do not have: the seed vault of the Farming Guild, the altars of Arceuus. */
    val OTHER_LOCS: List<Pair<Int, String>> = listOf(
        69050 to "open", 69614 to "bind", 69616 to "bind", 69615 to "venerate",
        // 01-01-2027: the saw and the logs of the Sawmill training, the boards of Ver Sinhaza.
        46317 to "take-saw", 46297 to "take-log", 46297 to "take-logs(many)", 64064 to "read", 64319 to "read",
        72997 to "go-through", // The Warrens, the headquarters behind Devan Rutter: The Queen of Thieves, a quest we do not have
        23096 to "excavate", // the statue east of Varrock, before its "enter" above
    )

    /**
     * SWEEP-LOCS-LADDERS 11/13 (same owner choice 09-12 'Nette melding geven'; praat-chat 17-12: apply it per TILE): 667-only
     * stairs and ladders that do not exist in OSRS (probe work/claude-scripts/probes/ladder_osrs_plek.py, OSRS cache 2686: no
     * climbable loc within 2 tiles, or the map square is not in OSRS). Per tile, because 287 / 20356 / 39191 / 46936 have a
     * sourced route on other tiles. Checked by [ObjectTeleports.tryTeleport] AFTER the table, so a route always wins.
     */
    val TILES: Set<Placed> = setOf(
        Placed(287, 2663, 2675, 1), // ship ladder, OSRS: nothing climbable there
        Placed(287, 3042, 3198, 1), // ship in Port Sarim: below deck is only water, you stood stuck in it
        Placed(20356, 3260, 2781, 0), Placed(20356, 3260, 2788, 0), // Sophanem, OSRS: no ladder at these two
        Placed(28444, 3432, 9259, 1), Placed(28444, 3434, 9264, 1), // OSRS: no locs in this spot
        Placed(39191, 3241, 9990, 1), // OSRS: no locs; the plane-0 39191 keeps its batch-17 route
        Placed(41383, 3017, 9922, 1), // OSRS: nothing climbable
        Placed(43790, 4231, 5920, 0), Placed(43790, 4231, 5942, 0), Placed(43790, 4245, 5920, 0), // map square not in OSRS
        Placed(43790, 4245, 5942, 0), Placed(43790, 3998, 5922, 0), Placed(43790, 3870, 5922, 0),
        Placed(43899, 2425, 2827, 0), // OSRS: no locs
        Placed(46936, 3744, 5288, 0), // map square not in OSRS; 46936 at 3809,5276 keeps its batch-6 route
        Placed(63376, 3154, 3743, 0), // wilderness, OSRS: LADDER_BROKEN 17028 (no way down)
        Placed(64375, 3682, 3231, 0), // Ver Sinhaza, OSRS: the ToB-quest crypt entrance (area not in our map)
        // 01-01-2027: clicked by bots from every side, nothing happened; no OSRS or donor route.
        Placed(27543, 2581, 9852, 0), // Waterfall dungeon
        Placed(32015, 2555, 9658, 0), // Clock tower cellar
        Placed(12622, 2758, 2735, 1), Placed(12622, 2760, 2737, 1), Placed(12622, 2761, 2738, 1), // Ape Atoll course, the vine is used from the tree
        Placed(12622, 2764, 2741, 1), Placed(12622, 2766, 2743, 1), Placed(12622, 2768, 2745, 1),
        Placed(44208, 2839, 3855, 0), Placed(44207, 2812, 10263, 0), // the ritual site in the north
        Placed(40900, 2004, 4396, 0), Placed(40901, 2097, 4406, 0),
        Placed(20056, 2932, 4719, 0), Placed(22936, 2483, 4301, 1), Placed(24360, 1865, 5550, 0),
        Placed(27866, 4319, 5474, 0), Placed(37625, 2334, 5737, 0),
        Placed(63710, 3293, 3746, 0), // Wilderness Slayer Cave (not in our map)
        Placed(70662, 1464, 3568, 0), Placed(70663, 1582, 3428, 0), Placed(72820, 1772, 9980, 0), // Kourend
    )

    /**
     * 31221 'Tunnel entrance' (Go-through-wall): wall decor on ~60 tiles (TzHaar, GWD, MM2); OSRS has cave wall there. Every tile
     * without a table route (the TzHaar cave exit tiles in batch-8 have one) gets the line.
     */
    val ALL_UNROUTED_TILES: Set<Int> = setOf(31221)

    data class Placed(val id: Int, val x: Int, val z: Int, val height: Int)

    /** What a click with [option] on a loc of these lists says; null for every other loc. */
    fun lineFor(ids: Set<Int>, option: String?): String? {
        val wanted = option?.lowercase() ?: return null
        return when {
            ids.any { LOCS[it] == wanted } -> MESSAGE
            ids.any { MINIGAME_LOCS[it] == wanted } -> UnavailableNpcs.MINIGAME
            OTHER_LOCS.any { (id, name) -> id in ids && name == wanted } -> UnavailableNpcs.OTHER
            else -> null
        }
    }

    fun isUnavailable(ids: Set<Int>, x: Int, z: Int, height: Int): Boolean =
        ids.any { it in ALL_UNROUTED_TILES || Placed(it, x, z, height) in TILES }
}
