package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.fs.def.NpcDef

on_global_npc_spawn {
    if (!gg.rsmod.plugins.content.mechanics.pvp.breach.DeadmanBreach.isBreachNpc(npc)) {
        val kind = SlayerEquipment.finisher(npc)
        npc.combatDef = npc.combatDef.copy(slayerReq = SlayerEquipment.requiredLevel(npc), deathBlowLifepoints = kind?.threshold ?: npc.combatDef.deathBlowLifepoints)
    }
}

// Existing gargoyle and rockslug item bindings delegate to the same helper in their definition scripts.
world.definitions.getAll(NpcDef::class.java).values.filterIsInstance<NpcDef>().forEach { def ->
    if (def.name.lowercase() in setOf("desert lizard", "small lizard", "lizard")) {
        on_item_on_npc(item = Items.ICE_COOLER, npc = def.id) { SlayerEquipment.finish(player, player.getInteractingNpc()) }
    }
    if (def.name.equals("Mutated zygomite", true)) {
        (Items.FUNGICIDE_SPRAY_10..Items.FUNGICIDE_SPRAY_1).forEach { spray ->
            on_item_on_npc(item = spray, npc = def.id) { SlayerEquipment.finish(player, player.getInteractingNpc()) }
        }
    }
}

(Items.FUNGICIDE_SPRAY_9..Items.FUNGICIDE_SPRAY_0).forEach { spray ->
    on_item_on_item(item1 = spray, item2 = Items.FUNGICIDE) {
        if (player.inventory.contains(spray) && player.inventory.remove(Items.FUNGICIDE, 1, assureFullRemoval = true).hasSucceeded()) {
            val slot = player.inventory.getItemIndex(spray, skipAttrItems = false)
            player.inventory[slot] = Item(Items.FUNGICIDE_SPRAY_10)
            player.message("You refill the fungicide spray.")
        }
    }
}
