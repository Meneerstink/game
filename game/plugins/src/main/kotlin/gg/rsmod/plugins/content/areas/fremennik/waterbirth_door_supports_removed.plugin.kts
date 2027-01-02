package gg.rsmod.plugins.content.areas.fremennik

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.ObjectType

/*
 * SPELER-20270102-41 (owner 2027-01-02: "de door support waterbirth dungeon zie foto mag helemaal weg teveel gezeik voor mensen om dit te
 * doen"): the three Door-supports of Waterbirth Island Dungeon had to be shot down from a distance, each with its own style, before the door
 * behind it gave way. The supports (npc 2440, 2443, 2446) are no longer spawned and their doors (loc 8967) are gone: the passage is open.
 */
val SUPPORTED_DOOR = 8967
val DOOR_TILES = listOf(Tile(2545, 10141, 0), Tile(2543, 10143, 0), Tile(2545, 10145, 0))

on_world_init {
    DOOR_TILES.forEach { tile ->
        world.getObject(tile, ObjectType.INTERACTABLE)?.takeIf { it.id == SUPPORTED_DOOR }?.let { world.remove(it) }
    }
}
