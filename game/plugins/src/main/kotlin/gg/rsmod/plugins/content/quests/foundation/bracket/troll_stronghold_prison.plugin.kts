package gg.rsmod.plugins.content.quests.foundation.bracket

// QUESTS-VOLLEDIG 17 Troll Stronghold deel A (2009scape-530 TrollStrongholdListeners): only bindings, the rules are in [TrollStronghold].
// Option names checked against the revision-667 cache (tools/cache667): Prison Door 3780 Unlock, Cell Door 3765/3767 Unlock,
// Twig 1128 / Berry 1129 Pickpocket.

on_obj_option(Objs.PRISON_DOOR_3780, "Unlock") {
    val door = player.getInteractingGameObj()
    player.queue { TrollStronghold.prisonDoor(this, door) }
}

listOf(Objs.CELL_DOOR_3765, Objs.CELL_DOOR_3767).forEach { id ->
    on_obj_option(id, "Unlock") {
        val door = player.getInteractingGameObj()
        player.queue { TrollStronghold.cellDoor(this, door) }
    }
}

on_item_on_obj(Objs.CELL_DOOR_3765, Items.CELL_KEY_1) {
    val door = player.getInteractingGameObj()
    player.queue { TrollStronghold.cellDoor(this, door) }
}
on_item_on_obj(Objs.CELL_DOOR_3767, Items.CELL_KEY_2) {
    val door = player.getInteractingGameObj()
    player.queue { TrollStronghold.cellDoor(this, door) }
}
on_item_on_obj(Objs.PRISON_DOOR_3780, Items.PRISON_KEY) {
    val door = player.getInteractingGameObj()
    player.queue { TrollStronghold.prisonDoor(this, door) }
}

// TROLL-PRISONKEY-1712: a Troll General killed in the prison step drops a new prison key (2009scape-530 TrollGeneralsNpc).
on_npc_killed { killer, npc -> TrollStronghold.generalKilled(killer, npc) }

on_npc_option(Npcs.TWIG_1128, "Pickpocket") {
    val guard = player.getInteractingNpc()
    player.queue { TrollStronghold.pickpocket(this, guard, Items.CELL_KEY_1) }
}
on_npc_option(Npcs.BERRY_1129, "Pickpocket") {
    val guard = player.getInteractingNpc()
    player.queue { TrollStronghold.pickpocket(this, guard, Items.CELL_KEY_2) }
}

// QUESTS-VOLLEDIG 17 deel B: Dad (1125, cache ops Talk-to/Attack) challenges the player in his arena (Darkan-727 DadD).
on_npc_option(Npcs.DAD, "Talk-to") {
    player.queue { TrollStronghold.talkToDad(this) }
}
