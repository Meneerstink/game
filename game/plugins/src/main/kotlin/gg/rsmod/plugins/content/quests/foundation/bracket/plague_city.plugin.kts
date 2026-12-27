package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.entity.DynamicObject

/** Plague City (QUESTS-VOLLEDIG 08): the tunnel, the sewer and the doors of West Ardougne. Texts and progress: [PlagueCity]. */

// The patch lies between two look-alikes (2531) with the same name: all three are Edmond's mud patch to a player.
for (patch in listOf(Objs.MUD_PATCH_11418, Objs.MUD_PATCH)) {
    on_item_on_obj(obj = patch, item = Items.BUCKET_OF_WATER) { PlagueCity.pourWater(player) }
    on_item_on_obj(obj = patch, item = Items.SPADE) {
        if (!PlagueCity.dig(player)) player.message("I see no reason to do that.")
    }
}

on_obj_option(obj = Objs.GRILL_11423, option = "Open") { PlagueCity.openGrill(player) }
on_item_on_obj(obj = Objs.GRILL_11423, item = Items.ROPE) {
    player.queue { PlagueCity.run { tieRope() } }
}
on_obj_option(obj = Objs.PIPE_2542, option = "Climb-up") {
    player.queue { PlagueCity.run { climbPipe() } }
}

// 2009scape / Void: the closed manhole south of the wall opens for half a minute, its cover lies beside it.
on_obj_option(obj = Objs.MANHOLE_2543, option = "Open") {
    val manhole = player.getInteractingGameObj()
    val cover = DynamicObject(Objs.MANHOLE_COVER, 10, 0, manhole.tile.transform(0, -1))
    world.spawnTemporaryObject(DynamicObject(manhole, Objs.MANHOLE_2544), 50, DynamicObject(manhole))
    world.spawnTemporaryObject(cover, 50)
    player.playSound(Sfx.DOOR_OPEN)
    player.filterableMessage("You pull back the manhole cover.")
}
on_obj_option(obj = Objs.MANHOLE_2544, option = "Climb-down") { PlagueCity.climbManhole(player) }

on_obj_option(obj = Objs.WARDROBE_2524, option = "Open") {
    val wardrobe = player.getInteractingGameObj()
    player.playSound(Sfx.DOOR_OPEN)
    world.spawn(DynamicObject(wardrobe, Objs.WARDROBE_2525))
}
on_obj_option(obj = Objs.WARDROBE_2525, option = "Close") {
    val wardrobe = player.getInteractingGameObj()
    player.playSound(Sfx.DOOR_CLOSE)
    world.spawn(DynamicObject(wardrobe, Objs.WARDROBE_2524))
}
on_obj_option(obj = Objs.WARDROBE_2525, option = "Search") { PlagueCity.searchWardrobe(player) }

mapOf(Objs.DOOR_2537 to 2538, Objs.DOOR_2528 to Objs.DOOR_2529, Objs.DOOR_2526 to Objs.DOOR_2527, Objs.DOOR_35991 to Objs.DOOR_35992).forEach { (closed, opened) ->
    on_obj_option(obj = closed, option = "Open") {
        val door = player.getInteractingGameObj()
        player.queue { PlagueCity.run { openDoor(door, opened) } }
    }
}

on_obj_option(obj = Objs.BARREL_2530, option = "Search") { PlagueCity.searchBarrel(player) }
on_obj_option(obj = Objs.SPOOKY_STAIRS, option = "Walk-down") { player.moveTo(2537, 9671) } // NOT-QUEST-TRAVEL: stairs

on_item_option(item = Items.A_SCRUFFY_NOTE, option = "Read") { PlagueCity.readNote(player) }

on_login { PlagueCity.syncWorld(player) }
