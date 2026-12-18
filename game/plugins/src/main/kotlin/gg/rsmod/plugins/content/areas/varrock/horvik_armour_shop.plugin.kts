package gg.rsmod.plugins.content.areas.varrock

import gg.rsmod.plugins.content.mechanics.shops.CoinCurrency

val shopkeepers = arrayOf(Npcs.HORVIK)

create_shop(
    "Horvik's Armour Shop",
    CoinCurrency(),
    containsSamples = false,
    purchasePolicy = PurchasePolicy.BUY_STOCK,
) {
    items[0] = ShopItem(Items.BRONZE_CHAINBODY, 5)
    items[1] = ShopItem(Items.IRON_CHAINBODY, 3)
    items[2] = ShopItem(Items.BRONZE_MED_HELM, 10)
    items[3] = ShopItem(Items.IRON_MED_HELM, 10)
    items[4] = ShopItem(Items.BRONZE_PLATEBODY, 3)
    items[5] = ShopItem(Items.IRON_PLATEBODY, 1)
    items[6] = ShopItem(Items.BRONZE_SQ_SHIELD, 10)
    items[7] = ShopItem(Items.IRON_SQ_SHIELD, 10)
    items[8] = ShopItem(Items.BRONZE_PLATELEGS, 10)
    items[9] = ShopItem(Items.IRON_PLATELEGS, 1)
    items[10] = ShopItem(Items.BRONZE_PLATESKIRT, 10)
    items[11] = ShopItem(Items.IRON_PLATESKIRT, 10)
    items[12] = ShopItem(Items.STEEL_PLATEBODY, 1)
    items[13] = ShopItem(Items.BLACK_PLATEBODY, 1)
    items[14] = ShopItem(Items.MITHRIL_PLATEBODY, 1)
    items[15] = ShopItem(Items.STEEL_CHAINBODY, 3, sellPrice = 750)
    items[16] = ShopItem(Items.MITHRIL_CHAINBODY, 1, sellPrice = 1950)
    items[17] = ShopItem(Items.STUDDED_BODY, 1, sellPrice = 850)
    items[18] = ShopItem(Items.STUDDED_CHAPS, 1, sellPrice = 750)
}

shopkeepers.forEach {
    on_npc_option(it, "trade") {
        player.openShop("Horvik's Armour Shop")
    }

    on_npc_option(it, "talk-to") {
        player.queue {
            chatNpc("Hello, do you need any help?")
            when (options("No thanks. I'm just looking around.", "Do you want to trade?", title = "Select an Option")) {
                2 -> {
                    player.openShop("Horvik's Armour Shop")
                }
                1 -> {
                    chatPlayer("No, I'm okay for swords right now.")
                }
            }
        }
    }
}
