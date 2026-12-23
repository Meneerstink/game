package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.plugins.content.mechanics.doors.DoorCrossing

/** Biohazard (QUESTS-VOLLEDIG 08): the pigeons, the Mourner headquarters and the doors. Texts and progress: [Biohazard]. */

fun swapping(closed: Int, opened: Int, search: (Player) -> Unit) {
    on_obj_option(obj = closed, option = "Open") {
        val container = player.getInteractingGameObj()
        player.playSound(Sfx.DOOR_OPEN)
        world.spawn(DynamicObject(container, opened))
    }
    on_obj_option(obj = opened, option = "Close") {
        val container = player.getInteractingGameObj()
        player.playSound(Sfx.DOOR_CLOSE)
        world.spawn(DynamicObject(container, closed))
    }
    on_obj_option(obj = opened, option = "Search") { search(player) }
}

swapping(Objs.CUPBOARD_2056, Objs.CUPBOARD_2057) { Biohazard.searchJericosCupboard(it) }
swapping(Objs.BOX, Objs.BOX_2063) { Biohazard.searchSarahsBox(it) }

on_obj_option(obj = Objs.WATCHTOWER_FENCE, option = "Investigate") {
    player.message("Behind the fence stands the watchtower. The guards on top have a good view of the wall.")
}
on_item_on_obj(obj = Objs.WATCHTOWER_FENCE, item = Items.BIRD_FEED) { Biohazard.throwFeed(player) }
on_item_option(item = Items.PIGEON_CAGE, option = "Open") {
    if (!Biohazard.openCage(player)) player.message("The pigeons don't want to leave.")
}

on_item_on_obj(obj = Objs.CAULDRON_2043, item = Items.ROTTEN_APPLE) { Biohazard.spoilStew(player) }
on_obj_option(obj = Objs.CRATE_2064, option = "Search") { Biohazard.searchHqCrate(player) }

mapOf(Objs.DOOR_2036 to Objs.DOOR_2035, Objs.GATE_2058 to 2059, Objs.GATE_2060 to 2061, Objs.BEDROOM_DOOR to Objs.BEDROOM_DOOR_2033).forEach { (closed, opened) ->
    on_obj_option(obj = closed, option = "Open") {
        val door = player.getInteractingGameObj()
        player.queue { Biohazard.run { openDoor(door, opened) } }
    }
}
mapOf(Objs.GATE_2050 to 2052, Objs.GATE_2051 to 2053).forEach { (closed, opened) ->
    on_obj_option(obj = closed, option = "Open") {
        val gate = player.getInteractingGameObj()
        player.queue { Biohazard.run { varrockGate(gate, opened) } }
    }
}

for (gate in listOf(Objs.ARDOUGNE_WALL_DOOR, Objs.ARDOUGNE_WALL_DOOR_9738)) {
    on_obj_option(obj = gate, option = "Open") {
        val door = player.getInteractingGameObj()
        if (!Biohazard.mayPassCityGate(player, door.tile)) {
            player.message("You pull on the large wooden doors, but they will not open.")
            return@on_obj_option
        }
        player.queue {
            if (DoorCrossing.destination(player.tile, door) == null) {
                player.message("The door is blocked.")
                return@queue
            }
            player.lock = LockState.FULL
            player.playSound(Sfx.DOOR_OPEN)
            DoorCrossing.cross(this, player, door)
            player.lock = LockState.NONE
        }
    }
}

on_npc_killed { killer, npc ->
    if (npc.id == Npcs.MOURNER_370) Biohazard.mournerKilled(killer)
}
