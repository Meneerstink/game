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

on_npc_option(Npcs.GABOOTY, option = "trade-co-op") { player.openShop(GabootyShops.COOPERATIVE) }
on_npc_option(Npcs.GABOOTY, option = "trade-drinks") { player.openShop(GabootyShops.DRINKY_STORE) }
