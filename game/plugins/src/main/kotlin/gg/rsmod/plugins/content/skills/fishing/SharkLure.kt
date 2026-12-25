package gg.rsmod.plugins.content.skills.fishing

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.skills.slayer.BrimstoneChest

/**
 * Shark lures (OSRS Wiki Shark lure + Raw shark charts): 1, 3 or 5 at a time, used up by every shark caught. More sharks, faster, for
 * less Fishing experience and a rarer Heron.
 */
enum class SharkLure(val amount: Int, val chance: Double, val xp: Double, val petRarity: Int) {
    ONE(1, 3.0, 27.5, 4),
    THREE(3, 4.5, 22.0, 5),
    FIVE(5, 6.0, 17.6, 6),
    ;

    /** An attempt takes 6 ticks without lures and 5.5, 5 or 4.5 with 1, 3 or 5; [coin] decides the half tick. */
    fun ticks(coin: Boolean): Int = when (this) {
        ONE -> if (coin) 5 else 6
        THREE -> 5
        FIVE -> if (coin) 4 else 5
    }

    companion object {
        const val ITEM = BrimstoneChest.SHARK_LURE
        const val TICKS = 6
        val CONFIGURED = AttributeKey<Int>(persistenceKey = "shark_lure_amount")

        fun isShark(fish: Fish) = fish == Fish.SHARK || fish == Fish.BAREHAND_SHARK

        /** The setting for the lures he has: with fewer than configured the biggest step they still fill. */
        fun of(configured: Int, carried: Int): SharkLure? = values().lastOrNull { it.amount <= minOf(configured, carried) }

        fun carried(player: Player): Int = player.inventory.getItemCount(ITEM) + if (TackleBox.holds(player, ITEM)) TackleBox.contents(player)[ITEM] ?: 0 else 0

        fun of(player: Player): SharkLure? = of(player.attr[CONFIGURED] ?: 1, carried(player))
    }
}
