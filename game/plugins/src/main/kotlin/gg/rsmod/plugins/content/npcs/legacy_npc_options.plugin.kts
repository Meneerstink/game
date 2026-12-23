package gg.rsmod.plugins.content.npcs

import gg.rsmod.plugins.content.quests.QuestStatus
import gg.rsmod.plugins.content.quests.foundation.bracket.FremennikTrials

// These two 667 option labels differ from the standard Talk-to label.
// OSRS cache 2686: FYCIE (1471) and VIKING_LONGHALL_BARKEEP (3932).
on_npc_option(Npcs.FYCIE, "Talk") {
    player.queue {
        // https://oldschool.runescape.wiki/w/Transcript:Fycie
        if (QuestStatus.isCompleted(player, "Big Chompy Bird Hunting")) {
            chatNpc("Thanks for da chompy, it was deloverly!", npc = Npcs.FYCIE)
        } else {
            chatNpc("You's better talk to Dad, We not talk to wierdly 'umans.", npc = Npcs.FYCIE)
        }
    }
}

on_npc_option(Npcs.THORA_THE_BARKEEP, "Talk to") {
    player.queue {
        if (gg.rsmod.plugins.content.quests.foundation.FoundationQuests.talk(this, Npcs.THORA_THE_BARKEEP)) return@queue
        // https://oldschool.runescape.wiki/w/Transcript:Thora_the_Barkeep
        if (FremennikTrials.isFinished(player)) {
            chatNpc("Anyway, do you want a drink or not?", npc = Npcs.THORA_THE_BARKEEP)
            if (options("Yes please", "No thanks") == 1) player.openShop("Rellekka Longhall Bar")
        } else {
            chatNpc("Hello yourself, outerlander. A little out of the way up here, aren't you?", npc = Npcs.THORA_THE_BARKEEP)
        }
    }
}

on_npc_option(Npcs.MERCENARY_CAPTAIN, "Watch") {
    player.queue {
        // The OSRS and RuneScape Tourist Trap transcripts agree on this observation.
        messageBox(
            "You watch the Mercenary Captain for some time.",
            "He has a large metal key attached to his belt.",
            "You notice that he usually gets his men to do",
            "his dirty work.",
        )
    }
}
