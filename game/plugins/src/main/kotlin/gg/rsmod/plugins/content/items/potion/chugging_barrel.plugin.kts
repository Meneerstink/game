package gg.rsmod.plugins.content.items.potion

// WENS-POTION-BARREL-2412: the OSRS Chugging barrel, see [ChuggingBarrel].
on_item_option(ChuggingBarrel.LOOSE, "assemble") {
    val slot = player.getInteractingItemSlot()
    if (!ChuggingBarrel.swap(player, slot, ChuggingBarrel.LOOSE, ChuggingBarrel.ASSEMBLED)) return@on_item_option
    player.queue(TaskPriority.WEAK) { doubleItemMessageBox("You assemble the Chugging barrel.", ChuggingBarrel.LOOSE, ChuggingBarrel.ASSEMBLED) }
}

on_item_option(ChuggingBarrel.ASSEMBLED, "drink") { ChuggingBarrel.drink(player) }

on_item_option(ChuggingBarrel.ASSEMBLED, "dismantle") {
    val slot = player.getInteractingItemSlot()
    player.queue(TaskPriority.WEAK) {
        if (ChuggingBarrel.contents(player).isNotEmpty()) {
            itemMessageBox("Your barrel contains potions. If you disassemble it without emptying it first, they'll be lost.", ChuggingBarrel.ASSEMBLED)
            if (!confirmWarning("Disassemble the barrel? The potions stored will be lost.")) return@queue
        }
        if (!ChuggingBarrel.swap(player, slot, ChuggingBarrel.ASSEMBLED, ChuggingBarrel.LOOSE)) return@queue
        ChuggingBarrel.clear(player)
        doubleItemMessageBox("You disassemble the Chugging barrel.", ChuggingBarrel.ASSEMBLED, ChuggingBarrel.LOOSE)
    }
}

on_item_option(ChuggingBarrel.ASSEMBLED, "destroy") {
    val slot = player.getInteractingItemSlot()
    player.queue(TaskPriority.WEAK) {
        val full = ChuggingBarrel.contents(player).isNotEmpty()
        val question = if (full) "Your barrel contains potions. If you destroy it, they'll be lost." else "Are you sure you want to destroy the barrel?"
        if (confirmItemAction(ChuggingBarrel.ASSEMBLED, question, "You can buy another barrel from Nigel or another player.") &&
            player.inventory[slot]?.id == ChuggingBarrel.ASSEMBLED &&
            player.inventory.remove(ChuggingBarrel.ASSEMBLED, beginSlot = slot).hasSucceeded()
        ) {
            ChuggingBarrel.clear(player)
            player.playSound(Sfx.DESTROY_OBJECT)
        }
    }
}

on_item_option(ChuggingBarrel.ASSEMBLED, "open") {
    player.queue(TaskPriority.WEAK) {
        val stored = ChuggingBarrel.contents(player)
        if (stored.isEmpty()) {
            itemMessageBox("Your chugging barrel is empty. Use a potion on it to fill it.", ChuggingBarrel.ASSEMBLED)
            return@queue
        }
        val kinds = stored.keys.toList()
        val lines = kinds.map { "${ChuggingBarrel.name(world, it)}: ${stored[it]} doses" }
        val pick = options(*lines.toTypedArray(), "Fill all from bank", title = "Chugging barrel")
        if (pick == kinds.size + 1) {
            ChuggingBarrel.refill(player)
            return@queue
        }
        val kind = kinds.getOrNull(pick - 1) ?: return@queue
        when (options("Drink this one first", "Empty to bank", "Cancel", title = lines[pick - 1])) {
            1 -> ChuggingBarrel.drinkFirst(player, kind)
            2 -> ChuggingBarrel.empty(player, kind)
        }
    }
}

ChuggingBarrel.kinds.flatMap { it.items }.distinct().forEach { potion ->
    on_item_on_item(item1 = ChuggingBarrel.ASSEMBLED, item2 = potion) { ChuggingBarrel.fill(player, potion) }
}
