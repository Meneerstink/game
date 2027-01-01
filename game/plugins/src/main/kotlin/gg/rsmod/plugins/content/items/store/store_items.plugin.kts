package gg.rsmod.plugins.content.items.store

// STORE-INHOUD-2912: the lamps give experience, the boxes open. The two keys open a chest each.
StoreItems.LAMPS.forEach { lamp ->
    StoreItems.ALL.getValue(lamp).second.forEach { option -> on_item_option(lamp, option = option.lowercase()) { StoreLamps.use(player, lamp) } }
}

StoreItems.BOXES.forEach { box ->
    on_item_option(box, option = "open") {
        LivingCrates.open(player, player.getInteractingItemSlot())
    }
    on_item_option(box, option = "rewards") {
        StoreOdds.open(player, box)
        if (box == StoreItems.DEAD_RICH_CRATE) player.message("Look, but don't drool on me.")
    }
}

// A cache without the chests (before StoreKeyChestTool ran) has nothing to bind.
StoreChests.KEYS.filterKeys { world.definitions.getNullable(gg.rsmod.game.fs.def.ObjectDef::class.java, it)?.options?.contains("Rewards") == true }.keys.forEach { chest ->
    on_obj_option(obj = chest, option = "open") { StoreChests.open(player, chest) }
    on_obj_option(obj = chest, option = "rewards") { StoreChests.rewards(player, chest) }
    StoreItems.KEYS.forEach { key -> on_item_on_obj(obj = chest, item = key) { if (StoreChests.KEYS[chest] == key) StoreChests.open(player, chest) else player.message("The key doesn't fit.") } }
}
