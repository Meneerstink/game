package gg.rsmod.plugins.content.skills.agility

import gg.rsmod.plugins.content.mechanics.shops.ItemCurrency

/**
 * Grace in the Rogues' Den (OSRS Wiki "Grace", 3050,4961) and her shop: the graceful outfit and the amylase pack for marks of grace. Text: OSRS Wiki
 * Transcript:Grace. Laps: [LapCounter]. Not here: the second stock for coins.
 */
val GRACE_SHOP = "Grace's Graceful Clothing"

create_shop(
    name = GRACE_SHOP,
    currency = object : ItemCurrency(Graceful.MARK_OF_GRACE, singularCurrency = "mark of grace", pluralCurrency = "marks of grace") {},
    containsSamples = false,
    purchasePolicy = PurchasePolicy.BUY_NONE,
) {
    items[0] = ShopItem(Graceful.HOOD, 100, sellPrice = 35)
    items[1] = ShopItem(Graceful.TOP, 100, sellPrice = 55)
    items[2] = ShopItem(Graceful.LEGS, 100, sellPrice = 60)
    items[3] = ShopItem(Graceful.GLOVES, 100, sellPrice = 30)
    items[4] = ShopItem(Graceful.BOOTS, 100, sellPrice = 40)
    items[5] = ShopItem(Graceful.CAPE, 100, sellPrice = 40)
    items[6] = ShopItem(Graceful.AMYLASE_PACK, 1000, sellPrice = 10)
}

spawn_npc(npc = Graceful.GRACE, x = 3050, z = 4961, height = 1, walkRadius = 2, direction = Direction.SOUTH)

on_npc_option(npc = Graceful.GRACE, option = "trade") {
    player.openShop(GRACE_SHOP)
}

/** OSRS opens its own window here; ours tells the same counts in message boxes. */
suspend fun QueueTask.showLaps() {
    LapCounter.COURSES.entries.chunked(4).forEach { rows ->
        messageBox(rows.joinToString("<br>") { (event, course) -> "$course: ${"%,d".format(java.util.Locale.US, LapCounter.laps(player, event))}" })
    }
}

on_npc_option(npc = Graceful.GRACE, option = "view laps") { player.queue { showLaps() } }

on_npc_option(npc = Graceful.GRACE, option = "toggle counter") { player.queue { chatNpc(LapCounter.toggle(player)) } }

on_npc_option(npc = Graceful.GRACE, option = "talk-to") {
    player.queue {
        chatNpc("What can I do for you?")
        when (options("I don't know. What can you do for me?", "Can I see what you're selling?", "Can I see how many laps I've completed?", "Can I toggle my lap counter?", "I'm alright, thanks.", title = "What would you like to say?")) {
            1 -> {
                chatPlayer("I don't know. What can you do for me?")
                chatNpc("A good question indeed! I'm selling special clothing for Agility enthusiasts.")
                chatNpc("Sometimes, when you're exploring the hidden rooftops of our cities, you'll find one of my Marks.")
                chatNpc("Once you've got enough Marks, I'll exchange them for my Graceful clothing. So, does that interest you?")
                when (options("Can I see what you're selling?", "I'm alright, thanks.", title = "What would you like to say?")) {
                    1 -> {
                        chatPlayer("Can I see what you're selling?")
                        player.openShop(GRACE_SHOP)
                    }
                    2 -> chatPlayer("I'm alright, thanks.")
                }
            }
            2 -> {
                chatPlayer("Can I see what you're selling?")
                player.openShop(GRACE_SHOP)
            }
            3 -> {
                chatPlayer("Can I see how many laps I've completed?")
                showLaps()
            }
            4 -> {
                chatPlayer("Can I toggle my lap counter?")
                chatNpc(LapCounter.toggle(player))
            }
            5 -> chatPlayer("I'm alright, thanks.")
        }
    }
}

on_item_option(Graceful.AMYLASE_PACK, "Open") {
    // The pack leaves its own slot for the crystals, so there is always room.
    if (player.inventory.remove(Graceful.AMYLASE_PACK).hasSucceeded()) {
        player.inventory.add(Items.AMYLASE_CRYSTAL, Graceful.AMYLASE_PER_PACK)
    }
}
