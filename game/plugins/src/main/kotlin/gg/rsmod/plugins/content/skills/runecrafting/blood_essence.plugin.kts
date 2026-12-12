package gg.rsmod.plugins.content.skills.runecrafting

on_item_option(BloodEssence.INACTIVE, "Activate") {
    BloodEssence.activate(player, player.getInteractingItemSlot())
}

on_item_option(BloodEssence.ACTIVE, "Check") {
    BloodEssence.check(player, player.getInteractingItemSlot())
}

on_item_option(BloodEssence.ACTIVE, "Destroy") {
    val slot = player.getInteractingItemSlot()
    val active = player.inventory[slot]
    if (active?.id == BloodEssence.ACTIVE) {
        player.queue {
            if (options("Yes.", "No.", title = "Destroy the blood essence?") == 1 && player.inventory[slot] === active) {
                player.inventory[slot] = null
            }
        }
    }
}

can_drop_item(BloodEssence.ACTIVE) { false }
