package gg.rsmod.plugins.content.areas.varrock

on_npc_option(Npcs.GUILDMASTER, "Talk-to") {
    player.queue {
        if (gg.rsmod.plugins.content.quests.foundation.FoundationQuests.talk(this, Npcs.GUILDMASTER)) return@queue
        chatNpc("Greetings!",
            facialExpression = FacialExpression.HAPPY_TALKING,
            wrap = true)
        when (options(
            "What is this place?",
            "Can I have a quest?",
            if (gg.rsmod.plugins.content.quests.foundation.bracket.DragonSlayer.isFinished(player)) "Can I have another key to Melzar's Maze?" else ""
        )) {
            FIRST_OPTION -> {
                chatPlayer("What is this place?",
                    facialExpression = FacialExpression.CONFUSED,
                    wrap = true)
                chatNpc("This is the Champions' Guild. Only adventurers who have proved themselves worthy by gaining " +
                    "influence from quests are allowed in here.",
                    facialExpression = FacialExpression.HAPPY_TALKING,
                    wrap = true)
            }
            SECOND_OPTION -> {
                chatPlayer("Can I have a quest?",
                    facialExpression = FacialExpression.CONFUSED,
                    wrap = true)
                // TODO: Change once Dragon Slayer quest is released
                chatNpc("Not right now.",
                    facialExpression = FacialExpression.CALM_TALK,
                    wrap = true)
            }
            THIRD_OPTION -> {
                chatPlayer("Can I have another key to Melzar's Maze?")
                if (player.inventory.contains(Items.MAZE_KEY)) {
                    chatNpc("You already have one with you.")
                } else if (player.inventory.add(Items.MAZE_KEY, 1).hasSucceeded()) {
                    itemMessageBox("The Guildmaster hands you a key.", item = Items.MAZE_KEY)
                } else {
                    chatNpc("You have no room for it. Come back when you do.")
                }
            }
        }
    }
}
