package gg.rsmod.plugins.content.areas.burthorpe

import gg.rsmod.plugins.content.mechanics.shops.CoinCurrency

/**
 * @author Alycia <https://github.com/alycii>
 */

create_shop(
    "Burthorpe Supplies",
    currency = CoinCurrency(),
    purchasePolicy = PurchasePolicy.BUY_TRADEABLES,
    containsSamples = false,
) {
    items[0] = ShopItem(Items.EMPTY_POT, amount = 3)
    items[1] = ShopItem(Items.JUG, amount = 2)
    items[2] = ShopItem(Items.SHEARS, amount = 2)
    items[3] = ShopItem(Items.BUCKET, amount = 2)
    items[4] = ShopItem(Items.TINDERBOX_590, amount = 2)
    items[5] = ShopItem(Items.CHISEL, amount = 2, sellPrice = 1)
    items[6] = ShopItem(Items.HAMMER, amount = 5, sellPrice = 1)
    items[7] = ShopItem(Items.KNIFE, amount = 2, sellPrice = 7)
    items[8] = ShopItem(Items.EMPTY_CUP, amount = 20)
}

on_npc_option(npc = Npcs.WISTAN, option = "talk-to") {
    player.queue {
        chatPlayer(
            "Hi",
            facialExpression = FacialExpression.NORMAL,
        )
        chatNpc(
            "Welcome to Burthorpe Supplies.",
            "Your last shop before heading north into the mountains!",
            facialExpression = FacialExpression.NORMAL,
        )
        chatNpc(
            "Would you like to buy something?",
            facialExpression = FacialExpression.NORMAL,
        )
        when (options("Yes, please.", "No, thanks.")) {
            FIRST_OPTION -> {
                chatPlayer("Yes, please.")
                player.openShop("Burthorpe Supplies")
            }
            SECOND_OPTION -> {
                chatPlayer("No, thanks")
            }
        }
    }
}

on_npc_option(Npcs.WISTAN, "trade") {
    player.openShop("Burthorpe Supplies")
}
