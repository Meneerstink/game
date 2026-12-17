package gg.rsmod.plugins.content.quests.foundation.bracket

// QUESTS-VOLLEDIG 12 Fight Arena deel A (Darkan-727 quests/fightarena): only bindings, the rules are in [FightArena]. Option names
// checked against the revision-667 cache (tools/cache667): Suit of armour 41490 Borrow (multi-loc 41498, varbit 5626), Door 81 Open,
// Prison door 80 Open, Lazy Khazard Guard 7524/7525/7527 Talk-to and 7526 Steal-keys (multi-npc 7550, varbit 5627). These bindings
// are top-level, so the late Void door pass (doors.plugin.kts bind_void_sourced_doors) skips doors 80/81.

spawn_npc(npc = FightArena.LAZY_GUARD_NPC, x = FightArena.LAZY_GUARD_POST.x, z = FightArena.LAZY_GUARD_POST.z, height = 0, walkRadius = 0, direction = Direction.SOUTH, static = true)

on_login { FightArena.syncVarbits(player) }

on_obj_option(FightArena.SUIT_OF_ARMOUR, "Borrow") { FightArena.borrowArmour(player) }

on_obj_option(FightArena.JAIL_DOOR, "Open") {
    val door = player.getInteractingGameObj()
    player.queue { FightArena.jailDoor(this, door) }
}

on_obj_option(FightArena.PRISON_DOOR, "Open") {
    val door = player.getInteractingGameObj()
    player.queue { FightArena.prisonDoor(this, door) }
}

on_item_on_obj(FightArena.PRISON_DOOR, Items.KHAZARD_CELL_KEYS) {
    if (!player.getInteractingGameObj().tile.sameAs(FightArena.CELL_DOOR)) {
        player.message("Nothing interesting happens.")
        return@on_item_on_obj
    }
    player.queue { FightArena.keysOnCell(this) }
}

listOf(Npcs.LAZY_KHAZARD_GUARD, Npcs.LAZY_KHAZARD_GUARD_7525, 7527).forEach { guard ->
    on_npc_option(guard, "Talk-to") { player.queue { FightArena.lazyGuardTalk(this) } }
}

on_npc_option(Npcs.LAZY_KHAZARD_GUARD_7526, "Steal-keys") { FightArena.stealKeys(player) }
