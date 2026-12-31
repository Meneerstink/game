package gg.rsmod.plugins.content.npcs

import gg.rsmod.plugins.content.quests.foundation.bracket.FremennikIsles

/* SNELPLAN 31-12 (lists 251 and 252 "reageert"): the second option of npcs whose conversation already does the same thing. */

// Bork Sigmundson, Request-supplies: the tuna, strength potions and prayer potions of his conversation (RuneScape Wiki 2011 "Bork Sigmundson").
on_npc_option(npc = Npcs.BORK_SIGMUNDSON, option = "Request-supplies") {
    val talk = FremennikIsles.extraDialogue(player, FremennikIsles.stage(player), Npcs.BORK_SIGMUNDSON)
    player.queue {
        if (talk != null) talk() else chatNpc("The trolls have been quiet since their king fell.")
    }
}
