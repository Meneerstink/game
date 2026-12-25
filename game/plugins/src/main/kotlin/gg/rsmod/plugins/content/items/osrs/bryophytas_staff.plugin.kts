package gg.rsmod.plugins.content.items.osrs

// Bryophyta's staff ([BryophytasStaff]): charge with nature runes, Check, Uncharge; Zaff makes it from her essence for 50,000 coins.
for (staff in intArrayOf(BryophytasStaff.UNCHARGED, BryophytasStaff.CHARGED)) {
    on_item_on_item(item1 = Items.NATURE_RUNE, item2 = staff) { BryophytasStaff.charge(player, player.inventory.getItemIndex(staff, false)) }
    on_item_option(staff, "check") { BryophytasStaff.check(player, player.inventory[player.getInteractingItemSlot()]) }
    on_equipment_option(staff, "check") { BryophytasStaff.check(player, player.getEquipment(EquipmentType.WEAPON)) }
}
on_item_option(BryophytasStaff.CHARGED, "uncharge") {
    val slot = player.getInteractingItemSlot()
    player.queue(TaskPriority.WEAK) {
        if (confirmItemAction(BryophytasStaff.CHARGED, "Remove all charges from the staff?", "The nature runes inside it are not returned.")) {
            BryophytasStaff.uncharge(player, slot)
        }
    }
}

on_item_on_npc(item = BryophytasStaff.ESSENCE, npc = Npcs.ZAFF) {
    player.queue {
        chatNpc("I can turn that essence into a staff for you. It will cost you 50,000 coins.", npc = Npcs.ZAFF)
        if (options("Yes please.", "No thanks.", title = "Pay 50,000 coins?") != 1) return@queue
        if (player.inventory.getItemCount(Items.COINS_995) < BryophytasStaff.ZAFF_PRICE) {
            chatNpc("You don't have enough coins with you.", npc = Npcs.ZAFF)
            return@queue
        }
        if (!player.inventory.contains(BryophytasStaff.ESSENCE)) return@queue
        if (!player.inventory.remove(Items.COINS_995, BryophytasStaff.ZAFF_PRICE, assureFullRemoval = true).hasSucceeded()) return@queue
        player.inventory.remove(BryophytasStaff.ESSENCE)
        player.inventory.add(BryophytasStaff.UNCHARGED)
        chatNpc("There you go. Charge it with nature runes and it will do the rest.", npc = Npcs.ZAFF)
    }
}
