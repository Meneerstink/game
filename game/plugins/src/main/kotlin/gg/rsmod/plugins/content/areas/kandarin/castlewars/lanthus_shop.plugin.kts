package gg.rsmod.plugins.content.areas.kandarin.castlewars

/**
 * K07 N412 part 2: Lanthus' Castle Wars ticket exchange with the OSRS stock and prices (OSRS Wiki "Lanthus"): decorative armour red
 * (this cache: "Basic"), white ("Detailed") and gold ("Intricate") - helm 4/40/400, platebody 8/80/800, platelegs 6/60/600, sword
 * 5/50/500, shield 6/60/600 - the team hoods and cloaks 10 and the three halos 75. The same title as the generated wiki shop
 * (wiki_shops.plugin.kts, RuneScape stock), which therefore steps aside: its RuneScape-only rows (profound decorative armour,
 * ballista parts, Castle Wars achievement capes, faithful shield, halos at 300) are not OSRS. N276/03: the full helms, plateskirts,
 * boots, magic and ranged armour and team banners this cache lacked are imported (CastleWarsRewards), so the stock is the whole
 * OSRS Wiki table (39 rows; stockSize follows the stock so a longer table never loses rows past the default 40).
 */
val LANTHUS_SHOP = "Castle Wars Ticket Exchange"

create_shop(
    LANTHUS_SHOP,
    CastleWarsTickets,
    stockSize = CastleWarsRewards.stock.size,
    containsSamples = false,
    purchasePolicy = PurchasePolicy.BUY_NONE,
) {
    CastleWarsRewards.stock.forEachIndexed { i, (item, price) -> items[i] = ShopItem(item, 1000, sellPrice = price) }
}

on_npc_option(Npcs.LANTHUS, option = "trade-with") { player.openShop(LANTHUS_SHOP) }
