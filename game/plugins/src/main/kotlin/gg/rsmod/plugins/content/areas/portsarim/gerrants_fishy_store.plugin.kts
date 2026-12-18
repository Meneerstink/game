package gg.rsmod.plugins.content.areas.portsarim

import gg.rsmod.plugins.content.mechanics.shops.CoinCurrency

create_shop(
    "Gerrant's Fishy Business",
    currency = CoinCurrency(),
    purchasePolicy = PurchasePolicy.BUY_STOCK,
    containsSamples = false,
) {
    items[0] = ShopItem(Items.SMALL_FISHING_NET, 5, sellPrice = 5)
    items[1] = ShopItem(Items.FISHING_ROD, 5)
    items[2] = ShopItem(Items.FLY_FISHING_ROD, 5)
    items[3] = ShopItem(Items.HARPOON, 2, sellPrice = 5)
    items[4] = ShopItem(Items.LOBSTER_POT, 2)
    items[5] = ShopItem(Items.CRAYFISH_CAGE, 10)
    items[6] = ShopItem(Items.FISHING_BAIT, 1500)
    items[7] = ShopItem(Items.FEATHER, 1000, sellPrice = 2)
    items[8] = ShopItem(Items.RAW_SHRIMPS, 0, sellPrice = 5)
    items[9] = ShopItem(Items.RAW_SARDINE, 200)
    items[10] = ShopItem(Items.RAW_HERRING, 0, sellPrice = 10)
    items[11] = ShopItem(Items.RAW_ANCHOVIES, 0, sellPrice = 15)
    items[12] = ShopItem(Items.RAW_TROUT, 0, sellPrice = 10)
    items[13] = ShopItem(Items.RAW_PIKE, 0, sellPrice = 20)
    items[14] = ShopItem(Items.RAW_SALMON, 0, sellPrice = 30)
    items[15] = ShopItem(Items.RAW_TUNA, 0, sellPrice = 40)
    items[16] = ShopItem(Items.RAW_LOBSTER, 0, sellPrice = 70)
    items[17] = ShopItem(Items.RAW_SWORDFISH, 0, sellPrice = 80)
}

on_npc_option(Npcs.GERRANT, option = "trade") {
    sendShop(player)
}

on_npc_option(Npcs.GERRANT, option = "talk-to") {
    // PROJECT48: Gerrant hands out the lava eel in Heroes' Quest (the bracket quest step).
    player.queue {
        if (gg.rsmod.plugins.content.quests.foundation.FoundationQuests.talk(this, Npcs.GERRANT)) return@queue
        chat(this)
    }
}

on_global_item_pickup {
    val interactingItem = player.getInteractingGroundItem()
    if (interactingItem.item == 7957 && interactingItem.tile.x == 3016 && interactingItem.tile.z == 3229) {
        player.lockingQueue {
            val remove = player.inventory.remove(7957)
            player.faceTile(Tile(interactingItem.tile.x, interactingItem.tile.z + 1))
            wait(2)
            if (remove.hasSucceeded()) {
                player.inventory.add(Items.WHITE_APRON)
            }
            player.message("You take an apron. It feels freshly starched and smells of laundry.")
            player.animate(Anims.REACH_FORWARD_OPEN)
        }
    }
}

fun sendShop(player: Player) {
    player.openShop("Gerrant's Fishy Business")
}

suspend fun chat(it: QueueTask) {
    it.chatNpc(
        "Welcome! You can buy fishing equipment at my store.",
        "We'll also buy anything you catch off you.",
        facialExpression = FacialExpression.HAPPY_TALKING,
    )
    when (it.options("Let's see what you've got then.", "Sorry, I'm not interested.")) {
        1 -> {
            it.chatPlayer(
                "Let's see what you've got then.",
                facialExpression = FacialExpression.TALKING,
            )
            sendShop(it.player)
        }

        2 -> {
            it.chatPlayer(
                "Sorry, I'm not interested.",
                facialExpression = FacialExpression.TALKING,
            )
        }
    }
}
