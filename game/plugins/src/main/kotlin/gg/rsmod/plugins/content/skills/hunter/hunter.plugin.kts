package gg.rsmod.plugins.content.skills.hunter

// HUNTER-CORE (census 28-11): option 1 of the trap items is 'Lay' (bird snare / box trap item ops in the 667 cache).
on_item_option(item = Items.BIRD_SNARE, option = 1) {
    Hunter.layTrap(player, Items.BIRD_SNARE, player.getInteractingItemSlot())
}

on_item_option(item = Items.BOX_TRAP, option = 1) {
    Hunter.layTrap(player, Items.BOX_TRAP, player.getInteractingItemSlot())
}

// Set traps: option 1 = Dismantle (19175 Bird snare 'Dismantle, Investigate', 19187 Box trap). Full traps: option 1 = Check.
listOf(HunterCreatures.SNARE_SET, HunterCreatures.BOX_SET).forEach { obj ->
    on_obj_option(obj = obj, option = 1) {
        Hunter.collect(player, player.getInteractingGameObj())
    }
}
// HUNTER-GATEN net traps: young tree option 1 'Set-trap'; set net trap option 1 'Dismantle', full one option 1 'Check'.
NetTraps.TREES.forEach { net ->
    on_obj_option(obj = net.tree, option = 1) {
        Hunter.layNetTrap(player, player.getInteractingGameObj())
    }
    listOf(net.set, net.caught).forEach { obj ->
        on_obj_option(obj = obj, option = 1) {
            Hunter.collect(player, player.getInteractingGameObj())
        }
    }
}
// HUNTER-GATEN deadfall: Boulder option 1 'Set-trap'; set Deadfall option 1 'Dismantle'; the caught 'Boulder - Check' objects are
// the creatures' caughtObj (bound just below).
Deadfalls.BOULDERS.forEach { spot ->
    on_obj_option(obj = spot.tree, option = 1) {
        Hunter.layDeadfall(player, player.getInteractingGameObj())
    }
    on_obj_option(obj = spot.set, option = 1) {
        Hunter.collect(player, player.getInteractingGameObj())
    }
}
// HUNTER-GATEN/06: option 2 'Investigate' of the set bird snare / box trap / deadfalls (cache 19175, 19187, 19206, 28937).
(listOf(HunterCreatures.SNARE_SET, HunterCreatures.BOX_SET) + Deadfalls.BOULDERS.map { it.set }).forEach { obj ->
    on_obj_option(obj = obj, option = 2) {
        Hunter.investigate(player, player.getInteractingGameObj())
    }
}
HunterCreatures.ALL.map { it.caughtObj }.filter { it >= 0 }.distinct().forEach { obj ->
    on_obj_option(obj = obj, option = 1) {
        Hunter.collect(player, player.getInteractingGameObj())
    }
}

Butterflies.ALL.forEach { butterfly ->
    on_npc_option(npc = butterfly.npc, option = "catch") {
        Hunter.catchButterfly(player, player.getInteractingNpc())
    }
}

on_logout {
    Hunter.logout(player)
}

// Classic impling capture. Jar Loot is registered once in impling_jars.plugin.kts.
ImplingData.JAR_TIERS.forEach { tier ->
    on_npc_option(npc = tier.npcId, option = "catch") {
        Impling.catch(player, player.getInteractingNpc())
    }
}
