package gg.rsmod.plugins.content.skills.fletching.tippedbolts

val tippedBoltData = TippedBoltData.values
val byProduct = TippedBoltData.byProduct

tippedBoltData.filter { it.plainBolt >= 0 && it.product >= 0 }.forEach { data ->
    on_item_on_item(item1 = data.tip, item2 = data.plainBolt) {
        player.queue {
            produceItemBox(
                data.product,
                maxItems = TippedBoltAction.sets(player, data),
                option = SkillDialogueOption.MAKE_SETS,
                title = "Choose how many sets of 10 bolts you<br>wish to make, then click on the item to begin.",
                extraNames = arrayOf("(Set of 10)"),
                logic = ::attachTip,
            )
        }
    }
}

fun attachTip(
    player: Player,
    item: Int,
    amount: Int,
) {
    val data = byProduct[item] ?: return
    player.queue(TaskPriority.WEAK) { TippedBoltAction.attach(this, data, amount) }
}
