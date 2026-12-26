package gg.rsmod.plugins.content.areas.barbarianoutpost

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons

/**
 * DIARIES-OSRS 86. OSRS Wiki "Otto Godblessed" / "Zamorakian hasta" / "Transcript:Otto Godblessed" (25-12-2026): Otto turns a Zamorakian
 * spear into a hasta for 300,000 coins, 150,000 with the elite Kandarin diary, and a hasta back into a spear for free.
 */
object OttoHastae {
    const val SPEAR = Items.ZAMORAKIAN_SPEAR
    const val HASTA = OsrsMeleeWeapons.ZAMORAKIAN_HASTA
    const val ELITE_PRICE = 150_000

    fun price(player: Player): Int = if (Diaries.hasClaimed(player, Diaries.Diary.KANDARIN, Diaries.Tier.ELITE)) ELITE_PRICE else 300_000

    /** Every carried spear becomes a hasta, all or nothing; the number made (0 = none carried or not enough coins). */
    fun toHasta(player: Player): Int {
        val inventory = player.inventory
        val spears = inventory.getItemCount(SPEAR)
        val cost = spears * price(player) // at most 28 x 300,000
        if (spears == 0 || inventory.getItemCount(Items.COINS_995) < cost) return 0
        if (!inventory.remove(Items.COINS_995, cost, assureFullRemoval = true).hasSucceeded()) return 0
        return swap(player, SPEAR, HASTA)
    }

    fun toSpear(player: Player): Int = swap(player, HASTA, SPEAR)

    private fun swap(player: Player, from: Int, to: Int): Int {
        val inventory = player.inventory
        val slots = (0 until inventory.capacity).filter { inventory[it]?.id == from }
        slots.forEach { inventory[it] = gg.rsmod.game.model.item.Item(to) }
        if (slots.isNotEmpty()) gg.rsmod.game.model.Trace.log(gg.rsmod.game.model.Trace.Cat.ITEM) { "otto ${player.username} $from -> $to x${slots.size}" }
        return slots.size
    }
}
