package gg.rsmod.plugins.content.areas.catherby

import gg.rsmod.plugins.content.mechanics.shops.CoinCurrency

/**
 * @author Alycia <https://github.com/alycii>
 */
create_shop(
    "Harry's Fishing Shop",
    CoinCurrency(),
    containsSamples = false,
    purchasePolicy = PurchasePolicy.BUY_STOCK,
) {
    items[0] = ShopItem(Items.SMALL_FISHING_NET, 5, sellPrice = 5)
    items[1] = ShopItem(Items.FISHING_ROD, 5)
    items[2] = ShopItem(Items.HARPOON, 2, sellPrice = 5)
    items[3] = ShopItem(Items.LOBSTER_POT, 2)
    items[4] = ShopItem(Items.FISHING_BAIT, 1200)
    items[5] = ShopItem(Items.BIG_FISHING_NET, 5)
    items[6] = ShopItem(Items.RAW_SHRIMPS, 0, sellPrice = 5)
    items[7] = ShopItem(Items.RAW_SARDINE, 0)
    items[8] = ShopItem(Items.RAW_HERRING, 0, sellPrice = 10)
    items[9] = ShopItem(Items.RAW_MACKEREL, 0, sellPrice = 15)
    items[10] = ShopItem(Items.RAW_COD, 0, sellPrice = 10)
    items[11] = ShopItem(Items.RAW_ANCHOVIES, 0, sellPrice = 15)
    items[12] = ShopItem(Items.RAW_TUNA, 0, sellPrice = 40)
    items[13] = ShopItem(Items.RAW_LOBSTER, 0, sellPrice = 70)
    items[14] = ShopItem(Items.RAW_BASS, 0, sellPrice = 40)
    items[15] = ShopItem(Items.RAW_SWORDFISH, 0, sellPrice = 80)
    items[16] = ShopItem(Items.RAW_SHARK, 0, sellPrice = 170)
}

on_npc_option(Npcs.HARRY, option = "trade") {
    sendShop(player)
}

on_npc_option(Npcs.HARRY, option = "talk-to") {
    player.queue { chat(this) }
}

on_item_on_item(item1 = Items.SEAWEED, item2 = Items.FISHBOWL_6668) {
    if (HarryPetFish.addSeaweed(player.inventory)) player.message("You put the seaweed in the fishbowl.")
}

on_obj_option(obj = Objs.AQUARIUM, option = "Fish-In") {
    HarryPetFish.fish(player)
}

fun sendShop(player: Player) {
    player.openShop("Harry's Fishing Shop")
}

suspend fun chat(it: QueueTask) {
    val player = it.player
    val supplies = player.inventory.contains(Items.FISHBOWL_6669) ||
        (player.inventory.contains(Items.FISHBOWL_6668) && player.inventory.contains(Items.SEAWEED))
    it.chatNpc(
        "Welcome! You can buy fishing equipment at my store.",
        "We'll also give you a good price for any fish that you",
        "catch.",
        facialExpression = FacialExpression.TALKING,
    )
    when (it.options("Let's see what you've got then.", "Sorry, I'm not interested.", if (supplies) "Can I buy a tiny net?" else "")) {
        1 -> {
            sendShop(it.player)
        }

        2 -> {
            it.chatPlayer(
                "Sorry, I'm not interested.",
                facialExpression = FacialExpression.TALKING,
            )
        }

        3 -> {
            if (player.skills.getCurrentLevel(Skills.FISHING) < 10) {
                it.chatNpc("You need at least level 10 Fishing to catch a pet fish.")
            } else if (HarryPetFish.buyNet(player.inventory)) {
                it.chatNpc("Here you go. Use a fishbowl with water and seaweed to catch a fish in the aquarium.")
            } else {
                it.chatNpc("You'll need 10 coins, room for the net and a fishbowl with water and seaweed.")
            }
        }
    }
}
