package gg.rsmod.plugins.content.areas.varrock

import gg.rsmod.plugins.api.ext.takeCoins
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.persistNow
import gg.rsmod.plugins.content.mechanics.store.UsefulItems
import gg.rsmod.plugins.content.skills.summoning.Pets

/** HANDIG-0101 (owner 2027-01-01): Gertrude, west of Varrock, sells a kitten in one of six colours. One kitten a player, like every pet. */
object Gertrude {
    /** The colours as the OSRS Wiki names them ("Pet kitten"). */
    val KITTENS: List<Pair<String, Int>> =
        listOf(
            "Grey" to Items.PET_KITTEN, "White" to Items.PET_KITTEN_1556, "Brown" to Items.PET_KITTEN_1557, "Black" to Items.PET_KITTEN_1558,
            "Grey and brown" to Items.PET_KITTEN_1559, "Grey and blue" to Items.PET_KITTEN_1560,
        )

    enum class Result { OK, OWNED, NO_COINS, NO_SPACE }

    fun buy(
        player: Player,
        kitten: Int,
    ): Result {
        val pet = Pets.variantOfItem(kitten)?.pet ?: return Result.NO_SPACE
        if (Pets.whereOwned(player, pet) != null) return Result.OWNED
        if (player.inventory.getItemCount(Items.COINS_995) < UsefulItems.PET_KITTEN) return Result.NO_COINS
        if (Pets.awardOutcome(false, Pets.hasFollower(player), player.inventory.hasSpace, player.bank.hasSpace) == Pets.Award.LOST) return Result.NO_SPACE
        if (!player.takeCoins(UsefulItems.PET_KITTEN, assureFullRemoval = true).hasSucceeded()) return Result.NO_COINS
        Pets.awardItem(player, kitten, purchased = true)
        player.persistNow()
        return Result.OK
    }
}
