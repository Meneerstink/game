package gg.rsmod.plugins.content.objs

import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction
import gg.rsmod.plugins.content.mechanics.shops.CoinCurrency
import gg.rsmod.plugins.content.skills.agility.shortcut

/*
 * TESTPLAN-3012 (night run 2026-12-31): options that did nothing while OSRS and the 667-era donors know what they do. Every block names
 * its source; objects without a source were left alone.
 */

// Pelters' Veg Stall, the crate next to the pillories of Varrock, Yanille and Seers' Village (RuneScape Wiki; 2009scape BuyCrateOptionPlugin).
val PELTERS = "Pelters' Veg Stall"
create_shop(PELTERS, currency = CoinCurrency(), purchasePolicy = PurchasePolicy.BUY_STOCK, containsSamples = false) {
    items[0] = ShopItem(Items.ROTTEN_TOMATO, amount = 2000, sellPrice = 1) // OSRS Wiki: stock 2,000
}
shortcut(Objs.CRATE_6839, "Buy") { player.openShop(PELTERS) }

// Apple and tar barrels of the Lady Zay, Lunar Isle and Pirates' Cove. OSRS Wiki "Tar barrel" / "Barrel (cooking apples)": 1 in 3 to empty
// it (Mod Ash), full again after 24 seconds. The line is 2009scape's TarBarrelListener.
SmallObjects.BARRELS.forEach { (barrel, contents) ->
    val (item, empty) = contents
    shortcut(barrel, "Take-from") {
        val obj = player.getInteractingGameObj()
        if (!world.isSpawned(obj)) return@shortcut
        if (!player.inventory.add(item).hasSucceeded()) {
            player.message("Not enough space in your inventory!")
            return@shortcut
        }
        if (world.random(2) == 0) {
            player.message("The barrel became empty!")
            world.spawnTemporaryObject(DynamicObject(obj, empty), SmallObjects.BARREL_REFILL_TICKS, DynamicObject(obj))
        }
    }
}

// The nets of Piscatoris: seaweed, back after 3 seconds (OSRS Wiki "Net", 2009scape SeaweedNetHandler; no quest needed on this server).
shortcut(Objs.NET_14973, "Take-from") {
    val net = player.getInteractingGameObj()
    player.queue {
        if (!world.isSpawned(net)) return@queue
        if (player.inventory.isFull) {
            player.message("You do not have space in your inventory.")
            return@queue
        }
        player.animate(Anims.REACH_DOWN)
        wait(1)
        if (!world.isSpawned(net) || !player.inventory.add(Items.SEAWEED).hasSucceeded()) return@queue
        world.spawnTemporaryObject(DynamicObject(net, Objs.NET), 5, DynamicObject(net))
    }
}

// Swamp boaty at Mort'ton: "Board" was there, the quick option costs 10 coins (OSRS Wiki "Swamp Boaty"). Same landing as "Board".
shortcut(6969, "Board ( Pay 10 )") {
    if (player.inventory.getItemCount(Items.COINS_995) < 10) {
        player.message("You need 10 coins to use the boat.")
        return@shortcut
    }
    // Deadman: the 7-second timer first; the fare is taken only when the boat leaves.
    DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT) {
        if (player.inventory.remove(Items.COINS_995, 10, assureFullRemoval = true).hasSucceeded()) player.moveTo(Tile(3500, 3380))
    }
}

// The other two church organs, played like the ones of Lumbridge and Seers' Village.
listOf(416, 30754).forEach { organ ->
    shortcut(organ, "Play") {
        player.animate(3675)
        player.playJingle(72)
    }
}

// Star charts of the Observatory: the 667 "Star Chart Viewer" (2009scape StarChartPlugin and ObservatoryQuestInterfaces).
(25578..25583).forEach { chart ->
    shortcut(chart, "Look-at") { player.openInterface(SmallObjects.STAR_CHART, InterfaceDestination.MAIN_SCREEN) }
}
SmallObjects.CONSTELLATIONS.forEach { (button, sign) ->
    on_button(interfaceId = SmallObjects.STAR_CHART, component = button) {
        player.setComponentModel(SmallObjects.STAR_CHART, SmallObjects.STAR_CHART_MODEL, sign.second)
        player.setComponentText(SmallObjects.STAR_CHART, SmallObjects.STAR_CHART_NAME, sign.first)
    }
}

// Maps of the Varrock Museum: look at the floor he is on, or take one along (OSRS Wiki "Map (Varrock Museum)" and "Museum map").
listOf(24390, 24391, 24392).forEach { map ->
    shortcut(map, "Look-at") { player.openInterface(SmallObjects.museumMap(player.tile.height), InterfaceDestination.MAIN_SCREEN) }
    shortcut(map, "Take") {
        if (!player.inventory.add(Items.MUSEUM_MAP).hasSucceeded()) player.message("You don't have enough space in your inventory.")
    }
}
on_item_option(item = Items.MUSEUM_MAP, option = "Look-at") {
    player.openInterface(SmallObjects.MUSEUM_GROUND, InterfaceDestination.MAIN_SCREEN)
}
SmallObjects.MUSEUM_STAIRS.forEach { (button, floor) ->
    on_button(interfaceId = button.first, component = button.second) {
        player.openInterface(floor, InterfaceDestination.MAIN_SCREEN)
    }
}

// Bell on the watchtower of Jatizso (OSRS Wiki "Bell (Jatizso)").
shortcut(21394, "Ring-bell") { player.message("You ring the warning bell, but everyone ignores it!") }

// Danger signs of Trollheim and the Slayer Tower (2009scape SlayerDangerSignPlugin).
shortcut(Objs.DANGER_SIGN_5127, "Read") {
    player.queue {
        messageBox("<col=FF0000>WARNING!</col>", "This area contains very dangerous creatures!", "Do not pass unless properly prepared!")
    }
}

// Posters in Falador (2009scape WantedPoster).
shortcut(Objs.POSTER_40992, "Look-at") { player.queue { messageBox("Looks like a generic wanted poster.") } }

// The walls around the arenas of the Duel Arena (Darkan DuelArenaController.handleWallLeans).
listOf(3077, 3079, 3082, 3083, 19418, 19422, 27693, 27694, 27695, 27697, 37718, 37719, 37720, 37721, 37722, 37723).forEach { wall ->
    shortcut(wall, "Lean against") { player.message("I wouldn't want to fall in.") }
}

// Black mushroom, now that it can be picked (RuneScape Wiki "Black mushroom": no life points, no harm).
on_item_option(item = Items.BLACK_MUSHROOM, option = "Eat") {
    if (player.inventory.remove(Items.BLACK_MUSHROOM).hasFailed()) return@on_item_option
    player.animate(829)
    player.message("Eugh! It tastes horrible, and stains your fingers black.")
}
