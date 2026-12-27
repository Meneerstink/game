package gg.rsmod.plugins.content.quests.foundation.bracket

// QUESTS-VOLLEDIG: The Fremennik Isles (FremennikIslesTasks.kt). Walk-across of the bridges outside: batch10_obstacles.
on_obj_option(obj = Objs.CHEST_21299, option = "Open") { FremennikIslesTasks.openChest(player) }
for (bridge in FremennikIslesTasks.BRIDGES.keys) on_obj_option(obj = bridge, option = "Repair") { FremennikIslesTasks.repair(player, bridge) }
for (bag in FremennikIslesTasks.TAX_BAGS) on_item_option(bag, if (bag == Items.BULGING_TAXBAG) "Check taxes" else "Check tax") { FremennikIslesTasks.checkBag(player) }
on_obj_option(obj = Objs.WOODCUTTING_STUMP, option = "Cut-wood") { player.queue { with(FremennikIslesTasks) { useStump() } } }
on_item_on_obj(obj = Objs.WOODCUTTING_STUMP, item = Items.ARCTIC_PINE_LOGS) { player.queue { with(FremennikIslesTasks) { useStump() } } }

on_obj_option(obj = Objs.CAVE_21584, option = "Open") { FremennikIslesTasks.enterEastCave(player) }
for (cave in listOf(Objs.CAVE_21585, Objs.CAVE_21586)) on_obj_option(obj = cave, option = "Open") { player.message("There are far too many trolls in this cave. The honour guard waits in the eastern one.") }
for (exit in listOf(Objs.CAVE_OPENING, Objs.CAVE_OPENING_21598, Objs.CAVE_OPENING_21599)) on_obj_option(obj = exit, option = "Exit") { player.moveTo(TROLL_CAVE) } // NOT-QUEST-TRAVEL: a cave exit
for (bridge in listOf(Objs.ROPE_BRIDGE_21316, Objs.ROPE_BRIDGE_21317)) on_obj_option(obj = bridge, option = "Walk-across") { FremennikIslesTasks.crossToKing(player) }
for (bridge in listOf(Objs.ROPE_BRIDGE_21318, Objs.ROPE_BRIDGE_21319)) on_obj_option(obj = bridge, option = "Walk-across") { FremennikIslesTasks.crossPastKing(player) }
on_npc_killed { killer, npc -> FremennikIslesTasks.onKilled(killer, npc) }

// The troll cave (GregHib/void fremennik_isles/ice_troll_caves npc-spawns).
val trolls =
    mapOf(
        Npcs.ICE_TROLL_RUNT to listOf(2390 to 10286, 2393 to 10286, 2396 to 10286),
        Npcs.ICE_TROLL_MALE to listOf(2376 to 10280, 2378 to 10271, 2386 to 10268, 2397 to 10271, 2401 to 10285),
        Npcs.ICE_TROLL_FEMALE to listOf(2381 to 10285, 2382 to 10275, 2387 to 10283, 2388 to 10271, 2392 to 10280, 2398 to 10278, 2420 to 10274),
        Npcs.ICE_TROLL_GRUNT to listOf(2383 to 10281, 2388 to 10277, 2394 to 10274, 2413 to 10265, 2414 to 10276, 2420 to 10270),
        Npcs.ICE_TROLL_RUNT_5521 to listOf(2406 to 10259, 2414 to 10257),
        Npcs.ICE_TROLL_MALE_5522 to listOf(2415 to 10284, 2421 to 10266),
        Npcs.ICE_TROLL_FEMALE_5523 to listOf(2416 to 10272, 2418 to 10282),
    )
trolls.forEach { (troll, tiles) -> tiles.forEach { (x, z) -> spawn_npc(npc = troll, x = x, z = z, height = 1, walkRadius = 4, direction = Direction.SOUTH) } }
listOf(2389 to 10290, 2391 to 10290, 2393 to 10290, 2395 to 10290, 2396 to 10295, 2397 to 10289).forEachIndexed { i, (x, z) ->
    spawn_npc(npc = Npcs.HONOUR_GUARD_5514 + i % 4, x = x, z = z, height = 1, walkRadius = 0, direction = Direction.SOUTH)
}
