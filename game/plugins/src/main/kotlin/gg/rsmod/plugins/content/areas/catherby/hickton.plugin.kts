package gg.rsmod.plugins.content.areas.catherby

import gg.rsmod.plugins.content.mechanics.shops.CoinCurrency
import gg.rsmod.plugins.content.skills.Skillcapes

/**
 * @author Alycia <https://github.com/alycii>
 */
on_npc_option(npc = Npcs.HICKTON, option = "talk-to") {
    player.queue {
        mainChat(this, player)
    }
}

create_shop(
    "Hickton's Archery Emporium",
    CoinCurrency(),
    containsSamples = false,
    purchasePolicy = PurchasePolicy.BUY_STOCK,
) {
    items[0] = ShopItem(Items.BRONZE_BOLTS, 200, sellPrice = 1)
    items[1] = ShopItem(Items.BRONZE_ARROW, 1000, sellPrice = 1)
    items[2] = ShopItem(Items.IRON_ARROW, 800, sellPrice = 3)
    items[3] = ShopItem(Items.STEEL_ARROW, 0, sellPrice = 12)
    items[4] = ShopItem(Items.MITHRIL_ARROW, 0, sellPrice = 32)
    items[5] = ShopItem(Items.ADAMANT_ARROW, 0, sellPrice = 80)
    items[6] = ShopItem(Items.RUNE_ARROW, 0, sellPrice = 400)
    items[7] = ShopItem(Items.BRONZE_BRUTAL, 0)
    items[8] = ShopItem(Items.IRON_BRUTAL, 0)
    items[9] = ShopItem(Items.STEEL_BRUTAL, 0)
    items[10] = ShopItem(Items.BLACK_BRUTAL, 0)
    items[11] = ShopItem(Items.MITHRIL_BRUTAL, 0)
    items[12] = ShopItem(Items.ADAMANT_BRUTAL, 0)
    items[13] = ShopItem(Items.RUNE_BRUTAL, 0)
    items[14] = ShopItem(Items.BRONZE_ARROWTIPS, 1000, sellPrice = 1)
    items[15] = ShopItem(Items.IRON_ARROWTIPS, 800, sellPrice = 2)
    items[16] = ShopItem(Items.STEEL_ARROWTIPS, 600, sellPrice = 6)
    items[17] = ShopItem(Items.MITHRIL_ARROWTIPS, 400, sellPrice = 16)
    items[18] = ShopItem(Items.ADAMANT_ARROWTIPS, 200, sellPrice = 40)
    items[19] = ShopItem(Items.RUNE_ARROWTIPS, 100, sellPrice = 200)
    items[20] = ShopItem(Items.SHORTBOW, 4)
    items[21] = ShopItem(Items.LONGBOW, 2)
    items[22] = ShopItem(Items.CROSSBOW, 2)
    items[23] = ShopItem(Items.OAK_SHORTBOW, 4)
    items[24] = ShopItem(Items.OAK_LONGBOW, 4)
    items[25] = ShopItem(Items.COMP_OGRE_BOW, 10)
    items[26] = ShopItem(Items.STUDDED_BODY, 2)
    items[27] = ShopItem(Items.STUDDED_CHAPS, 2)
    // DMM-OSRS-GELIJK 43: OSRS Wiki Deadman Mode r313 - Hickton's sells the Dorgeshuun crossbow and its bolts in Deadman. No Deadman
    // stock on the Wiki: Nardok's Bone Weapons' OSRS stock (5 crossbows, 1,000 bolts) - keuze agent.
    items[28] = ShopItem(Items.DORGESHUUN_CBOW, 5)
    items[29] = ShopItem(Items.BONE_BOLTS, 1000)
}

on_npc_option(npc = Npcs.HICKTON, option = "trade") {
    player.openShop("Hickton's Archery Emporium")
}

suspend fun mainChat(
    it: QueueTask,
    player: Player,
) {
    it.chatNpc(
        "Welcome to Hickton's Archery Emporium",
        "Do you want to see my wares?",
    )
    when (
        it.options(
            "Yes, please.",
            "Can you sell me a Fletching Skillcape?",
            "No, I prefer to bash things close up.",
        )
    ) {
        FIRST_OPTION -> {
            player.openShop("Hickton's Archery Emporium")
        }
        SECOND_OPTION -> {
            if (player.skills.getMaxLevel(Skills.FLETCHING) >= 99) {
                it.chatNpc(
                    "For a fletcher of your calibre? I'm afraid such things",
                    "do not come cheaply. They cost 99000 coins, to be precise!",
                )
                when (
                    it.options(
                        "99000! That's much too expensive.",
                        "I think I have the money right here, actually.",
                    )
                ) {
                    FIRST_OPTION -> {
                        it.chatNpc(
                            "Not at all; there are many other adventurers who",
                            "would love the opportunity to purchase such a",
                            "prestigious item! You can find me here if you change",
                            "your mind.",
                        )
                    }
                    SECOND_OPTION -> {
                        it.chatPlayer("I think I have the money right here, actually.")
                        if (it.player.inventory.freeSlotCount < 2) {
                            it.chatNpc(
                                "You don't have enough free space in your inventory ",
                                "for me to sell you a Skillcape of Woodcutting.",
                            )
                            it.chatNpc("Come back to me when you've cleared up some space.")
                            return
                        }
                        if (it.player.inventory.getItemCount(Items.COINS_995) >= 99000) {
                            Skills.purchaseSkillcape(it.player, data = Skillcapes.FLETCHING)
                            it.chatNpc("Excellent! Wear that cape with pride my friend.")
                        } else {
                            it.chatPlayer("But, unfortunately, I was mistaken.")
                            it.chatNpc("Well, come back and see me when you do.")
                        }
                    }
                }
            } else {
                it.chatNpc(
                    "Unfortunately I cannot sell you a Skillcape",
                    "of Fletching yet, as you don't meet the",
                    "requirements to wear it. Feel free to",
                    "take a look at my other wares, though.",
                )
            }
        }
    }
}
