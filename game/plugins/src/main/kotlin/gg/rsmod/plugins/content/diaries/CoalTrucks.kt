package gg.rsmod.plugins.content.diaries

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.diaries.Diaries.Diary

/**
 * DIARIES-OSRS 18-21: the Coal Trucks (OSRS Wiki "Coal Trucks", read 23-12-2026): "Coal can be deposited into the trucks and later
 * retrieved from any truck along the mine track". "120 coal can be stored in the carts if no Kandarin achievement diaries have been
 * completed, though 140, 280, or 308 pieces of coal can be stored in the trucks if the easy, medium, or hard diary is completed
 * (respectively). With the elite diary, the first 200 coal removed in a day are automatically transported to the player's bank.
 * Though the diary reward says placed, you must first place then attempt to remove the coal from the coal truck to initiate
 * transfer to your bank."
 *
 * Messages and flow: donor GregHib/void content/area/kandarin/seers_village/CoalTrucks.kt. One store per player, shared by all
 * four trucks. The map has loc 46394 (no options) on the four truck tiles; coal_trucks.plugin.kts swaps it at start for loc 46539
 * (same model 49788, options Remove-coal + Investigate).
 */
object CoalTrucks {
    const val MAP_TRUCK = Objs.COAL_TRUCK_46394
    const val TRUCK = Objs.COAL_TRUCK_46539

    /** Tile and rotation of the four trucks (three at the mine, one in Seers' Village) - loc_overal.py 46394, 23-12. */
    val TRUCKS: List<Pair<Tile, Int>> = listOf(
        Tile(2574, 3491, 0) to 1,
        Tile(2575, 3491, 0) to 3,
        Tile(2583, 3489, 0) to 3,
        Tile(2698, 3507, 0) to 1,
    )

    const val ELITE_BANK_PER_DAY = 200

    val STORED = AttributeKey<Int>(persistenceKey = "coal_truck_coal")
    val BANK_DAY = AttributeKey<Int>(persistenceKey = "coal_truck_bank_day")
    val BANK_USED = AttributeKey<Int>(persistenceKey = "coal_truck_bank_used")

    /** Perks follow the CLAIMED Kandarin tier, like every other diary reward here. */
    fun capacity(player: Player): Int = when (Diaries.claimed(player, Diary.KANDARIN)) {
        0 -> 120
        1 -> 140
        2 -> 280
        else -> 308
    }

    fun stored(player: Player): Int = (player.attr[STORED] ?: 0).coerceAtLeast(0)

    private fun store(player: Player, amount: Int) {
        if (amount <= 0) player.attr.remove(STORED) else player.attr[STORED] = amount
    }

    /** How much of today's elite bank allowance is used (UTC day, like the other diary dailies). */
    fun bankedToday(player: Player): Int =
        if (player.attr[BANK_DAY] == DiaryItems.utcDay()) (player.attr[BANK_USED] ?: 0).coerceAtLeast(0) else 0

    /** Coal used on a truck: all (unnoted) coal from the inventory, up to the free room. Returns how many went in. */
    fun deposit(player: Player): Int {
        val before = stored(player)
        val space = capacity(player) - before
        if (space <= 0) {
            player.message("The coal truck is full.")
            return 0
        }
        val amount = player.inventory.getItemCount(Items.COAL).coerceAtMost(space)
        if (amount <= 0) return 0
        val removed = player.inventory.remove(Items.COAL, amount).completed
        if (removed <= 0) return 0
        store(player, before + removed)
        player.message("You put the coal in the truck.")
        if (before + removed >= capacity(player)) player.message("The coal truck is now full.")
        return removed
    }

    fun investigate(player: Player) {
        when (val n = stored(player)) {
            0 -> player.message("There is nothing in this coal truck.")
            1 -> player.message("The truck contains one piece of coal.")
            else -> player.message("The truck contains $n pieces of coal.")
        }
    }

    /**
     * Remove-coal: with the elite diary the first [ELITE_BANK_PER_DAY] coal of the day goes straight to the bank, the rest fills
     * the free inventory slots. Coal only leaves the truck for what really arrived (bank or inventory), so nothing is lost or made.
     * Returns banked to taken.
     */
    fun remove(player: Player): Pair<Int, Int> {
        var left = stored(player)
        if (left <= 0) {
            player.message("The coal truck is empty.")
            return 0 to 0
        }
        var banked = 0
        if (Diaries.claimed(player, Diary.KANDARIN) >= 4 && !gg.rsmod.plugins.content.mechanics.pvp.BankSecurity.denyRemoteBanking(player)) {
            val used = bankedToday(player)
            val want = left.coerceAtMost(ELITE_BANK_PER_DAY - used)
            if (want > 0) {
                banked = player.bank.add(Items.COAL, want).completed
                if (banked > 0) {
                    left -= banked
                    player.attr[BANK_DAY] = DiaryItems.utcDay()
                    player.attr[BANK_USED] = used + banked
                    player.message(if (banked == 1) "One piece of coal is transported from the truck to your bank." else "$banked pieces of coal are transported from the truck to your bank.")
                }
            }
        }
        val want = left.coerceAtMost(player.inventory.freeSlotCount)
        val taken = if (want > 0) player.inventory.add(Items.COAL, want).completed else 0
        left -= taken
        store(player, left)
        when {
            banked == 0 && taken == 0 -> player.message("You do not have enough space in your backpack!")
            left == 0 -> player.message("The truck is now empty.")
            taken > 0 -> player.message("You remove some of the coal from the truck.")
        }
        return banked to taken
    }
}
