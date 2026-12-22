package gg.rsmod.plugins.content.areas.varrock

import gg.rsmod.plugins.content.mechanics.shops.CoinCurrency

/**
 * @author Alycia <https://github.com/alycii>
 */

create_shop("Lowe's Archery Emporium", CoinCurrency(), purchasePolicy = PurchasePolicy.BUY_STOCK) {
    sampleItems[0] = ShopItem(Items.BRONZE_ARROW, 30, resupplyCycles = 99, sellPrice = 1)
    sampleItems[1] = ShopItem(Items.SHORTBOW, 1, resupplyCycles = 1000)
    sampleItems[2] = ShopItem(Items.LONGBOW, 1, resupplyCycles = 1000)
    items[0] = ShopItem(Items.BRONZE_ARROW, 2000, sellPrice = 1)
    items[1] = ShopItem(Items.IRON_ARROW, 1500, sellPrice = 3)
    items[2] = ShopItem(Items.STEEL_ARROW, 1000, sellPrice = 12)
    items[3] = ShopItem(Items.MITHRIL_ARROW, 800, sellPrice = 32)
    items[4] = ShopItem(Items.ADAMANT_ARROW, 600, sellPrice = 80)
    items[5] = ShopItem(Items.BRONZE_BOLTS, 1500, sellPrice = 1)
    items[6] = ShopItem(Items.SHORTBOW, 4)
    items[7] = ShopItem(Items.LONGBOW, 4)
    items[8] = ShopItem(Items.OAK_SHORTBOW, 3)
    items[9] = ShopItem(Items.OAK_LONGBOW, 3)
    items[10] = ShopItem(Items.WILLOW_SHORTBOW, 2)
    items[11] = ShopItem(Items.WILLOW_LONGBOW, 2)
    items[12] = ShopItem(Items.MAPLE_SHORTBOW, 1)
    items[13] = ShopItem(Items.MAPLE_LONGBOW, 1)
    items[14] = ShopItem(Items.CROSSBOW, 2)
    items[15] = ShopItem(Items.LEATHER_BODY, 10)
    items[16] = ShopItem(Items.LEATHER_GLOVES, 10)
    items[17] = ShopItem(Items.LEATHER_BOOTS, 10)
    items[18] = ShopItem(Items.LEATHER_CHAPS, 10)
    items[19] = ShopItem(Items.STUDDED_CHAPS, 10)
    items[20] = ShopItem(Items.STUDDED_BODY, 10)
    // DMM-OSRS-GELIJK 43: OSRS Wiki Deadman Mode / Lowe's Archery Emporium "In Deadman mode it also sells bone bolts, and Dorgeshuun
    // crossbow". The Wiki gives no Deadman stock: Nardok's Bone Weapons' OSRS stock (5 crossbows, 1,000 bolts) - keuze agent.
    items[21] = ShopItem(Items.DORGESHUUN_CBOW, 5)
    items[22] = ShopItem(Items.BONE_BOLTS, 1000)
}

on_npc_option(npc = Npcs.LOWE, option = "Trade") {
    player.openShop("Lowe's Archery Emporium")
}

on_npc_option(npc = Npcs.LOWE, "talk-to") {
    player.queue {
        chatNpc("Welcome to Lowe's Archery Emporium. Do you want", "to see my wares?")
        when (options("Yes, please.", "No, I prefer to bash things close up.", title = "Select an Option")) {
            1 -> {
                player.openShop("Lowe's Archery Emporium")
            }
            2 -> {
                chatPlayer("No, I prefer to bash things close up.")
                chatNpc("Humph, philistine.")
            }
        }
    }
}
