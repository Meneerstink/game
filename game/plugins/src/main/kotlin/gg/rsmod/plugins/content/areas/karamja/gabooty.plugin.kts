package gg.rsmod.plugins.content.areas.karamja

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.content.mechanics.shops.ItemCurrency

fun sticksShop(
    title: String,
    stock: List<Pair<Int, Int>>,
    sells: Double,
) = create_shop(
    title,
    ItemCurrency(Items.TRADING_STICKS, "trading stick", "trading sticks"),
    containsSamples = false,
    purchasePolicy = PurchasePolicy.BUY_STOCK,
) {
    stock.forEachIndexed { i, (item, amount) ->
        val value = world.definitions.get(ItemDef::class.java, item).cost
        items[i] = ShopItem(item, amount, sellPrice = GabootyShops.price(value, sells), buyPrice = GabootyShops.price(value, GabootyShops.BUYS))
    }
}

sticksShop(GabootyShops.COOPERATIVE, GabootyShops.COOPERATIVE_STOCK, GabootyShops.COOPERATIVE_SELLS)
sticksShop(GabootyShops.DRINKY_STORE, GabootyShops.DRINKY_STORE_STOCK, GabootyShops.DRINKY_STORE_SELLS)

// He is spawned as 2520 but a player sees and clicks 2519 or 2521 (a varbit npc: with or without his stick), so every form that has the options.
listOf(2519, Npcs.GABOOTY, Npcs.GABOOTY_2521).forEach { form ->
    if (if_npc_has_option(form, "trade-co-op")) on_npc_option(form, option = "trade-co-op") { player.openShop(GabootyShops.COOPERATIVE) }
    if (if_npc_has_option(form, "trade-drinks")) on_npc_option(form, option = "trade-drinks") { player.openShop(GabootyShops.DRINKY_STORE) }
}
