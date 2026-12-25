package gg.rsmod.plugins.content.skills.mining

// AUDIT-KLEIN-2312: Coal bag and Gem bag, see [MiningBags].
for (id in intArrayOf(MiningBags.COAL_BAG, MiningBags.COAL_BAG_OPEN)) {
    on_item_option(id, "fill") { MiningBags.fillCoal(player) }
    on_item_option(id, "check") { MiningBags.checkCoal(player) }
    on_item_option(id, "empty") { MiningBags.emptyCoal(player) }
    on_item_on_item(item1 = id, item2 = Items.COAL) { MiningBags.fillCoal(player) }
}
for (id in intArrayOf(MiningBags.GEM_BAG, MiningBags.GEM_BAG_OPEN)) {
    on_item_option(id, "fill") { MiningBags.fillGems(player) }
    on_item_option(id, "check") { MiningBags.checkGems(player) }
    on_item_option(id, "empty") { MiningBags.emptyGems(player) }
    MiningBags.GEMS.forEach { gem -> on_item_on_item(item1 = id, item2 = gem) { MiningBags.fillGems(player) } }
}
for (id in intArrayOf(MiningBags.COAL_BAG, MiningBags.GEM_BAG)) on_item_option(id, "open") { MiningBags.toggle(player, player.getInteractingItemSlot()) }
for (id in intArrayOf(MiningBags.COAL_BAG_OPEN, MiningBags.GEM_BAG_OPEN)) on_item_option(id, "close") { MiningBags.toggle(player, player.getInteractingItemSlot()) }
for (id in intArrayOf(MiningBags.COAL_BAG, MiningBags.COAL_BAG_OPEN, MiningBags.GEM_BAG, MiningBags.GEM_BAG_OPEN)) {
    on_item_option(id, "destroy") {
        val slot = player.getInteractingItemSlot()
        if (!MiningBags.canDestroy(player, id)) {
            player.message("You must empty the bag before you can destroy it.")
            return@on_item_option
        }
        player.queue(TaskPriority.WEAK) {
            if (confirmItemAction(id, "Are you sure you want to destroy this item?", "You will have to buy another one from Nigel.") &&
                player.inventory.remove(id, beginSlot = slot).hasSucceeded()
            ) {
                MiningBags.destroyed(player, id)
            }
        }
    }
}
