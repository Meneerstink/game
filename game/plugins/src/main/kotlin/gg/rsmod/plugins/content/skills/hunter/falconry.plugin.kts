package gg.rsmod.plugins.content.skills.hunter

// HUNTER-GATEN: Falconry (Piscatoris). Logic in Falconry.kt.

listOf(Npcs.MATTHIAS, Npcs.MATTHIAS_5093).forEach { id ->
    on_npc_option(npc = id, option = "talk-to") {
        player.queue {
            chatNpc("Hello there. I'm Matthias, and I train falcons. For 500 coins I'll lend you one of my birds to hunt the kebbits round here.")
            when (options("Yes, please lend me a falcon.", "No thanks.")) {
                1 -> {
                    val msg = Falconry.lend(player)
                    chatNpc(msg)
                }
            }
        }
    }
    on_npc_option(npc = id, option = "falconry") {
        player.filterableMessage(Falconry.lend(player))
    }
}

Falconry.Catch.values().forEach { c ->
    on_npc_option(npc = c.npc, option = "catch", lineOfSightDistance = 15) {
        Falconry.catch(player, player.getInteractingNpc())
    }
}

on_npc_option(npc = Npcs.GYR_FALCON, option = "retrieve") {
    Falconry.retrieve(player, player.getInteractingNpc())
}

on_timer(Falconry.AREA_TIMER) {
    Falconry.areaTick(player)
}

on_login {
    Falconry.login(player)
}

on_logout {
    Falconry.logout(player)
}
