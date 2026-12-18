package gg.rsmod.plugins.content.areas.edgeville

import gg.rsmod.plugins.content.mechanics.shops.CoinCurrency

val shopkeepers = setOf(Npcs.SHOP_ASSISTANT_529, Npcs.SHOPKEEPER_528)

create_shop("Edgeville General Store", currency = CoinCurrency(), containsSamples = false) {
    items[0] = ShopItem(Items.EMPTY_POT, 5)
    items[1] = ShopItem(Items.JUG, 2)
    items[2] = ShopItem(Items.SHEARS, 2)
    items[3] = ShopItem(Items.BUCKET, 3)
    items[4] = ShopItem(Items.BOWL, 2, sellPrice = 5)
    items[5] = ShopItem(Items.CAKE_TIN, 2, sellPrice = 13)
    items[6] = ShopItem(Items.TINDERBOX_590, 2)
    items[7] = ShopItem(Items.CHISEL, 2, sellPrice = 1)
    items[8] = ShopItem(Items.HAMMER, 5, sellPrice = 1)
    items[9] = ShopItem(Items.NEWCOMER_MAP, 5)
    items[10] = ShopItem(Items.SECURITY_BOOK, 5)
    items[11] = ShopItem(Items.KNIFE, 1, sellPrice = 7)
}

shopkeepers.forEach {
    on_npc_option(it, "trade") {
        player.openShop("Edgeville General Store")
    }

    on_npc_option(it, "talk-to") {
        player.queue {
            chatNpc("Can I help you at all?")
            when (options("Yes please. What are you selling?", "No thanks.", title = "Select an Option")) {
                1 -> {
                    player.openShop("Edgeville General Store")
                }
                2 -> {
                    chatPlayer("No thanks.")
                }
            }
        }
    }
}
