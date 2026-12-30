package gg.rsmod.plugins.content.skills.hunter

// HUNTER-CORE (census 28-11): option 1 of the trap items is 'Lay' (bird snare / box trap item ops in the 667 cache).
on_item_option(item = Items.BIRD_SNARE, option = 1) {
    Hunter.layTrap(player, Items.BIRD_SNARE, player.getInteractingItemSlot())
}

on_item_option(item = Items.BOX_TRAP, option = 1) {
    Hunter.layTrap(player, Items.BOX_TRAP, player.getInteractingItemSlot())
}

// Audit 30-12: Aleck's magic box ("Activate") and rabbit snare ("Lay") answered nothing.
on_item_option(item = Items.MAGIC_BOX, option = "activate") { Hunter.layTrap(player, Items.MAGIC_BOX, player.getInteractingItemSlot()) }
on_item_option(item = Items.RABBIT_SNARE, option = "lay") { Hunter.layTrap(player, Items.RABBIT_SNARE, player.getInteractingItemSlot()) }
// The jadinkos of the Herblore Habitat are not in this world, so the plant has nowhere to stand (Wiki: it only grows there).
on_item_option(item = Items.MARASAMAW_PLANT, option = "lay") { player.message("The marasamaw plant will only grow in the Herblore Habitat.") }
listOf(HunterCreatures.MAGIC_BOX_SET, RabbitSnaring.SNARE_SET, RabbitSnaring.SNARE_FULL).forEach { obj ->
    on_obj_option(obj = obj, option = 1) { Hunter.collect(player, player.getInteractingGameObj()) }
}
listOf(HunterCreatures.MAGIC_BOX_SET, RabbitSnaring.SNARE_SET).forEach { obj ->
    on_obj_option(obj = obj, option = 2) { Hunter.investigate(player, player.getInteractingGameObj()) }
}
on_obj_option(obj = Objs.RABBIT_HOLE, option = 1) { RabbitSnaring.flush(player, player.getInteractingGameObj()) }
HunterCreatures.BAITS.forEach { bait ->
    on_item_on_obj(obj = HunterCreatures.BOX_SET, item = bait) { Hunter.bait(player, player.getInteractingGameObj(), bait) }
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
