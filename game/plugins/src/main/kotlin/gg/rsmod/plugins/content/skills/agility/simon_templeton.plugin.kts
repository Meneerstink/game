package gg.rsmod.plugins.content.skills.agility

import gg.rsmod.game.model.attr.INTERACTING_ITEM_ID
import gg.rsmod.game.model.attr.INTERACTING_ITEM_SLOT

on_npc_option(Npcs.SIMON_TEMPLETON, "talk-to") {
    player.queue {
        chatNpc("I'm Simon Templeton. I'll pay 10,000 coins for each Pyramid top. I buy artefacts from Pyramid Plunder too.")
        when (options("Sell Pyramid tops.", "Sell Pyramid Plunder artefacts.", "Keep them.")) {
            1 -> offerSale(tops = true)
            2 -> offerSale(tops = false)
        }
    }
}

for (item in SimonTempleton.usableArtefacts) {
    on_item_on_npc(item = item, npc = Npcs.SIMON_TEMPLETON) {
        val slot = player.attr[INTERACTING_ITEM_SLOT] ?: return@on_item_on_npc
        if (player.attr[INTERACTING_ITEM_ID] != item || player.inventory[slot]?.id != item) return@on_item_on_npc
        player.queue { offerSale(item == Items.PYRAMID_TOP, slot) }
    }
}

suspend fun QueueTask.offerSale(tops: Boolean, slot: Int? = null) {
    val offer = SimonTempleton.offer(player, tops, slot)
    if (offer.isEmpty()) {
        chatNpc("You have no artefacts I can buy.")
        return
    }
    if (options("Yes, show me the money.", "Keep them.", title = "Sell for ${SimonTempleton.value(offer)} coins?") == 1) {
        chatNpc(SimonTempleton.sell(player, offer, tops, slot))
    }
}
