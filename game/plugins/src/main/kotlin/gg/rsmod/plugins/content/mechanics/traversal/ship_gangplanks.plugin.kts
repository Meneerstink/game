package gg.rsmod.plugins.content.mechanics.traversal

import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction

/**
 * Night run 26-12: every moored ship has a gangplank with "Cross", and most of them answered "Nothing interesting happens".
 * OSRS puts the player on the deck (plane 1) from the quay and back on the quay from the deck. Tiles = the OSRS transports of the
 * RuneLite plugin Shortest Path (transports.tsv, "Cross Gangplank"); same tiles as the ships of Captain Barnaby that did work.
 */
class ShipGangplank(val planks: List<Int>, val quay: Tile, val deck: Tile)

val SHIP_GANGPLANKS =
    listOf(
        ShipGangplank(listOf(2081, 2082), Tile(2956, 3146), Tile(2956, 3143, 1)), // Musa Point
        ShipGangplank(listOf(2083, 2084), Tile(3029, 3217), Tile(3032, 3217, 1)), // Port Sarim, Karamja ship
        ShipGangplank(listOf(2412, 2413), Tile(3048, 3234), Tile(3048, 3231, 1)), // Port Sarim, Entrana ship
        ShipGangplank(listOf(2414, 2415), Tile(2834, 3335), Tile(2834, 3332, 1)), // Entrana
        ShipGangplank(listOf(2593, 2594), Tile(3047, 3204), Tile(3047, 3207, 1)), // Port Sarim, Lady Lumbridge (Dragon Slayer)
        ShipGangplank(listOf(14304, 14305), Tile(3041, 3202), Tile(3041, 3199, 1)), // Port Sarim, Void Knights' ship
        ShipGangplank(listOf(17392, 17393), Tile(3702, 3503), Tile(3705, 3503, 1)), // Port Phasmatys
        ShipGangplank(listOf(17394, 17395), Tile(2792, 3414), Tile(2792, 3417, 1)), // Catherby
        ShipGangplank(listOf(17396, 17397), Tile(3001, 3032), Tile(2998, 3032, 1)), // Shipyard
        ShipGangplank(listOf(17398, 17399), Tile(2954, 3158), Tile(2957, 3158, 1)), // Musa Point, charter ship
        ShipGangplank(listOf(17400, 17401), Tile(2760, 3238), Tile(2763, 3238, 1)), // Brimhaven
        ShipGangplank(listOf(17402, 17403), Tile(2674, 3144), Tile(2674, 3141, 1)), // Port Khazard
        ShipGangplank(listOf(17404, 17405), Tile(3038, 3192), Tile(3038, 3189, 1)), // Port Sarim, charter ship
        ShipGangplank(listOf(17406, 17407), Tile(3671, 2931), Tile(3668, 2931, 1)), // Mos Le'Harmless
        ShipGangplank(listOf(17408, 17409), Tile(2142, 3122), Tile(2142, 3125, 1)), // Port Tyras
        ShipGangplank(listOf(69432, 69433), Tile(1824, 3691), Tile(1824, 3694, 1)), // Port Piscarilius
        ShipGangplank(listOf(70116, 70117), Tile(1504, 3399), Tile(1504, 3396, 1)), // Land's End
        ShipGangplank(listOf(71296, 71297), Tile(1808, 3679), Tile(1811, 3679, 1)), // Port Piscarilius, charter ship
    )

SHIP_GANGPLANKS.forEach { ship ->
    ship.planks.forEach { plank ->
        on_obj_option(obj = plank, option = "cross") {
            val target = if (player.tile.height == 0) ship.deck else ship.quay
            DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT) {
                player.teleportTo(target.x, target.z, target.height)
                player.filterableMessage("You cross the gangplank.")
            }
        }
    }
}
