package gg.rsmod.plugins.content.items.combine

/** "The vine may be removed from the whip at any time using the split option" (RuneScape Wiki, Abyssal vine whip): whip and vine come back. */
CombinationData.values.filter { Items.WHIP_VINE in it.items }.forEach { row ->
    on_item_option(item = row.resultItem, option = "Split") {
        val slot = player.getInteractingItemSlot()
        if (player.inventory[slot]?.id != row.resultItem) return@on_item_option
        if (player.inventory.freeSlotCount < 1) {
            player.message("You don't have enough inventory space to do that.")
            return@on_item_option
        }
        player.inventory[slot] = Item(row.items.first { it != Items.WHIP_VINE }, 1)
        player.inventory.add(Items.WHIP_VINE, 1)
    }
}
