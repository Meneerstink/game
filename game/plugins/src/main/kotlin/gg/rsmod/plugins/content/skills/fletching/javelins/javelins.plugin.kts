package gg.rsmod.plugins.content.skills.fletching.javelins

val javelinData = JavelinData.values
val byProduct = JavelinData.byProduct

javelinData.forEach { data ->
    on_item_on_item(item1 = data.tip, item2 = data.shaft) {
        player.queue {
            produceItemBox(
                data.product,
                maxItems = JavelinAction.sets(player, data),
                option = SkillDialogueOption.MAKE_SETS,
                title = "Choose how many sets of 15 javelins you<br>wish to make, then click on the item to begin.",
                extraNames = arrayOf("(Set of 15)"),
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
    player.queue(TaskPriority.WEAK) { JavelinAction.attach(this, data, amount) }
}
