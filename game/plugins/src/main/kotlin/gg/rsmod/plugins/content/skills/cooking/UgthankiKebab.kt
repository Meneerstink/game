package gg.rsmod.plugins.content.skills.cooking

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.interpolate
import gg.rsmod.plugins.api.ext.message

/**
 * AUDIT-KLEIN-2312: the ugthanki kebab. OSRS Wiki "Ugthanki kebab" (25-12-2026): tomato, onion and cooked ugthanki meat are chopped into one
 * bowl with a knife, in any order; the mix goes into a pitta bread for 40 Cooking xp and the bowl comes back. The chance of a good one is
 * 46% at level 1 and 193% at level 99 (Mod Ash), a failure is the strange-smelling kebab without xp.
 */
object UgthankiKebab {
    /** (bowl so far, what is chopped into it) -> the bowl after it. */
    val CHOPPING: Map<Pair<Int, Int>, Int> =
        mapOf(
            (Items.BOWL to Items.TOMATO) to Items.CHOPPED_TOMATO,
            (Items.BOWL to Items.UGTHANKI_MEAT) to Items.CHOPPED_UGTHANKI,
            (Items.CHOPPED_TOMATO to Items.ONION) to Items.ONION__TOMATO,
            (Items.CHOPPED_TOMATO to Items.UGTHANKI_MEAT) to Items.UGTHANKI__TOMATO,
            (Items.CHOPPED_ONION to Items.TOMATO) to Items.ONION__TOMATO,
            (Items.CHOPPED_ONION to Items.UGTHANKI_MEAT) to Items.UGTHANKI__ONION,
            (Items.CHOPPED_UGTHANKI to Items.TOMATO) to Items.UGTHANKI__TOMATO,
            (Items.CHOPPED_UGTHANKI to Items.ONION) to Items.UGTHANKI__ONION,
            (Items.ONION__TOMATO to Items.UGTHANKI_MEAT) to Items.KEBAB_MIX,
            (Items.UGTHANKI__TOMATO to Items.ONION) to Items.KEBAB_MIX,
            (Items.UGTHANKI__ONION to Items.TOMATO) to Items.KEBAB_MIX,
        )

    const val GOOD = Items.UGTHANKI_KEBAB_1885
    const val SMELLING = Items.UGTHANKI_KEBAB
    const val XP = 40.0
    private const val LOW = 118
    private const val HIGH = 494

    fun chance(level: Int): Double = (interpolate(LOW, HIGH, level) / 256.0).coerceAtMost(1.0)

    fun chop(player: Player, bowl: Int, food: Int) {
        val product = CHOPPING[bowl to food] ?: return
        if (!player.inventory.contains(Items.KNIFE)) {
            player.message("You need a knife to chop that up.")
            return
        }
        if (!player.inventory.contains(bowl) || !player.inventory.contains(food)) return
        player.inventory.remove(bowl)
        player.inventory.remove(food)
        player.inventory.add(product)
        player.filterableMessage("You chop the ${if (food == Items.UGTHANKI_MEAT) "meat" else if (food == Items.ONION) "onion" else "tomato"} into the bowl.")
    }

    /** One kebab; false when there is nothing left to make it from. [roll] is 0.0 until 1.0. */
    fun make(player: Player, roll: Double): Boolean {
        if (!player.inventory.contains(Items.KEBAB_MIX) || !player.inventory.contains(Items.PITTA_BREAD)) return false
        player.inventory.remove(Items.KEBAB_MIX)
        player.inventory.remove(Items.PITTA_BREAD)
        val good = roll < chance(player.skills.getCurrentLevel(Skills.COOKING))
        player.inventory.add(if (good) GOOD else SMELLING)
        player.inventory.add(Items.BOWL)
        if (good) player.addXp(Skills.COOKING, XP)
        player.filterableMessage(if (good) "You make a delicious ugthanki kebab." else "You make a kebab, but it smells strange.")
        return true
    }
}
