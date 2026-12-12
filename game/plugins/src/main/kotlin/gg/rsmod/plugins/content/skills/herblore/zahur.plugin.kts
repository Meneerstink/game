package gg.rsmod.plugins.content.skills.herblore

import gg.rsmod.game.model.attr.INTERACTING_ITEM_ID
import gg.rsmod.game.model.attr.INTERACTING_ITEM_SLOT

on_npc_option(Npcs.ZAHUR, "talk-to") {
    player.queue {
        chatNpc("I can clean all of your herbs at once, or I can do individual herbs if you show them to me. The fee is 200 coins per herb.")
        while (true) {
            when (options("Please clean all my herbs.", "Why would I pay for you to clean herbs?", "Maybe another time.")) {
                1 -> {
                    cleanHerbs()
                    break
                }
                2 -> chatNpc("My customers sometimes hope to get a better price by selling herbs they couldn't clean themselves.")
                else -> break
            }
        }
    }
}

for (item in Zahur.recipes(world.definitions, noted = true).keys + Zahur.jungleHerbs) {
    on_item_on_npc(item = item, npc = Npcs.ZAHUR) {
        val slot = player.attr[INTERACTING_ITEM_SLOT] ?: return@on_item_on_npc
        if (player.attr[INTERACTING_ITEM_ID] != item || player.inventory[slot]?.id != item) return@on_item_on_npc
        player.queue {
            if (player.inventory[slot]?.id == item) cleanHerbs(slot)
        }
    }
}

suspend fun QueueTask.cleanHerbs(slot: Int? = null) {
    val offer = Zahur.offer(player, slot)
    if (offer.isEmpty()) {
        chatNpc(Zahur.unavailable(player))
        return
    }
    if (options("Yes, clean them.", "No thanks.", title = "Pay ${Zahur.cost(offer)} coins?") == 1) {
        chatNpc(Zahur.clean(player, offer, slot))
    }
}
