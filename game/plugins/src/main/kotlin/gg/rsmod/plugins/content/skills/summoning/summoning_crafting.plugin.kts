import gg.rsmod.plugins.content.skills.summoning.SummoningPouchData
import gg.rsmod.plugins.content.skills.summoning.SummoningScrollData
import gg.rsmod.plugins.content.skills.summoning.SummoningInfusing
import kotlin.math.min

on_button(672, 16) {
    val option = player.getInteractingOption()
    val pouchId = player.getInteractingItemId()
    val pouchSlotNum = player.getInteractingSlot()
    val pouchData = SummoningPouchData.getDataByPouchId(pouchId)

    if (pouchData == null) {
        val greyedPouchData = SummoningPouchData.getDataByGreyedPouchIdOrSlotNum(pouchId, pouchSlotNum)
        if (greyedPouchData !=
            null
        ) {
            player.message(
                SummoningPouchData.getIngredientString(greyedPouchData.pouch, player),
                ChatMessageType.GAME_MESSAGE,
            )
        }
        return@on_button
    }

    val maxCraftable = SummoningInfusing.max(player, pouchData)

    if (maxCraftable > 0) {
        when (option) {
            // Infuse 1
            3 -> {
                SummoningInfusing.infuse(player, 1, pouchData)
            }
            // Infuse 5
            2 -> {
                SummoningInfusing.infuse(player, min(5, maxCraftable), pouchData)
            }
            // Infuse 10
            4 -> {
                SummoningInfusing.infuse(player, min(10, maxCraftable), pouchData)
            }
            // Infuse X
            5 -> {
                player.closeInterface(672)
                player.queue {
                    val chosen = this.inputInt()
                    SummoningInfusing.infuse(player, min(chosen, maxCraftable), pouchData)
                }
            }
            // Infuse all
            6 -> {
                SummoningInfusing.infuse(player, maxCraftable, pouchData)
            }
            // List
            7 -> {
                player.message(SummoningPouchData.getIngredientString(pouchId, player), ChatMessageType.GAME_MESSAGE)
            }
        }
    } else {
        player.message(SummoningPouchData.getIngredientString(pouchId, player), ChatMessageType.GAME_MESSAGE)
    }
}

on_button(666, 16) {
    val option = player.getInteractingOption()
    val scrollId = player.getInteractingItemId()
    val scrollSlotNum = player.getInteractingSlot()
    val scrollData = SummoningScrollData.getDataByScrollId(scrollId)

    if (scrollData == null) {
        val greyedScrollData = SummoningScrollData.getDataByGreyedScrollIdOrSlotNum(scrollId, scrollSlotNum)
        if (greyedScrollData !=
            null
        ) {
            player.message(
                SummoningScrollData.getIngredientString(greyedScrollData.scroll, player),
                ChatMessageType.GAME_MESSAGE,
            )
        }
        return@on_button
    }

    val maxCraftable = SummoningInfusing.max(player, scrollData)

    if (maxCraftable > 0) {
        when (option) {
            // Infuse 1
            3 -> {
                SummoningInfusing.infuse(player, 1, scrollData)
            }
            // Infuse 5
            2 -> {
                SummoningInfusing.infuse(player, min(5, maxCraftable), scrollData)
            }
            // Infuse 10
            4 -> {
                SummoningInfusing.infuse(player, min(10, maxCraftable), scrollData)
            }
            // Infuse X
            5 -> {
                player.closeInterface(666)
                player.queue {
                    val chosen = this.inputInt()
                    SummoningInfusing.infuse(player, min(chosen, maxCraftable), scrollData)
                }
            }
            // Infuse all
            6 -> {
                SummoningInfusing.infuse(player, maxCraftable, scrollData)
            }
            // List
            7 -> {
                player.message(SummoningScrollData.getIngredientString(scrollId, player), ChatMessageType.GAME_MESSAGE)
            }
        }
    } else {
        player.message(SummoningScrollData.getIngredientString(scrollId, player), ChatMessageType.GAME_MESSAGE)
    }
}

on_button(672, 19) {
    openScrollInterface(player)
}

on_button(666, 18) {
    openPouchInterface(player)
}
