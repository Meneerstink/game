package gg.rsmod.plugins.content.areas.falador

import gg.rsmod.plugins.content.mechanics.shops.CoinCurrency

/*
 * AUDIT-2612: Sir Vyvin sold nothing and did not even answer, so the elite Falador diary ("Purchase a White 2h Sword from Sir Vyvin") could
 * not be done by anyone. Stock, prices and lines: OSRS Wiki "White Knight Armoury" (Master) and "Transcript:Sir Vyvin" (26-12-2026).
 * ADAPTED: the full Master stock for everybody; the White Knight ranks belong to Wanted!, which cannot be played here.
 */
val ARMOURY = "White Knight Master Armoury"
val WHITE_ARMOURY =
    listOf(
        Items.WHITE_CHAINBODY to 1440, Items.WHITE_PLATELEGS to 1920, Items.WHITE_PLATESKIRT to 1920, Items.WHITE_MED_HELM to 576,
        Items.WHITE_SQ_SHIELD to 1152, Items.WHITE_FULL_HELM to 1056, Items.WHITE_KITESHIELD to 1632, Items.WHITE_PLATEBODY to 3840,
        Items.WHITE_BOOTS to 576, Items.WHITE_GLOVES to 6, Items.WHITE_DAGGER to 240, Items.WHITE_SWORD to 624, Items.WHITE_MACE to 432,
        Items.WHITE_MAGIC_STAFF to 200, Items.WHITE_LONGSWORD to 960, Items.WHITE_WARHAMMER to 980, Items.WHITE_BATTLEAXE to 1248,
        Items.WHITE_SCIMITAR to 768, Items.WHITE_CLAWS to 360, Items.WHITE_2H_SWORD to 1920, Items.WHITE_HALBERD to 1920,
    )

create_shop(ARMOURY, CoinCurrency(), containsSamples = false, purchasePolicy = PurchasePolicy.BUY_STOCK) {
    WHITE_ARMOURY.forEachIndexed { index, (item, price) -> items[index] = ShopItem(item, 20, sellPrice = price) }
}

on_npc_option(npc = Npcs.SIR_VYVIN, option = "talk-to") {
    player.queue {
        chatPlayer("Hello.")
        chatNpc("Greetings traveller.")
        when (options("Do you have anything to trade?", "Why are there so many knights in this city?", "Farewell.")) {
            1 -> {
                chatPlayer("Do you have anything to trade?")
                chatNpc("Well of course! I AM the White Knights armourer after all!")
                player.openShop(ARMOURY)
            }
            2 -> {
                chatPlayer("Why are there so many knights in this city?")
                chatNpc(
                    "We are the White Knights of Falador. We are the most powerful order of knights in the land. We are helping the king " +
                        "Vallance rule the kingdom as he is getting old and tired.",
                )
            }
            3 -> chatPlayer("Farewell.")
        }
    }
}
