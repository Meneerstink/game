package gg.rsmod.plugins.content.skills.hunter

// HUNTER-GATEN: Pitfall (Feldip larupia, Karamja graahk, Rellekka kyatt). Logic in Pitfall.kt. The pits are multilocs: these bind on
// the transformed ids (ObjectPathAction resolves the per-player varbit).

on_obj_option(obj = Pitfall.PIT, option = "trap") {
    Pitfall.trap(player, player.getInteractingGameObj())
}

on_obj_option(obj = Pitfall.SPIKED, option = "jump") {
    Pitfall.jump(player, player.getInteractingGameObj())
}

on_obj_option(obj = Pitfall.SPIKED, option = "dismantle") {
    Pitfall.dismantle(player, player.getInteractingGameObj())
}

Pitfall.CAUGHT.forEach { id ->
    on_obj_option(obj = id, option = "dismantle") {
        Pitfall.dismantle(player, player.getInteractingGameObj())
    }
}

Pitfall.Beast.values().forEach { beast ->
    on_npc_option(npc = beast.npc, option = "tease", lineOfSightDistance = 6) {
        Pitfall.tease(player, player.getInteractingNpc())
    }
}

on_login {
    Pitfall.login(player)
}
