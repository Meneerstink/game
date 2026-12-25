package gg.rsmod.plugins.content.areas.kourend

import gg.rsmod.game.Server.Companion.logger
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.ObjectType

/*
 * LIJST 24-12 point 8: The Warrens, the sewer under Port Piscarilius (OSRS Wiki "The Warrens": "accessed by climbing down the
 * manhole located in the centre of the port", map pin 1813,3745). The map comes with OsrsRegionImportTool batch 'warrens' (OSRS
 * squares 7070 + 7326).
 *
 * Way in: Zenyte InstantMovementObjects PORT_PISCARILIUS_MANHOLE(31706, 1813,3745 -> 1812,10145); 31706 is our loc 70192 "Manhole".
 * ADAPTED: OSRS first opens the manhole (31706 -> 31707 "Climb-down"); the open form is not in our cache, so "Open" climbs down, as
 * in Zenyte. Way out: the OSRS "Ladder" 31708 on 1813,10145 (Climb-up) - no donor lists its landing, so it is the mirror of the way
 * in: the tile west of the manhole.
 *
 * The ladder gets its local id from the import, so it is read from the map at start-up; without the map (import not applied) the
 * manhole stays shut and nobody can get stuck below.
 *
 * People: the OSRS spawns of squares 7070/7326 (OpenRune map/npcs, work/run-2412/kourend/under_rows.json); local ids in
 * data/cfg/npcs/kourend-people.tsv, stats/shops/conversations with the other Kourend people. The 11 rats are the rev-667 Rat.
 * Not placed: Lady Shauna Piscarilius (OSRS 7929, quest npc of The Queen of Thieves, not imported).
 */
val WARRENS_MANHOLE = 70192
val WARRENS_LADDER_TILE = Tile(1813, 10145, 0)
val WARRENS_BELOW = Tile(1812, 10145, 0)
val WARRENS_ABOVE = Tile(1812, 3745, 0)

/** npc, x, z, walk radius (attackable 4, trader 1, others 2 - the rule of the other Kourend people). */
val WARRENS_PEOPLE =
    listOf(
        intArrayOf(16001, 1766, 10148, 2), // Devan Rutter
        intArrayOf(16005, 1761, 10131, 2), // Bartender
        intArrayOf(16006, 1761, 10145, 1), // Fish monger
        intArrayOf(16007, 1776, 10147, 1), // Shop keeper
        intArrayOf(16008, 1763, 10154, 2), // Thief
        intArrayOf(16009, 1767, 10152, 2), // Thief
        intArrayOf(16010, 1764, 10143, 4), // Thief (attackable)
        intArrayOf(16011, 1775, 10140, 2), // Pirate
        intArrayOf(16012, 1765, 10136, 2), // Pirate
        intArrayOf(16013, 1764, 10131, 2), // Man
        intArrayOf(16014, 1774, 10152, 2), // Man
        intArrayOf(16015, 1772, 10158, 2), // Woman
        intArrayOf(16016, 1774, 10129, 2), // Woman
    )

val WARRENS_RATS =
    listOf(
        1738 to 10123, 1741 to 10166, 1747 to 10136, 1748 to 10148, 1756 to 10120, 1760 to 10141,
        1770 to 10158, 1772 to 10133, 1775 to 10166, 1786 to 10156, 1789 to 10133,
    )

WARRENS_PEOPLE.forEach { spawn_npc(npc = it[0], x = it[1], z = it[2], height = 0, walkRadius = it[3]) }
WARRENS_RATS.forEach { (x, z) -> spawn_npc(npc = Npcs.RAT, x = x, z = z, height = 0, walkRadius = 4) }

on_world_init {
    val ladder = runCatching { world.getObject(WARRENS_LADDER_TILE, ObjectType.INTERACTABLE) }.getOrNull()
    val climbs = ladder?.getDef(world.definitions)?.options?.any { it?.lowercase() == "climb-up" } == true
    if (ladder == null || !climbs) {
        logger.warn("warrens: no ladder on {} (map batch 'warrens' not applied?) - the manhole stays shut", WARRENS_LADDER_TILE)
        return@on_world_init
    }
    logger.info("warrens: ladder is loc {}", ladder.id)
    on_obj_option(ladder.id, "climb-up") {
        player.handleLadder(x = WARRENS_ABOVE.x, z = WARRENS_ABOVE.z, height = WARRENS_ABOVE.height)
    }
    on_obj_option(WARRENS_MANHOLE, "open") {
        player.lockingQueue(lockState = LockState.FULL) {
            wait(1)
            player.animate(Anims.REACH_DOWN, idleOnly = true)
            wait(2)
            player.moveTo(WARRENS_BELOW)
        }
    }
}
