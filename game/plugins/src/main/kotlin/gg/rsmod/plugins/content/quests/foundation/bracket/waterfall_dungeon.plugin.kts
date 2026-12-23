package gg.rsmod.plugins.content.quests.foundation.bracket

// QUESTS-VOLLEDIG 11: Baxtorian Falls, its dungeon, Glarial's tomb and Golrie (WaterfallDungeon.kt).

on_obj_option(obj = Objs.LOG_RAFT, option = "Board") { WaterfallDungeon.boardRaft(player) }
on_obj_option(obj = Objs.RIVER, option = "Swim") { WaterfallDungeon.swim(player) }
on_obj_option(obj = Objs.ROCK_1996, option = "Swim to", lineOfSightDistance = 9) { WaterfallDungeon.swim(player) }
on_item_on_obj(obj = Objs.ROCK_1996, item = Items.ROPE, lineOfSightDistance = 9) { WaterfallDungeon.ropeToIsland(player) }
on_obj_option(obj = Objs.DEAD_TREE_2020, option = "Climb") { WaterfallDungeon.climbTree(player) }
on_item_on_obj(obj = Objs.DEAD_TREE_2020, item = Items.ROPE) { WaterfallDungeon.ropeDownTree(player) }
on_obj_option(obj = Objs.BARREL_2022, option = "Get in") { WaterfallDungeon.enterBarrel(player) }

on_obj_option(obj = Objs.DOOR_37247, option = "Enter") { WaterfallDungeon.enter(player) }
on_obj_option(obj = Objs.DOOR_32711, option = "Open") { WaterfallDungeon.leave(player) }
// The same crates also stand in the Legends' Guild basement (2707,9749): nothing in there.
on_obj_option(obj = Objs.CRATES_31139, option = "Search") {
    if (player.getInteractingGameObj().tile.x < 2650) {
        WaterfallDungeon.searchCrate(player, Items.A_KEY, "You search the crates and find a large key.")
    } else {
        player.message("You search the crate but find nothing.")
    }
}
on_obj_option(obj = Objs.DOOR_2002, option = "Open") {
    val door = player.getInteractingGameObj()
    player.queue { with(WaterfallDungeon) { openDoor(door) } }
}
on_item_on_obj(obj = Objs.DOOR_2002, item = Items.A_KEY) {
    val door = player.getInteractingGameObj()
    player.queue { with(WaterfallDungeon) { openDoor(door) } }
}
on_obj_option(obj = Objs.CHALICE_OF_ETERNITY, option = "Take treasure") { player.message("The chalice is empty.") }

on_obj_option(obj = Objs.GLARIALS_TOMBSTONE, option = "Read") { WaterfallDungeon.readTombstone(player) }
on_item_on_obj(obj = Objs.GLARIALS_TOMBSTONE, item = Items.GLARIALS_PEBBLE) { WaterfallDungeon.openTomb(player) }

on_npc_option(Npcs.GOLRIE, "Talk-to") { player.queue { with(WaterfallDungeon) { golrie() } } }
on_obj_option(obj = Objs.CRATE_1990, option = "Search") {
    WaterfallDungeon.searchCrate(player, Items.A_KEY_298, "You search the crate and find a large old key.")
}
on_obj_option(obj = Objs.GATE_1991, option = "Open") {
    val gate = player.getInteractingGameObj()
    player.queue { with(WaterfallDungeon) { golrieGate(gate) } }
}
on_item_on_obj(obj = Objs.GATE_1991, item = Items.A_KEY_298) {
    val gate = player.getInteractingGameObj()
    player.queue { with(WaterfallDungeon) { golrieGate(gate) } }
}

on_item_option(Items.CONSECRATION_SEED_4206, "Plant") { player.queue { with(RovingElves) { plantSeed() } } }
