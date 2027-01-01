package gg.rsmod.plugins.content.items.store

// STORE-INHOUD-2912: the lamps give experience, the boxes open. The two keys belong to a chest and have no option of their own.
StoreItems.LAMPS.forEach { lamp ->
    StoreItems.ALL.getValue(lamp).second.forEach { option -> on_item_option(lamp, option = option.lowercase()) { StoreLamps.use(player, lamp) } }
}

StoreItems.BOXES.forEach { box ->
    on_item_option(box, option = "open") {
        when (StoreBoxes.open(player, player.getInteractingItemSlot())) {
            StoreBoxes.Result.NO_ROOM -> player.message("You need more room in your backpack or bank before you open this.")
            StoreBoxes.Result.SHUT -> player.message(StoreLamps.SHUT)
            else -> {}
        }
    }
    on_item_option(box, option = "rewards") { StoreOdds.open(player, box) }
}
