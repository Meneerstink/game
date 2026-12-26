package gg.rsmod.plugins.content.skills.thieving

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items

/**
 * AUDIT-2612: the trapped chests of the Thieving skill (OSRS Wiki "Thieving#Chests" and the pages "Chest (10 coins)", "(nature runes)",
 * "(50 coins)", "(steel arrowtips)", "(blood runes)" and "(Ardougne Castle)", 26-12-2026; object ids and the order of the messages: donor
 * Void TrapChests.kt + east_ardougne.objs.toml). All 23 stood on the map with 'Open' and 'Search for traps' and did nothing, so "Steal from
 * the chest in Hemenster" (medium Kandarin diary) could not be done by anybody.
 */
object TrapChests {
    /** [closedTicks] = how long it stays empty; [trap] = the damage of 'Open' without searching, by the hitpoints of that moment. */
    enum class Chest(
        val obj: Int,
        val level: Int,
        val xp: Double,
        val closedTicks: Int,
        val loot: List<Item>,
        val trap: (Int) -> Int,
        val lockpick: Boolean = false,
        val teleport: Tile? = null,
        val event: String,
    ) {
        COINS_10(2566, 13, 7.8, 12, listOf(Item(Items.COINS_995, 10)), { it / 10 + 2 }, event = "10 coins"),
        NATURE_RUNES(2567, 28, 25.0, 25, listOf(Item(Items.NATURE_RUNE), Item(Items.COINS_995, 3)), { it * 12 / 100 + 3 }, event = "nature runes"),
        COINS_50(2568, 43, 125.0, 83, listOf(Item(Items.COINS_995, 50)), { it * 15 / 100 + 4 }, event = "50 coins"),
        STEEL_ARROWTIPS(
            2573, 47, 150.0, 150, listOf(Item(Items.STEEL_ARROWTIPS, 5), Item(Items.COINS_995, 20)), ::magicTrap,
            lockpick = true, event = "steel arrowtips",
        ),

        /** A second trap takes the thief to the house west of Elena's. */
        BLOOD_RUNES(
            2569, 59, 250.0, 225, listOf(Item(Items.BLOOD_RUNE, 2), Item(Items.COINS_995, 500)), ::magicTrap,
            teleport = Tile(2584, 3337, 0), event = "blood runes",
        ),

        /** A second trap takes the thief to Witchaven. */
        ARDOUGNE_CASTLE(
            2570, 72, 500.0, 834,
            listOf(Item(Items.COINS_995, 1000), Item(Items.RAW_SHARK), Item(Items.ADAMANTITE_ORE), Item(Items.UNCUT_SAPPHIRE)), ::magicTrap,
            teleport = Tile(2715, 3285, 0), event = "ardougne castle",
        ),
    }

    /** The same chest standing open and empty (2571: the light one of the same row in the cache). */
    const val EMPTY = 2572
    val EMPTY_IDS = intArrayOf(2571, 2572)

    /** The slots the loot needs in a pack that holds [held]. */
    fun slotsNeeded(chest: Chest, held: (Int) -> Boolean): Int = chest.loot.count { it.id !in STACKS || !held(it.id) }

    private val STACKS = setOf(Items.COINS_995, Items.NATURE_RUNE, Items.BLOOD_RUNE, Items.STEEL_ARROWTIPS)
}

/** "Damage = (9 x Hitpoints + 225) / 50" (wiki, blood rune chest: 22 at 99). */
private fun magicTrap(hitpoints: Int): Int = (9 * hitpoints + 225) / 50
