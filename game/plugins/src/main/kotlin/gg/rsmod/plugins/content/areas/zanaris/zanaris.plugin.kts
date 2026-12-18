package gg.rsmod.plugins.content.areas.zanaris

import gg.rsmod.plugins.content.magic.TeleportType
import gg.rsmod.plugins.content.magic.canTeleport
import gg.rsmod.plugins.content.magic.teleport
import gg.rsmod.plugins.content.mechanics.shops.CoinCurrency

val fairyShopkeepers = arrayOf(Npcs.FAIRY_SHOPKEEPER, Npcs.FAIRY_SHOP_ASSISTANT)
val rawChicken = Items.RAW_CHICKEN

on_obj_option(Objs.FAIRY_RING_12094, "use") {
    shedTeleport(player)
}

on_obj_option(Objs.PORTAL_12260, "enter") {
    zanarisTeleport(player)
}

fun shedTeleport(player: Player) {
    player.canTeleport(TeleportType.FAIRY) {
        player.message("The world starts to shimmer...")
        player.teleport(Tile(3202, 3169), TeleportType.FAIRY)
    }
}

fun dragonLairTeleport(player: Player) {
    player.canTeleport(TeleportType.FAIRY) {
        if (player.inventory.remove(rawChicken, 1).hasSucceeded()) {
            player.teleport(Tile(1565, 4356), TeleportType.FAIRY)
        }
    }
}

fun zanarisTeleport(player: Player) {
    player.canTeleport(TeleportType.FAIRY) {
        player.teleport(Tile(2452, 4471), TeleportType.FAIRY)
    }
}

create_shop(
    "Jukat's Sword Shop",
    currency = CoinCurrency(),
    purchasePolicy = PurchasePolicy.BUY_STOCK,
    containsSamples = false,
) {
    items[0] = ShopItem(Items.DRAGON_DAGGER, 30)
    items[1] = ShopItem(Items.DRAGON_LONGSWORD, 10)
}

create_shop(
    "Irksol's Ruby Rings",
    currency = CoinCurrency(),
    purchasePolicy = PurchasePolicy.BUY_STOCK,
    containsSamples = false,
) {
    items[0] = ShopItem(Items.RUBY_RING, 5)
}

create_shop("Zanaris General Store", CoinCurrency()) {
    sampleItems[0] = ShopItem(Items.TINDERBOX_590, 1, resupplyCycles = 1000)
    sampleItems[1] = ShopItem(Items.HAMMER, 1, resupplyCycles = 1000, sellPrice = 1)
    sampleItems[2] = ShopItem(Items.BRONZE_DAGGER, 1, resupplyCycles = 1000)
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
}

fairyShopkeepers.forEach {
    on_npc_option(it, "trade") {
        player.openShop("Zanaris General Store")
    }
}

on_npc_option(Npcs.JUKAT, "trade") {
    player.openShop("Jukat's Sword Shop")
}

on_npc_option(Npcs.IRKSOL, "trade") {
    player.openShop("Irksol's Ruby Rings")
}

on_item_on_obj(Objs.CHICKEN_SHRINE, item = rawChicken) {
    // ONTBREKEND 21 (OSRS Wiki "Evil Chicken's Lair"): "accessible during and after the Recipe for Disaster subquest Freeing Sir Amik
    // Varze" = RFD part 8, open once part 7 (Awowogei) is done (QuestBrackets.rfdSubquests; non-bracket accounts are never gated).
    val q = gg.rsmod.plugins.content.quests.foundation.QuestBrackets
    if (q.applies(player) && q.rfdSubquests(player) < 7) {
        player.message("Nothing interesting happens.")
        return@on_item_on_obj
    }
    dragonLairTeleport(player)
}
