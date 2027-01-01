package gg.rsmod.plugins.content.skills.agility

on_npc_option(Npcs.CAPN_IZZY_NOBEARD, "Pay") {
    if (!BrimhavenArenaAccess.OPEN) {
        player.message(gg.rsmod.plugins.content.mechanics.objteleports.UnavailableNpcs.MINIGAME)
        return@on_npc_option
    }
    player.message(BrimhavenArenaAccess.pay(player))
}

on_obj_option(Objs.LADDER_3617, "Climb-down") {
    if (player.getInteractingGameObj().tile != BrimhavenArenaAccess.entrance) return@on_obj_option
    if (!BrimhavenArenaAccess.OPEN) {
        player.message(gg.rsmod.plugins.content.mechanics.objteleports.UnavailableNpcs.MINIGAME)
        return@on_obj_option
    }
    if (!BrimhavenArenaAccess.hasPaid(player)) {
        player.message("Ahoy there! Pay up first!")
        return@on_obj_option
    }
    obstacle {
        player.animate(827)
        wait(2)
        BrimhavenArenaAccess.enter(player)
    }
}

on_obj_option(Objs.LADDER_3618, "Climb-up") {
    if (player.getInteractingGameObj().tile != BrimhavenArenaAccess.exit) return@on_obj_option
    obstacle {
        player.animate(828)
        wait(2)
        player.moveTo(BrimhavenArenaAccess.entrance.transform(0, -1))
    }
}
