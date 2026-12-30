package gg.rsmod.plugins.content.areas.morytania

import gg.rsmod.plugins.content.mechanics.shops.CoinCurrency

/*
 * NPC-OPTIES-TELLING/05 (23-12): Razmire Keelgan 7899 in Mort'ton - "Trade-General-Store" and "Trade-Builders-Store" did nothing.
 * Stock = OSRS (OpenRune-242 .data/raw-cache/server/shops/razmiregeneralstore.toml + razmirebuildingstore.toml; the Darkan shop
 * data/items/shops/razmire_builders.json has the same five builders' rows). Left out: the OSRS packs that are not in this cache
 * (empty jug pack, empty bucket pack, olive oil pack); the water-filled vial pack is the 667 one. OSRS first wants him cured with
 * Serum 207 (Shades of Mort'ton); npc 7899 is the cured Razmire and that quest does not exist here, so he trades at once.
 */
val RAZMIRE = 7899
val RAZMIRE_GENERAL = "Razmire General Store."
val RAZMIRE_BUILDERS = "Razmire Builders Merchants."

create_shop(RAZMIRE_GENERAL, CoinCurrency(), containsSamples = false) {
    items[0] = ShopItem(Items.EMPTY_POT, 3)
    items[1] = ShopItem(Items.JUG, 2)
    items[2] = ShopItem(Items.SHEARS, 2)
    items[3] = ShopItem(Items.BUCKET, 2)
    items[4] = ShopItem(Items.TINDERBOX_590, 2)
    items[5] = ShopItem(Items.CHISEL, 2, sellPrice = 1)
    items[6] = ShopItem(Items.HAMMER, 5, sellPrice = 1)
    items[7] = ShopItem(Items.OLIVE_OIL_4, 150, sellPrice = 28)
    items[8] = ShopItem(Items.VIAL_OF_WATER, 100, sellPrice = 2)
    items[9] = ShopItem(Items.VIAL_OF_WATER_PACK, 50)
    items[10] = ShopItem(Items.POT_OF_FLOUR, 100, sellPrice = 13)
    items[11] = ShopItem(Items.FLAMTAER_HAMMER, 3)
}

create_shop(RAZMIRE_BUILDERS, CoinCurrency(), purchasePolicy = PurchasePolicy.BUY_STOCK, containsSamples = false) {
    items[0] = ShopItem(Items.LIMESTONE, 1000)
    items[1] = ShopItem(Items.LIMESTONE_BRICK, 1000)
    items[2] = ShopItem(Items.TIMBER_BEAM, 1000)
    items[3] = ShopItem(Items.SWAMP_PASTE, 1000)
    items[4] = ShopItem(Items.PLANK, 10, sellPrice = 1)
}

/**
 * 7899 is a multi-npc without a name or options of its own: varbit 4839 picks what the player sees, 0 = "Afflicted(Razmire)" 1253
 * (Talk-to only) and 1 = Razmire Keelgan 1254 (Talk-to, -, Trade-General-Store, Trade-Builders-Store). Everyone gets the cured
 * Razmire, and the two Trade options are bound on the slots of 1254 (a name lookup on 7899 itself finds no options and stops the boot).
 */
val RAZMIRE_CURED_VARBIT = 4839
val RAZMIRE_GENERAL_SLOT = 3
val RAZMIRE_BUILDERS_SLOT = 4

on_login { player.setVarbit(RAZMIRE_CURED_VARBIT, 1) }

on_npc_option(npc = RAZMIRE, option = RAZMIRE_GENERAL_SLOT) { player.openShop(RAZMIRE_GENERAL) }
on_npc_option(npc = RAZMIRE, option = RAZMIRE_BUILDERS_SLOT) { player.openShop(RAZMIRE_BUILDERS) }
