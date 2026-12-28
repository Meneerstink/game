package gg.rsmod.plugins.content.skills.crafting

/**
 * SKILLS-2812: three Crafting jobs whose items were here while the click did nothing.
 * - Limestone brick (OSRS Wiki "Limestone brick", "Rock (limestone)"): Crafting 12, 6 experience; below 40 it can become a rock, 1.5.
 * - Polished buttons (OSRS Wiki): Crafting 3, 5 experience, the "Polish" option of the buttons.
 * - Armadylean plate (OSRS Wiki): Crafting 90, a chisel on a piece of Armadyl armour: helmet 1 plate, chainskirt 3, chestplate 4,
 *   210 experience a plate; four ticks. ADAPTED: the question first, because the armour is gone.
 * ADAPTED: the chance of a rock runs from 1 in 4 at level 12 down to none at 40 (the wiki gives only the two ends of the range).
 */
val stopsFailing = 40

on_item_on_item(item1 = Items.CHISEL, item2 = Items.LIMESTONE) {
    val level = player.skills.getCurrentLevel(Skills.CRAFTING)
    if (level < 12) {
        player.message("You need a Crafting level of 12 to make this.")
        return@on_item_on_item
    }
    if (!player.inventory.remove(Items.LIMESTONE).hasSucceeded()) return@on_item_on_item
    if (level < stopsFailing && world.random(111) < stopsFailing - level) {
        player.inventory.add(Items.ROCK)
        player.addXp(Skills.CRAFTING, 1.5)
        player.filterableMessage("You use too much force and are left with a rock.")
    } else {
        player.inventory.add(Items.LIMESTONE_BRICK)
        player.addXp(Skills.CRAFTING, 6.0)
        player.filterableMessage("You carve the limestone into a brick.")
    }
}

on_item_option(Items.BUTTONS, "polish") {
    if (player.skills.getCurrentLevel(Skills.CRAFTING) < 3) {
        player.message("You need a Crafting level of 3 to do that.")
        return@on_item_option
    }
    if (!player.inventory.remove(Items.BUTTONS).hasSucceeded()) return@on_item_option
    player.inventory.add(Items.POLISHED_BUTTONS)
    player.addXp(Skills.CRAFTING, 5.0)
    player.filterableMessage("You polish the buttons.")
}

mapOf(Items.ARMADYL_HELMET to 1, Items.ARMADYL_CHAINSKIRT to 3, Items.ARMADYL_CHESTPLATE to 4).forEach { (armour, plates) ->
    on_item_on_item(item1 = Items.CHISEL, item2 = armour) {
        if (player.skills.getCurrentLevel(Skills.CRAFTING) < 90) {
            player.message("You need a Crafting level of 90 to do that.")
            return@on_item_on_item
        }
        player.queue {
            if (options("Yes, break it down.", "No.", title = "Break this down into $plates Armadylean plate${if (plates == 1) "" else "s"}?") != 1) return@queue
            if (player.skills.getCurrentLevel(Skills.CRAFTING) < 90 || !player.inventory.contains(Items.CHISEL)) return@queue
            if (!player.inventory.remove(armour).hasSucceeded()) return@queue
            player.inventory.add(Items.ARMADYLEAN_PLATE, plates)
            player.addXp(Skills.CRAFTING, 210.0 * plates)
        }
    }
}
