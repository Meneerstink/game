package gg.rsmod.plugins.content.mechanics.objteleports

import gg.rsmod.game.Server.Companion.logger
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.plugins.content.mechanics.doors.VoidDoors
import java.nio.file.Paths

/*
 * The caves between Meiyerditch and the Myreque hideout: on our map the tile before the one at 3492,9823 is rock, so who came out beside it
 * could not go back ("I can't reach that!"). One tile of reach, as the other side has.
 */
on_obj_option(obj = 5046, option = "enter", lineOfSightDistance = 2) { ObjectTeleports.fallback(player) }

/*
 * Registers the sourced object-teleport table (see ObjectTeleports) as the fallback for every object
 * option no plugin binds: Chaos Tunnels rifts and portals, cave and dungeon entrances, ladders and
 * staircases across the world.
 */
on_world_init {
    ObjectTeleports.loadAll(Paths.get("./data/cfg/object-teleports"))
    val closedToOpened = VoidDoors.readPairs(Paths.get("./data/cfg/doors/void-door-pairs.json"))
    val placementRejected = ObjectTeleports.retainPlaced { entry ->
        val point = entry.tile!!
        val tile = Tile(point.x, point.z, point.height)
        ObjectType.values.any { type ->
            ObjectTeleports.standsFor(entry, world.getObject(tile, type)?.id, closedToOpened)
        }
    }
    val rejected =
        ObjectTeleports.retainValid { id -> ObjectTeleports.optionsOf(world.definitions, id) }
    placementRejected.forEach {
        logger.info("Object teleports: rejected {} ({}) {} at {} - not placed in the 667 cache.", it.name, it.id, it.option, it.tile)
    }
    rejected.forEach { logger.info("Object teleports: rejected {} ({}) {} at {} - not in the 667 cache.", it.name, it.id, it.option, it.tile) }
    world.plugins.bindObjectFallback { player, obj, opt -> ObjectTeleports.tryTeleport(player, obj, opt) }
    logger.info(
        "Object teleports: loaded {} sourced object teleport entries ({} placement-rejected, {} definition-rejected).",
        ObjectTeleports.size,
        placementRejected.size,
        rejected.size,
    )
}
