package gg.rsmod.plugins.content.areas.voidoutpost

import gg.rsmod.plugins.content.mechanics.shops.CoinCurrency

val shopkeepers = arrayOf(Npcs.SQUIRE_3799)

create_shop("Void Knight General Store", CoinCurrency()) {
    items[0] = ShopItem(Items.EMPTY_POT, 5)
    items[1] = ShopItem(Items.JUG, 2)
    items[2] = ShopItem(Items.SHEARS, 2)
    items[3] = ShopItem(Items.BUCKET, 3)
    items[4] = ShopItem(Items.BOWL, 2, sellPrice = 5)
    items[5] = ShopItem(Items.CAKE_TIN, 2, sellPrice = 13)
    items[6] = ShopItem(Items.TINDERBOX_590, 2)
    items[7] = ShopItem(Items.CHISEL, 2, sellPrice = 1)
    items[8] = ShopItem(Items.HAMMER, 5, sellPrice = 1)
    items[9] = ShopItem(Items.BRONZE_HATCHET, 10, sellPrice = 20)
    items[10] = ShopItem(Items.FIELD_RATION, 25)
}

shopkeepers.forEach {
    on_npc_option(it, "trade") {
        player.openShop("Void Knight General Store")
    }

    on_npc_option(it, "talk-to") {
        player.queue {
            chatNpc("Hi, how can I help you?")
            when (options("What do you have for sale? ", "I'm fine thanks.", title = "Select an Option")) {
                1 -> {
                    player.openShop("Void Knight General Store")
                }
                2 -> {
                    chatPlayer("I'm fine thanks.")
                }
            }
        }
    }
}
