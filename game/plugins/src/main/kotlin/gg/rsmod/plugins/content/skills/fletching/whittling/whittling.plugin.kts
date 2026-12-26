package gg.rsmod.plugins.content.skills.fletching.whittling

import gg.rsmod.plugins.api.ext.getInteractingNpc
import gg.rsmod.plugins.content.skills.summoning.FamiliarPerks
import gg.rsmod.plugins.content.skills.summoning.SummoningPouchData

val logData = LogData.values
val definitions = LogData.logDefinitions
val logIds = logData.map { data -> data.raw }.toIntArray()

val whittleAction = WhittleAction(world.definitions)

logIds.forEach { log ->
    on_item_on_item(item1 = Items.KNIFE, item2 = log) {
        val whittleItems =
            definitions[log]?.values?.map { data -> data.product }?.toIntArray() ?: return@on_item_on_item
        val whittleNames = definitions[log]?.values?.map { data -> data.itemName } ?: return@on_item_on_item
        player.queue {
            produceItemBox(
                *whittleItems,
                option = SkillDialogueOption.MAKE,
                title = "Choose how many you wish to make, then<br>click on the chosen item to begin.",
                names = whittleNames.toTypedArray(),
                logic = ::cutItem,
            )
        }
    }

    // Owner 2026-12-26 (donor round, point 6; Void Beaver.kt): the beaver is the knife - logs used on your own beaver open the same choice.
    on_item_on_npc(item = log, npc = SummoningPouchData.BEAVER.npc) {
        if (!FamiliarPerks.own(player, player.getInteractingNpc())) return@on_item_on_npc
        val options = definitions[log] ?: return@on_item_on_npc
        player.queue {
            produceItemBox(
                *options.values.map { it.product }.toIntArray(),
                option = SkillDialogueOption.MAKE,
                title = "Choose how many you wish to make, then<br>click on the chosen item to begin.",
                names = options.values.map { it.itemName }.toTypedArray(),
                logic = { item, amount -> definitions[log]?.get(item)?.let { made -> queue(TaskPriority.WEAK) { whittleAction.cut(this, log, made, amount) } } },
            )
        }
    }
}

fun cutItem(
    player: Player,
    item: Int,
    amount: Int,
) {
    val log =
        listOf(player.getInteractingItemId(), player.getInteractingOtherItemId()).firstOrNull {
            definitions.containsKey(it)
        } ?: return
    val whittleOption = definitions[log]?.get(item) ?: return
    player.queue(TaskPriority.WEAK) { whittleAction.cut(this, log, whittleOption, amount) }
}
