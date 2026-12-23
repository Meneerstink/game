package gg.rsmod.plugins.content.diaries

import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.plugins.api.cfg.Items

/**
 * DIARIES-OSRS 18-21: the Coal Trucks north of the Fishing Guild and the depot in Seers' Village (see [CoalTrucks]).
 * The map trucks (loc 46394) have no options, so they are swapped at start for the same truck with Remove-coal + Investigate.
 */

on_world_init {
    CoalTrucks.TRUCKS.forEach { (tile, rot) ->
        world.getObject(tile, ObjectType.INTERACTABLE)?.takeIf { it.id == CoalTrucks.MAP_TRUCK }?.let { world.remove(it) }
        world.spawn(DynamicObject(CoalTrucks.TRUCK, 10, rot, tile))
    }
}

on_item_on_obj(obj = CoalTrucks.TRUCK, item = Items.COAL) { CoalTrucks.deposit(player) }

on_obj_option(obj = CoalTrucks.TRUCK, option = "Remove-coal") { CoalTrucks.remove(player) }

on_obj_option(obj = CoalTrucks.TRUCK, option = "Investigate") { CoalTrucks.investigate(player) }
