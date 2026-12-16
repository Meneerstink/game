package gg.rsmod.plugins.content.areas.varrock

import gg.rsmod.plugins.content.areas.varrock.MinasQuestRewards.Claim

on_npc_option(npc = Npcs.HISTORIAN_MINAS, option = "Talk-to") {
    player.queue {
        chatNpc("Hello there, welcome to Varrock Museum! Can I help you?", npc = Npcs.HISTORIAN_MINAS)
        if (options("I have some information which might be of use in your displays.", "Goodbye.") != 1) return@queue

        val reports = MinasQuestRewards.Report.values().filter { MinasQuestRewards.available(player, it) }
        if (reports.isEmpty()) {
            chatNpc("Come back when you've learnt something new on your adventures.", npc = Npcs.HISTORIAN_MINAS)
            return@queue
        }
        for (report in reports) {
            chatPlayer(report.story)
            chatNpc("Thank you! I'll update display number ${report.display}.", npc = Npcs.HISTORIAN_MINAS)
            when (MinasQuestRewards.claim(player, report)) {
                Claim.UNAVAILABLE -> Unit
                Claim.INVENTORY_FULL -> chatNpc(
                    "Make some room in your inventory and come back for your old lamp.",
                    npc = Npcs.HISTORIAN_MINAS,
                )
                Claim.AWARDED -> report.lamp?.let {
                    itemMessageBox("You receive an old lamp.", it)
                }
            }
        }
    }
}
