package gg.rsmod.plugins.content.quests.foundation.bracket

// QUESTS-VOLLEDIG 22 Jungle Potion (2009scape-530 JunglePotionPlugin): the herb objects, the cave rocks.
// Every option name checked against the revision-667 cache (tools/cache667 locs).
mapOf(
    Objs.MARSHY_JUNGLE_VINE to "Marshy jungle vine",
    Objs.PALM_TREE_2577 to "Palm tree",
    Objs.SCORCHED_EARTH to "Scorched earth",
    Objs.ROCK_2581 to "Rock",
    Objs.FUNGUS_COVERED_CAVERN_WALL to "Fungus covered Cavern wall",
).forEach { (id, name) ->
    on_obj_option(id, "Search") {
        player.queue { JunglePotion.search(this, id, name) }
    }
}

on_obj_option(Objs.ROCKS_2584, "Search") {
    player.queue {
        messageBox("You search the rocks... You find an entrance into some caves.")
        if (options("Yes, I'll enter the cave.", "No thanks, I'll give it a miss.") == 1) {
            messageBox("You decide to enter the caves. You climb down several steep rock", "faces into the cavern below.")
            // NOT-QUEST-TRAVEL: climbing down through the rocks is an ordinary object move (OSRS gives no warning).
            player.moveTo(JunglePotion.CAVE_INSIDE)
        } else {
            messageBox("You decide to stay where you are!")
        }
    }
}

// The hand holds 2585 back out (2823,3120) are the shortcut in traversal/batch3/batch3_obstacles.plugin.kts.
