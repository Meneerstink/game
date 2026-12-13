package gg.rsmod.plugins.content.mechanics.deadman

import gg.rsmod.game.model.attr.PointBalance
import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.persistNow
import gg.rsmod.plugins.content.items.osrs.CrystalColours
import gg.rsmod.plugins.content.mechanics.store.StoreCatalogue
import gg.rsmod.plugins.content.mechanics.prayer.PrayerScrolls

/**
 * SPELER-20261210-9/06 (owner 13-12: 'Winkel bij Nigel' + '5.000 punten'): the Deadeye and Mystic Vigour prayer scrolls. OSRS gets them
 * from the Royal Titans, which this server does not have.
 * 07 (owner 13-12: 'Nigel, 500.000 coins'): a crystal of an elven clan, the OSRS price of Prifddinas. All or nothing, in the order of [SigilStore.buy].
 */
object NigelWares {
    const val SCROLL_PRICE = 5_000
    const val CRYSTAL_PRICE = 500_000
    private val POINTS = StoreCatalogue.Currency.DEADMAN.attr

    enum class Result { OK, ALREADY_LEARNED, NOT_ENOUGH, NO_SPACE }

    fun buyScroll(
        player: Player,
        scroll: PrayerScrolls.Upgrade,
    ): Result {
        if (scroll.learned(player)) return Result.ALREADY_LEARNED
        if (NigelRewardStore.balance(player) < SCROLL_PRICE) return Result.NOT_ENOUGH
        val inventory = ItemContainer(player.inventory)
        if (!DeadmanInventory.add(inventory, Item(scroll.scroll))) return Result.NO_SPACE
        if (!PointBalance.take(player.attr, POINTS, SCROLL_PRICE)) return Result.NOT_ENOUGH
        DeadmanInventory.publish(inventory, player.inventory)
        player.persistNow()
        return Result.OK
    }

    /** The coins come from the inventory; paying the last of them frees the slot the crystal goes in. */
    fun buyCrystal(
        player: Player,
        clan: CrystalColours.Clan,
    ): Result {
        val inventory = ItemContainer(player.inventory)
        if (!inventory.remove(Items.COINS_995, CRYSTAL_PRICE).hasSucceeded()) return Result.NOT_ENOUGH
        if (!DeadmanInventory.add(inventory, Item(clan.crystal))) return Result.NO_SPACE
        DeadmanInventory.publish(inventory, player.inventory)
        player.persistNow()
        return Result.OK
    }
}
