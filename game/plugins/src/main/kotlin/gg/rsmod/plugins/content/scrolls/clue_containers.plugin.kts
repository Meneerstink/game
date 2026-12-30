package gg.rsmod.plugins.content.scrolls

gg.rsmod.game.message.handler.OpHeld5Handler.configureFloor = { floor ->
    ClueGroundItems.configure(floor, playerDrop = true)
    gg.rsmod.plugins.content.items.drop.WildernessDrops.configure(world.definitions, floor)
}

ClueContainers.boxes.forEach { (tier, osrs) ->
    ClueItems.local(osrs)?.let { id ->
        set_ground_item_condition(id) { ClueContainers.mayTakeBox(player, tier) }
        set_ground_item_pickup_amount(id) { player, amount -> ClueContainers.pickupAmount(player, tier, amount) }
        on_item_option(id, "open") {
            ClueContainers.openBox(player, player.getInteractingItemSlot(), player.getInteractingItem(), tier)
        }
    }
}
ClueContainers.retiredCaseIds.forEach { id ->
    set_ground_item_condition(id) { false }
}

on_login { ClueContainers.removeRetiredCases(player) }
