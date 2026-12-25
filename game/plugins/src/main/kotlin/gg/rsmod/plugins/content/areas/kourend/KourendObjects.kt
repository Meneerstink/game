package gg.rsmod.plugins.content.areas.kourend

import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.areas.kourend.lizardmen.LizardmenDrops
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.global.Seeds
import gg.rsmod.plugins.content.mechanics.pvp.CityGuards
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction

/**
 * The Lovakengj Minecart Network (OSRS Wiki "Lovakengj Minecart Network" + "Minecart (Lovakengj Minecart Network)", 25-12-2026):
 * twelve minecarts, "Travel" to any other station for 20 coins. The free rides need The Forsaken Tower, a quest this world does
 * not have, so the fare always applies.
 */
object MinecartNetwork {
    /** OSRS loc 28835 came in with three imports (CoX surroundings, Hosidius, the Kourend map), so it has three local ids. */
    val CARTS = intArrayOf(62730, 66492, 69990)
    const val FARE = 20

    /** [cart] is the tile of the minecart itself. */
    class Station(val label: String, val cart: Tile)

    val STATIONS =
        listOf(
            Station("Arceuus", Tile(1670, 3832, 0)),
            Station("Farming Guild", Tile(1218, 3738, 0)),
            Station("Hosidius South", Tile(1808, 3480, 0)),
            Station("Hosidius West", Tile(1655, 3542, 0)),
            Station("Kingstown", Tile(1698, 3660, 0)),
            Station("Kourend Woodland", Tile(1571, 3466, 0)),
            Station("Lovakengj", Tile(1518, 3732, 0)),
            Station("Mount Quidamortem", Tile(1254, 3548, 0)),
            Station("Northern Tundras", Tile(1648, 3930, 0)),
            Station("Port Piscarilius", Tile(1760, 3710, 0)),
            Station("Shayzien East", Tile(1590, 3621, 0)),
            Station("Shayzien West", Tile(1414, 3577, 0)),
        )

    /** The conductors (OSRS Wiki "Lovakengj Minecart Network"; ids in data/cfg/npcs/kourend-people.tsv): "Travel" is the ride. */
    val CONDUCTORS = intArrayOf(15804, 15805, 15806, 15807, 15808, 15839, 15991, 15992, 15993, 15994, 15995, 15996)

    /** The station whose minecart stands on or next to [tile]. */
    fun at(tile: Tile): Station? = STATIONS.firstOrNull { it.cart.height == tile.height && it.cart.getDistance(tile) <= 3 }
}

/**
 * The ferrymen of Kourend (OSRS Wiki, 25-12-2026). "Sandicrahb": a trip to Crabclaw Isle is 10,000 coins; the way back is
 * not charged (the Wiki names no price for it). "Captain Magoro" at Land's End sails to Port Sarim or Port Piscarilius for free, to the docks where
 * OSRS has Veos (3054,3245 and 1824,3690).
 */
object KourendFerries {
    class Ferry(val npc: Int, val option: String, val to: String, val at: Tile, val fare: Int = 0)

    const val ISLAND_FARE = 10_000

    val FERRIES =
        listOf(
            Ferry(15832, "travel", "Crabclaw Isle", Tile(1778, 3418, 0), ISLAND_FARE),
            Ferry(15833, "travel", "the mainland", Tile(1782, 3457, 0)),
            Ferry(15824, "port sarim", "Port Sarim", Tile(3053, 3246, 0)),
            Ferry(15824, "port piscarilius", "Port Piscarilius", Tile(1824, 3690, 0)),
            // Veos on the docks of Port Sarim and Port Piscarilius (OSRS Wiki "Veos"): free, to each other and to Land's End.
            Ferry(KourendNpcs.VEOS_PORT_SARIM, "port piscarilius", "Port Piscarilius", Tile(1824, 3690, 0)),
            Ferry(KourendNpcs.VEOS_PORT_SARIM, "land's end", "Land's End", Tile(1504, 3401, 0)),
            Ferry(KourendNpcs.VEOS_PISCARILIUS, "port sarim", "Port Sarim", Tile(3053, 3246, 0)),
            Ferry(KourendNpcs.VEOS_PISCARILIUS, "land's end", "Land's End", Tile(1504, 3401, 0)),
        )

    private const val FADE_IN = 115
    private const val FADE_OUT = 170

    /** Pays [ferry] and sails; refused in a fight like every other transport. */
    fun sail(player: Player, ferry: Ferry) {
        if (player.inventory.getItemCount(Items.COINS_995) < ferry.fare) {
            player.message("You need ${ferry.fare} coins to travel to ${ferry.to}.")
            return
        }
        DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT) {
            if (ferry.fare == 0 || player.inventory.remove(Items.COINS_995, ferry.fare, assureFullRemoval = true).hasSucceeded()) {
                travel(player, CityGuards.nearestWalkable(player.world, ferry.at, radius = 4) ?: ferry.at, "You sail to ${ferry.to}.")
            }
        }
    }

    /** The fade of the travel cart and the charter ships: a WEAK task, so nothing waits on its own fade (travel_cart.plugin.kts, N49). */
    fun travel(player: Player, to: Tile, arrival: String) {
        player.lockingQueue(TaskPriority.WEAK) {
            player.openInterface(FADE_IN, InterfaceDestination.MAIN_SCREEN_FULL)
            wait(3)
            player.moveTo(to)
            player.openInterface(FADE_OUT, InterfaceDestination.MAIN_SCREEN_FULL)
            wait(2)
            player.closeMainInterface()
            player.filterableMessage(arrival)
        }
    }
}

/** The gardeners of Kourend; all of them keep the same "Farming Supplies" (data/cfg/shops/wiki-shops.json). */
val KOUREND_GARDENERS = intArrayOf(15634, 15682, 15860, 15861, 15862, 15863, 15864, 15903)

/**
 * Boaty, the rowing boat on Lake Molch (OSRS Wiki "Boaty", 25-12-2026): "Board" offers the other three docks; the ride is free.
 * The boat is 3x3 and lies in the water, so a rider lands on the dock next to it.
 */
object Boaty {
    const val BOAT = 70283 // OSRS 33614

    /** [boat] is the south-west tile of the boat. */
    class Dock(val label: String, val boat: Tile)

    val DOCKS =
        listOf(
            Dock("Molch Island", Tile(1368, 3640, 0)),
            Dock("Molch", Tile(1343, 3645, 0)),
            Dock("Battlefront", Tile(1383, 3662, 0)),
            Dock("Shayzien", Tile(1405, 3611, 0)),
        )

    fun at(tile: Tile): Dock? = DOCKS.firstOrNull { it.boat.getDistance(tile) <= 4 }
}

/**
 * The three stone chests of the Lizardman Temple (OSRS Wiki "Stone chest", 25-12-2026): "Picklock" at 64 Thieving for 280 xp, the
 * loot is back at once. Chance of success: 31.25% at level 64 up to 60.55% at 99 (skilling chances -56/154, with a lockpick
 * -31/179); a failure sends the thief out of the temple one time in eight.
 */
object StoneChest {
    const val CHEST = 72102 // OSRS 34429
    const val LEVEL = 64
    const val XP = 280.0
    const val LOW = -56
    const val HIGH = 154
    const val LOW_LOCKPICK = -31
    const val HIGH_LOCKPICK = 179

    /** One failure in this many throws the thief out. */
    const val EJECT = 8

    /** Where the temple's own way out (the strange hole) puts a player: Molch, above ground. */
    val OUTSIDE = Tile(1292, 3676, 0)

    /** Dragonstone bolt tips are "Dragon bolt tips" 9193 in this cache. */
    val boltTips =
        DropTableFactory.build {
            main {
                total(37)
                obj(Items.OPAL_BOLT_TIPS, quantityRange = 4..12, slots = 6)
                obj(Items.JADE_BOLT_TIPS, quantityRange = 4..12, slots = 2)
                obj(Items.PEARL_BOLT_TIPS, quantityRange = 4..12, slots = 6)
                obj(Items.TOPAZ_BOLT_TIPS, quantityRange = 4..12, slots = 2)
                obj(9189, quantityRange = 4..12, slots = 2) // sapphire
                obj(9190, quantityRange = 4..12, slots = 3) // emerald
                obj(9191, quantityRange = 4..12, slots = 4) // ruby
                obj(9192, quantityRange = 4..12, slots = 6) // diamond
                obj(Items.DRAGON_BOLT_TIPS, quantityRange = 4..12, slots = 4)
                obj(Items.ONYX_BOLT_TIPS, quantityRange = 4..12, slots = 2)
            }
        }

    val table =
        DropTableFactory.build {
            main {
                total(300)
                obj(Items.COINS_995, quantityRange = 20..260, slots = 100)
                obj(LizardmenDrops.LIZARDMAN_FANG, slots = 85)
                obj(KourendItems.XERICIAN_FABRIC, slots = 66)
                table(Seeds.uncommonSeedTable, slots = 15)
                obj(Items.UNCUT_SAPPHIRE, slots = 12)
                table(boltTips, slots = 10)
                obj(Items.UNCUT_RUBY, slots = 8)
                obj(Items.CLUE_SCROLL_MEDIUM, slots = 3)
                obj(LizardmenDrops.XERICS_TALISMAN_INERT, slots = 1)
            }
        }
}
