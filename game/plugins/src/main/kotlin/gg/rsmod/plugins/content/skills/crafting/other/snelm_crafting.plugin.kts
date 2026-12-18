package gg.rsmod.plugins.content.skills.crafting.other

// DONORS-HERCONTROLE-ALLES-1712: chisel on a blamish shell -> snelm (SnelmData, donor 2009scape SnelmCraftPlugin).
SnelmData.SHELL_TO_SNELM.forEach { (shell, snelm) ->
    on_item_on_item(item1 = Items.CHISEL, item2 = shell) {
        if (player.skills.getCurrentLevel(Skills.CRAFTING) < SnelmData.LEVEL) {
            player.message(SnelmData.TOO_LOW)
            return@on_item_on_item
        }
        player.queue(TaskPriority.WEAK) {
            wait(1)
            if (!player.inventory.contains(Items.CHISEL)) return@queue
            if (player.inventory.remove(shell).hasSucceeded()) {
                player.inventory.add(snelm)
                player.addXp(Skills.CRAFTING, SnelmData.EXPERIENCE)
                player.message(SnelmData.DONE)
            }
        }
    }
}
