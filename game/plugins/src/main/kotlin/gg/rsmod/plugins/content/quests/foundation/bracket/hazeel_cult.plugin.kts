package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.game.model.SimplePolygonArea
import gg.rsmod.plugins.content.quests.foundation.FoundationQuests

// QUESTS-VOLLEDIG/15: the world of Hazeel Cult (donor: Darkan quests/hazeel_cult/objects + npcs, on our 667 map).
// Ceril and Clivet already have their Talk-to in quest_foundation.plugin.kts (BracketQuests.NPCS).

on_npc_option(Npcs.ALOMONE, "Talk-to") {
    player.queue { if (!FoundationQuests.talk(this, Npcs.ALOMONE)) HazeelCult.run { alomoneIdle() } }
}
on_npc_option(Npcs.BUTLER_JONES, "Talk-to") {
    player.queue { if (!FoundationQuests.talk(this, Npcs.BUTLER_JONES)) HazeelCult.run { jonesIdle() } }
}

// The sewer: five valves above ground decide how far Clivet's raft goes.
HazeelCult.valves.forEach { (valve, _) ->
    on_obj_option(valve, "Turn-left") { HazeelCult.turnValve(player, valve, right = false) }
    on_obj_option(valve, "Turn-right") { HazeelCult.turnValve(player, valve, right = true) }
}
on_obj_option(Objs.RAFT, "Board") { HazeelCult.boardRaft(player, player.getInteractingGameObj().tile) }
on_obj_option(Objs.CAVE_ENTRANCE_2852, "Enter") { player.moveTo(HazeelCult.caveEntry) } // NOT-QUEST-TRAVEL: a cave entrance or stairs
on_obj_option(Objs.STAIRS_2853, "Climb-up") { player.moveTo(HazeelCult.caveExit) }

// The Carnillean manor.
on_item_on_obj(Objs.COOKING_RANGE_2859, Items.POISON) { HazeelCult.pourPoison(player) }
on_obj_option(Objs.CRATE_2858, "Search") { HazeelCult.searchCrate(player, player.getInteractingGameObj().tile) }
on_obj_option(Objs.WARDROBE_2850, "Open") { HazeelCult.openWardrobe(player, player.getInteractingGameObj().tile) }
on_obj_option(Objs.WALL_26940, "Knock-at") { HazeelCult.knockWall(player, player.getInteractingGameObj().tile) }
on_obj_option(Objs.CHEST_2856, "Open") { HazeelCult.openChest(player, player.getInteractingGameObj().tile) }

// A cultist's own Alomone waits in the hideout.
val hideoutArea = SimplePolygonArea(arrayOf(Tile(2598, 9662), Tile(2618, 9696)))
on_enter_simple_polygon_area(hideoutArea) { HazeelCult.revealAlomone(player) }
on_exit_region(HazeelCult.hideout.regionId) { HazeelCult.dismissAlomone(player) }
on_login { if (hideoutArea.containsTile(player.tile)) HazeelCult.revealAlomone(player) }
on_logout { HazeelCult.dismissAlomone(player) }
