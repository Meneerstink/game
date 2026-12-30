package gg.rsmod.plugins.content.items.food

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills

/**
 * What every ale, spirit, cocktail and pie does to the levels, as on its OSRS Wiki page (audit 30-12). Asgarnian ale gave +12 Strength and the
 * wizard's mind bomb +12 Magic (the formula of a strength potion) where OSRS gives 2 and 3, and both healed 12 instead of 1.
 * The kegs of the Brewing vats are [GeDrinks]; healing is in consumables.tsv and PotionType.
 */
object DrinkEffects {
    /** [flat] + [percent] of the base level up, or of the current level down (so drinking on costs less and less). */
    data class Change(val skill: Int, val flat: Int, val percent: Int, val up: Boolean) {
        fun of(level: Int): Int = flat + level * percent / 100
    }

    private class Builder {
        val changes = mutableListOf<Change>()

        fun up(flat: Int, percent: Int, vararg skills: Int) = skills.forEach { changes += Change(it, flat, percent, true) }

        fun down(flat: Int, percent: Int, vararg skills: Int) = skills.forEach { changes += Change(it, flat, percent, false) }
    }

    private const val ATT = Skills.ATTACK
    private const val STR = Skills.STRENGTH
    private const val DEF = Skills.DEFENCE

    /** "Asgarnian ale (m)" and "Mature cider" are the mature ales; "Premade sgg" is a Short green guy from the Gnome waiter. */
    fun of(itemName: String, magicLevel: Int = 99): List<Change> {
        val name = itemName.lowercase()
        val m = name.endsWith("(m)") || name.startsWith("mature ")
        val extra = if (m) 1 else 0
        return Builder().apply {
            when (name.replace(Regex(""" ?\((m|\d)\)$"""), "").removePrefix("mature ")) {
                "jug of bad wine" -> down(3, 0, ATT) // Attack -3, no healing, it stacks
                "bottle of wine" -> down(3, 0, ATT)
                "beer" -> { up(1, 2, STR); down(1, 6, ATT) }
                "keg of beer" -> { up(2, 10, STR); down(5, 50, ATT) }
                "grog" -> { up(1, 4, STR); down(3, 5, ATT) }
                "bandit's brew" -> { up(1, 0, Skills.THIEVING, ATT); down(3, 6, STR, DEF) }
                "asgarnian ale", "dragon bitter" -> { up(2 + extra, 0, STR); if (m) down(6, 0, ATT) else down(2, 5, ATT) }
                "wizard's mind bomb" -> { up(if (magicLevel < 50) 2 else 3, 0, Skills.MAGIC); down(1, 5, ATT, STR, DEF) }
                "wmb" -> { up(3, 2, Skills.MAGIC); down(2, 5, ATT, STR, DEF) } // "Mature wmb"
                "dwarven stout" -> { up(1 + extra, 0, Skills.MINING, Skills.SMITHING); down(2 + extra, 4, ATT, STR, DEF) }
                "greenman's ale" -> { up(1 + extra, 0, Skills.HERBLORE); if (m) down(2, 0, ATT, STR) else down(3, 0, ATT, STR, DEF) }
                "axeman's folly" -> { up(1 + extra, 0, Skills.WOODCUTTING); down(3 + extra, 0, ATT, STR) }
                "chef's delight" -> { up(1 + extra, 5, Skills.COOKING); down(2 + extra, 5, ATT, STR) }
                "cider" -> { up(1 + extra, 0, Skills.FARMING); down(if (m) 5 else 2, 0, ATT, STR) }
                "slayer's respite" -> { up(if (m) 4 else 2, 0, Skills.SLAYER); down(2, if (m) 0 else 2, ATT, STR) }
                "vodka", "gin", "brandy", "whisky", "karamjan rum", "short green guy", "premade sgg" -> { up(1, 5, STR); down(3, 2, ATT) }
                "wizard blizzard", "premade wiz blz'd" -> { up(1, 6, STR); down(3, 2, ATT) }
                "drunk dragon", "choc saturday", "blurberry special", "premade dr' dragon", "premade choc s'dy", "premade blurb' sp." ->
                    { up(2, 5, STR); down(3, 2, ATT) }
                "cup of tea" -> up(2, 2, ATT)
                // The pies gave no boost at all; the wild pie is the Slayer boost of OSRS.
                "garden pie", "half a garden pie" -> up(3, 0, Skills.FARMING)
                "fish pie", "half a fish pie" -> up(3, 0, Skills.FISHING)
                "admiral pie", "half an admiral pie" -> up(5, 0, Skills.FISHING)
                "wild pie", "half a wild pie" -> { up(5, 0, Skills.SLAYER); up(4, 0, Skills.RANGED) }
                "summer pie", "half a summer pie" -> up(5, 0, Skills.AGILITY) // and 10% run energy: consumables.plugin.kts
                "jangerberries" -> { up(2, 0, ATT); up(1, 0, STR); down(1, 0, DEF) } // and 1 Prayer point
            }
        }.changes
    }

    fun apply(player: Player, itemName: String) =
        of(itemName, player.skills.getMaxLevel(Skills.MAGIC)).forEach {
            if (it.up) GeDrinks.boost(player, it.skill, it.of(player.skills.getMaxLevel(it.skill))) else GeDrinks.drain(player, it.skill, it.flat, it.percent)
        }
}
