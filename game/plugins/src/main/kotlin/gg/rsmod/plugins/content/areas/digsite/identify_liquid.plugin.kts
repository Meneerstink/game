package gg.rsmod.plugins.content.areas.digsite

on_npc_option(Npcs.ARCHAEOLOGICAL_EXPERT, "Identify-liquid") {
    if (!IdentifyDigsiteLiquid.identify(player.inventory)) {
        player.message("You don't have any unidentified liquid in your inventory.")
        return@on_npc_option
    }
    player.queue {
        chatNpc(
            "This is a VERY dangerous liquid called nitroglycerin.",
            "Be careful how you handle it. Don't drop it or it will explode!",
            npc = Npcs.ARCHAEOLOGICAL_EXPERT,
        )
    }
}
