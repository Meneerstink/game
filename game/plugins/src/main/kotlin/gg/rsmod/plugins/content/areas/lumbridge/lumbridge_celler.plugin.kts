package gg.rsmod.plugins.content.areas.lumbridge

import gg.rsmod.plugins.api.cfg.Varbits
import gg.rsmod.plugins.api.ext.getVarbit
import gg.rsmod.plugins.content.mechanics.shops.CoinCurrency

create_shop(
    "Culinaromancer's Chest",
    CoinCurrency(),
    purchasePolicy = PurchasePolicy.BUY_STOCK,
    containsSamples = false,
) {
    items[0] = ShopItem(Items.CHOCOLATE_BAR, 18, sellPrice = 10)
    items[1] = ShopItem(Items.CHEESE, 18, sellPrice = 4)
    items[2] = ShopItem(Items.TOMATO, 18, sellPrice = 4)
    items[3] = ShopItem(Items.COOKING_APPLE, 18, sellPrice = 1)
    items[4] = ShopItem(Items.GRAPES, 7)
    items[5] = ShopItem(Items.POT_OF_FLOUR, 7, sellPrice = 10)
    items[6] = ShopItem(Items.PIZZA_BASE, 1)
    items[7] = ShopItem(Items.EGG, 18)
    items[8] = ShopItem(Items.BUCKET_OF_MILK, 18, sellPrice = 6)
    items[9] = ShopItem(Items.POT_OF_CREAM, 18, sellPrice = 2)
    items[10] = ShopItem(Items.PAT_OF_BUTTER, 9)
    items[11] = ShopItem(Items.SPICE, 18, sellPrice = 239)
    items[12] = ShopItem(Items.PIE_DISH, 18)
    items[13] = ShopItem(Items.CAKE_TIN, 18)
    items[14] = ShopItem(Items.BOWL, 18)
    items[15] = ShopItem(Items.JUG, 18)
    items[16] = ShopItem(Items.EMPTY_POT, 10)
    items[17] = ShopItem(Items.EMPTY_CUP, 18)
    items[18] = ShopItem(Items.BUCKET, 18)
}

// DMM-ARMAGEDDON D7: a new account gets the Recipe for Disaster subquests per combat bracket (QuestBrackets), and the gloves
// follow the subquests as in OSRS (hardleather 0 ... dragon 8, barrows = the whole quest).
val GLOVE_TIERS =
    listOf(
        Items.GLOVES_7453, Items.GLOVES_7454, Items.GLOVES_7455, Items.GLOVES_7456, Items.GLOVES_7457,
        Items.GLOVES_7458, Items.GLOVES_7459, Items.GLOVES_7460, Items.GLOVES_7461, Items.GLOVES_7462,
    )

create_shop(
    "Culinaromancer's Chest ",
    gg.rsmod.plugins.content.mechanics.shops.RequirementCoinCurrency(
        GLOVE_TIERS.withIndex().associate { (tier, item) ->
            item to gg.rsmod.plugins.content.mechanics.shops.PurchaseRule(
                check = { p -> gg.rsmod.plugins.content.quests.foundation.QuestBrackets.gloveRefusal(p, tier) },
            )
        },
    ),
    purchasePolicy = PurchasePolicy.BUY_STOCK,
    stockSize = 20,
    containsSamples = false,
) {
    items[0] = ShopItem(Items.GLOVES_7453, 60, sellPrice = 52)
    items[1] = ShopItem(Items.GLOVES_7454, 60, sellPrice = 104)
    items[2] = ShopItem(Items.GLOVES_7455, 60, sellPrice = 260)
    items[3] = ShopItem(Items.GLOVES_7456, 60, sellPrice = 520)
    items[4] = ShopItem(Items.GLOVES_7457, 60, sellPrice = 1040)
    items[5] = ShopItem(Items.GLOVES_7458, 60, sellPrice = 1560)
    items[6] = ShopItem(Items.GLOVES_7459, 60, sellPrice = 2600)
    items[7] = ShopItem(Items.GLOVES_7460, 60, sellPrice = 5200)
    items[8] = ShopItem(Items.GLOVES_7461, 60, sellPrice = 104000)
    items[9] = ShopItem(Items.GLOVES_7462, 60, sellPrice = 104000)
    items[10] = ShopItem(Items.WOODEN_SPOON, 10, sellPrice = 36)
    items[11] = ShopItem(Items.EGG_WHISK, 10, sellPrice = 52)
    items[12] = ShopItem(Items.SPORK, 10, sellPrice = 338)
    items[13] = ShopItem(Items.SPATULA, 10, sellPrice = 1996)
    items[14] = ShopItem(Items.FRYING_PAN, 10, sellPrice = 1726)
    items[15] = ShopItem(Items.SKEWER, 10, sellPrice = 3328)
    items[16] = ShopItem(Items.ROLLING_PIN, 10, sellPrice = 14976)
    items[17] = ShopItem(Items.KITCHEN_KNIFE, 10, sellPrice = 8320)
    items[18] = ShopItem(Items.MEAT_TENDERISER, 10, sellPrice = 43160)
    items[19] = ShopItem(Items.CLEAVER, 10, sellPrice = 26624)
}

on_obj_option(obj = Objs.TRAPDOOR_36687, option = "climb-down") {
    player.handleLadder(height = 0, underground = true)
}

on_obj_option(obj = Objs.CHEST_12309, option = "buy-food") {
    player.openShop("Culinaromancer's Chest")
}

on_obj_option(obj = Objs.CHEST_12309, option = "buy-items") {
    // DMM-ARMAGEDDON D7: a new account opens the chest with its first bracket subquests (51-70); each glove checks its tier.
    if (gg.rsmod.plugins.content.quests.foundation.QuestBrackets.rfdSubquests(player) < 0) {
        player.message("You must complete Recipe for Disaster before you can buy gloves here.")
        return@on_obj_option
    }
    player.openShop("Culinaromancer's Chest ")
}

on_obj_option(obj = Objs.HOLE_6905, option = "squeeze-through", lineOfSightDistance = 1) {
    // Void LumbridgeCellar: walk onto the hole, face through it, the pipe climb (10580) sliding two tiles on. The old script
    // teleported 2 tiles from wherever the click left the player, unlocked (audit 2026-10-04 fork B).
    val hole = player.getInteractingGameObj()
    player.lockingQueue(lockState = LockState.FULL) {
        try {
            gg.rsmod.plugins.content.skills.agility.walkToTileFrom(this, player, hole.tile)
        } catch (e: gg.rsmod.plugins.content.skills.agility.ObstacleApproachFailed) {
            player.message("I can't reach that!")
            return@lockingQueue
        }
        val direction = if (hole.tile.x == 3219) Direction.EAST else Direction.WEST
        player.faceTile(player.tile.step(direction))
        player.animate(ANIM_CLIMB_THROUGH_PIPE)
        gg.rsmod.plugins.content.skills.agility.exactMoveFrom(this, player, hole.tile.step(direction).step(direction), direction = direction)
        player.message("You squeeze through the hole.")
    }
}

/** Void climb_through_pipe. */
val ANIM_CLIMB_THROUGH_PIPE = 10580
