package gg.rsmod.plugins.content.newplayer

/*
 * INTRO-NIEUW/07-08: Death's Delegate in Death's Office (DeathsDelegate). A brand-new character is created next to him
 * (NewPlayerConfig.reload -> PlayerSerializerService.newPlayerTile); the starter kit's first login starts his welcome.
 */

spawn_npc(DeathsDelegate.NPC, DeathsDelegate.NPC_TILE.x, DeathsDelegate.NPC_TILE.z, 0, walkRadius = 0, direction = DeathsDelegate.NPC_FACING, static = true)

on_npc_option(DeathsDelegate.NPC, "Talk-to", lineOfSightDistance = 2) {
    player.queue { DeathsDelegate.talk(this) }
}

// A relog in the middle of the welcome (still in the office, not sent on yet): he starts again.
on_login {
    if (player.attr[gg.rsmod.game.model.attr.NEW_ACCOUNT_ATTR] == true) return@on_login
    if (!DeathsDelegate.pending(player)) return@on_login
    // INTRO-NIEUW/19: the Character Creator comes first; he speaks after its Play!
    if (player.attr[gg.rsmod.plugins.content.mechanics.identitykit.CharacterCreatorRules.CREATOR_PENDING] == true) return@on_login
    player.queue {
        wait(3)
        DeathsDelegate.talk(this)
    }
}
