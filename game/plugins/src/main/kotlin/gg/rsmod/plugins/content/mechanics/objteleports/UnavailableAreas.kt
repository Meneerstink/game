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
    )
}
