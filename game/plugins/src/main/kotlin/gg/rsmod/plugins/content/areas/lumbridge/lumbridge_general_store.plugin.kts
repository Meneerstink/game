package gg.rsmod.plugins.content.areas.lumbridge

import gg.rsmod.plugins.content.mechanics.shops.CoinCurrency

val shopkeepers = arrayOf(Npcs.SHOPKEEPER, Npcs.SHOP_ASSISTANT)

create_shop("Lumbridge General Store", CoinCurrency()) {
    sampleItems[0] = ShopItem(Items.TINDERBOX_590, 1, resupplyCycles = 1000)
    sampleItems[1] = ShopItem(Items.HAMMER, 1, resupplyCycles = 1000, sellPrice = 1)
    sampleItems[2] = ShopItem(Items.BRONZE_DAGGER, 1, resupplyCycles = 1000)
    items[0] = ShopItem(Items.EMPTY_POT, 5)
    items[1] = ShopItem(Items.JUG, 2)
    items[2] = ShopItem(Items.SHEARS, 5)
    items[3] = ShopItem(Items.BUCKET, 3)
    items[4] = ShopItem(Items.BOWL, 2, sellPrice = 5)
    items[5] = ShopItem(Items.CAKE_TIN, 2, sellPrice = 13)
    items[6] = ShopItem(Items.TINDERBOX_590, 5)
    items[7] = ShopItem(Items.CHISEL, 5, sellPrice = 1)
    items[8] = ShopItem(Items.HAMMER, 5, sellPrice = 1)
    items[9] = ShopItem(Items.NEWCOMER_MAP, 5)
    items[10] = ShopItem(Items.SECURITY_BOOK, 5)
    items[11] = ShopItem(Items.KNIFE, 5, sellPrice = 7)
    items[12] = ShopItem(Items.SPADE, 5, sellPrice = 3)
    items[13] = ShopItem(Items.BRONZE_PICKAXE, 5, sellPrice = 1)
    items[14] = ShopItem(Items.BRONZE_HATCHET, 5, sellPrice = 20)
}

shopkeepers.forEach {
    on_npc_option(it, "trade") {
        player.openShop("Lumbridge General Store")
    }

    on_npc_option(it, "talk-to") {
        player.queue {
            chatNpc("Can I help you at all?")
            when (options("Yes please. What are you selling?", "No thanks.", title = "Select an Option")) {
                1 -> {
                    player.openShop("Lumbridge General Store")
                }
                2 -> {
                    chatPlayer("No thanks.")
                }
            }
        }
    }
}
