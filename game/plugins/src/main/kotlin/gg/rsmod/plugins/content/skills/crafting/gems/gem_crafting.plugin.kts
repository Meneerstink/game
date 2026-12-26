package gg.rsmod.plugins.content.skills.crafting.gems


val gems = GemData.values
val gemDefinitions = GemData.gemDefinitions
val standardGemIds = gems.map { gem -> gem.uncut }.toIntArray()

standardGemIds.forEach {
    val item = it
    on_item_on_item(item1 = Items.CHISEL, item2 = item) {
        if (player.inventory.getItemCount(item) == 1) {
            cutItem(player, item, 1)
            return@on_item_on_item
        }
        player.queue {
            produceItemBox(
                item,
                option = SkillDialogueOption.CUT,
                title = "Choose how many you wish to cut,<br>then click on the item to begin.",
                logic = ::cutItem,
            )
        }
    }
}

fun cutItem(
    player: Player,
    item: Int,
    amount: Int,
) {
    val def = gemDefinitions[item] ?: return
    player.queue(TaskPriority.WEAK) { GemAction.cut(this, def, amount) }
}

// DONORS-HERCONTROLE-ALLES-1712: zenyte shard + uncut onyx -> uncut zenyte (ZenyteInfusion, donor Zenyte).
// AUDIT-2612: OSRS (Wiki "Uncut zenyte") takes the cut onyx; the uncut one of the donor stays possible.
listOf(ZenyteInfusion.ONYX, Items.ONYX).forEach { onyx -> on_item_on_item(item1 = ZenyteInfusion.SHARD, item2 = onyx) {
    if (!player.inventory.contains(Items.CHISEL)) {
        player.message(ZenyteInfusion.NO_CHISEL)
        return@on_item_on_item
    }
    player.queue {
        if (!confirmItemAction(ZenyteInfusion.SHARD, ZenyteInfusion.QUESTION, ZenyteInfusion.DETAIL)) return@queue
        if (!player.inventory.contains(ZenyteInfusion.SHARD) || !player.inventory.contains(onyx)) return@queue
        player.inventory.remove(onyx)
        player.inventory.remove(ZenyteInfusion.SHARD)
        player.inventory.add(ZenyteInfusion.RESULT)
        player.animate(GemData.ZENYTE.animation)
        player.addXp(Skills.CRAFTING, ZenyteInfusion.EXPERIENCE)
        player.message(ZenyteInfusion.DONE)
    }
} }
