package gg.rsmod.plugins.content.areas.varrock

import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.persistNow
import gg.rsmod.plugins.content.mechanics.store.UsefulItems

/**
 * HANDIG-0101 (owner 2027-01-01: "zoals OSRS"): the Fancy Clothes Store in Varrock makes Gloves of silence from two dark kebbit furs for a fee
 * of 600 coins (OSRS Wiki "Gloves of silence").
 */
object FancyClothesStore {
    enum class Result { OK, NO_FUR, NO_COINS, NO_SPACE }

    /** Furs, coins and gloves change hands together or not at all. */
    fun makeGloves(player: Player): Result {
        val staged = ItemContainer(player.inventory)
        if (!staged.remove(Items.DARK_KEBBIT_FUR, UsefulItems.GLOVES_OF_SILENCE_FURS, assureFullRemoval = true).hasSucceeded()) return Result.NO_FUR
        if (!staged.remove(Items.COINS_995, UsefulItems.GLOVES_OF_SILENCE, assureFullRemoval = true).hasSucceeded()) return Result.NO_COINS
        if (!staged.add(Items.GLOVES_OF_SILENCE, 1, assureFullInsertion = true).hasSucceeded()) return Result.NO_SPACE
        staged.rawItems.indices.forEach { player.inventory[it] = staged[it]?.let(::Item) }
        player.persistNow()
        return Result.OK
    }
}
