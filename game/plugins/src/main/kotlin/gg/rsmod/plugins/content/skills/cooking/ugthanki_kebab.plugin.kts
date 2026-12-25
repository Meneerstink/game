package gg.rsmod.plugins.content.skills.cooking

UgthankiKebab.CHOPPING.keys.forEach { (bowl, food) ->
    on_item_on_item(item1 = bowl, item2 = food) { UgthankiKebab.chop(player, bowl, food) }
}

on_item_on_item(item1 = Items.KEBAB_MIX, item2 = Items.PITTA_BREAD) {
    val most = minOf(player.inventory.getItemCount(Items.KEBAB_MIX), player.inventory.getItemCount(Items.PITTA_BREAD))
    player.queue {
        produceItemBox(
            UgthankiKebab.GOOD,
            maxItems = most,
            logic = { _, amount ->
                player.queue(TaskPriority.WEAK) {
                    repeat(amount) {
                        if (!UgthankiKebab.make(player, player.world.randomDouble())) return@queue
                        wait(2)
                    }
                }
            },
        )
    }
}
