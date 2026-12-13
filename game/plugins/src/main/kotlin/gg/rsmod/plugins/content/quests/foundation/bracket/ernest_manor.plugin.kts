package gg.rsmod.plugins.content.quests.foundation.bracket

/** Draynor Manor for Ernest the Chicken (QUESTS-VOLLEDIG/03): only bindings, the rules are in [ErnestManor]. */

fun nothing(player: Player) = player.message("Nothing interesting happens.")

on_obj_option(Objs.COMPOST_HEAP, "Search") {
    if (player.getInteractingGameObj().tile.sameAs(ErnestManor.COMPOST)) player.queue { ErnestManor.searchCompost(this) } else nothing(player)
}
on_item_on_obj(Objs.COMPOST_HEAP, Items.SPADE) {
    if (player.getInteractingGameObj().tile.sameAs(ErnestManor.COMPOST)) player.queue { ErnestManor.searchCompost(this) } else nothing(player)
}

on_obj_option(Objs.FOUNTAIN, "Search") {
    if (player.getInteractingGameObj().tile.sameAs(ErnestManor.FOUNTAIN)) player.queue { ErnestManor.searchFountain(this) } else nothing(player)
}
listOf(Items.POISONED_FISH_FOOD, Items.FISH_FOOD).forEach { item ->
    on_item_on_obj(Objs.FOUNTAIN, item) {
        if (player.getInteractingGameObj().tile.sameAs(ErnestManor.FOUNTAIN)) ErnestManor.useOnFountain(player, item) else nothing(player)
    }
}
on_item_on_item(item1 = Items.FISH_FOOD, item2 = Items.POISON) { ErnestManor.mixFood(player) }

on_obj_option(Objs.DOOR_131, "Open") {
    val door = player.getInteractingGameObj()
    if (door.tile.sameAs(ErnestManor.TUBE_DOOR)) player.queue { ErnestManor.tubeDoor(this, door) } else nothing(player)
}
on_item_on_obj(Objs.DOOR_131, Items.GRIMY_KEY) {
    val door = player.getInteractingGameObj()
    if (door.tile.sameAs(ErnestManor.TUBE_DOOR)) player.queue { ErnestManor.tubeDoor(this, door) } else nothing(player)
}

// Telekinetic Grab asks the same conditions.
set_ground_item_condition(Items.RUBBER_TUBE) { ErnestManor.mayTakeTube(player, player.getInteractingGroundItem().tile) }
set_ground_item_condition(Items.OIL_CAN) { ErnestManor.mayTakeOil(player, player.getInteractingGroundItem().tile) }
spawn_item(item = Items.OIL_CAN, amount = 1, x = 3092, z = 9755, respawnCycles = 70)

on_obj_option(Objs.CANDLE_SCONCE, "Search") {
    if (player.getInteractingGameObj().tile.sameAs(ErnestManor.SCONCE)) player.queue { ErnestManor.secretWall(this) } else nothing(player)
}
on_obj_option(Objs.LEVER_160, "Pull") {
    if (player.getInteractingGameObj().tile.sameAs(ErnestManor.EXIT_LEVER)) player.queue { ErnestManor.secretWall(this) } else nothing(player)
}

// The levers' visible shapes: two per lever (down, up), 47365 = A.
repeat(ErnestManor.LEVERS) { lever ->
    listOf(Objs.LEVER_A + 2 * lever, Objs.LEVER_A + 2 * lever + 1).forEach { id ->
        on_obj_option(id, "Pull") { player.queue { ErnestManor.pull(this, lever) } }
        on_obj_option(id, "Inspect") { ErnestManor.inspect(player, lever) }
    }
}
on_world_init { ErnestManor.clearDoorBlockers(world) }
ErnestManor.DOORS.indices.forEach { index ->
    on_obj_option(ErnestManor.unlockedShape(index), "Open") {
        val door = player.getInteractingGameObj()
        player.queue { ErnestManor.puzzleDoor(this, index, door) }
    }
}
on_enter_region(ErnestManor.CELLAR_REGION) { ErnestManor.arrive(player) }
