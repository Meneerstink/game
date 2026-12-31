package gg.rsmod.plugins.content.items

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.item.ItemAttribute
import gg.rsmod.game.model.timer.POTION_DELAY
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.heal
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.content.activity.toa.ToaConsumables
import gg.rsmod.plugins.content.items.potion.BrewPotions
import gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions
import gg.rsmod.plugins.content.mechanics.restrictions.RestrictedAction

/**
 * Tea flask (Tower of Life drop): holds five cups of plain tea. Lines from the OSRS Wiki "Transcript:Tea flask"; five servings, 3 hitpoints and
 * the cup's Attack boost per serving, and filling an empty cup from it: RuneScape Wiki 2011 "Tea flask". The servings live on the item itself.
 */
object TeaFlask {
    const val SERVINGS = 5

    /** The plain cups: from the tea stall and from the kitchen table; not nettle tea and not a player-owned house's tea. */
    val PLAIN_TEA = setOf(Items.CUP_OF_TEA, Items.CUP_OF_TEA_1978)

    fun servings(flask: Item): Int = (flask.attr[ItemAttribute.CHARGES] ?: 0).coerceIn(0, SERVINGS)

    fun lookIn(flask: Item): String =
        when (val left = servings(flask)) {
            0 -> "There is no tea in this flask."
            1 -> "There is one serving of tea in this flask."
            else -> "There are $left servings of tea in this flask."
        }

    private fun flask(player: Player, slot: Int): Item? = player.inventory[slot]?.takeIf { it.id == Items.TEA_FLASK }

    fun add(player: Player, flaskSlot: Int, cupSlot: Int): Boolean {
        val flask = flask(player, flaskSlot) ?: return false
        val cup = player.inventory[cupSlot]?.takeIf { it.id in PLAIN_TEA } ?: return false
        if (servings(flask) >= SERVINGS) {
            player.message("The flask is full!")
            return false
        }
        if (!player.inventory.remove(cup.id, 1, beginSlot = cupSlot).hasSucceeded()) return false
        player.inventory.add(Items.EMPTY_CUP, 1, beginSlot = cupSlot)
        flask.attr[ItemAttribute.CHARGES] = servings(flask) + 1
        player.message("You add the tea to the flask.")
        return true
    }

    fun pour(player: Player, flaskSlot: Int, cupSlot: Int): Boolean {
        val flask = flask(player, flaskSlot) ?: return false
        if (player.inventory[cupSlot]?.id != Items.EMPTY_CUP) return false
        if (servings(flask) == 0) {
            player.message("There's nothing left in the flask.")
            return false
        }
        if (!player.inventory.remove(Items.EMPTY_CUP, 1, beginSlot = cupSlot).hasSucceeded()) return false
        player.inventory.add(Items.CUP_OF_TEA, 1, beginSlot = cupSlot)
        flask.attr[ItemAttribute.CHARGES] = servings(flask) - 1
        return true
    }

    fun drink(player: Player, slot: Int): Boolean {
        val flask = flask(player, slot) ?: return false
        if (player.timers.has(POTION_DELAY)) return false
        if (servings(flask) == 0) {
            player.message("There's nothing left in the flask.")
            return false
        }
        // The same gates as a cup of tea: it is a drink, and because it heals it is food too.
        if (ActivityRestrictions.refuse(player, listOf(RestrictedAction.DRINK, RestrictedAction.EAT)) || ToaConsumables.refusesFood(player)) return false
        flask.attr[ItemAttribute.CHARGES] = servings(flask) - 1
        player.timers[POTION_DELAY] = 2
        player.playSound(Sfx.DRINK)
        player.message("You take a drink from the flask...")
        player.forceChat("Ahhh, tea is so refreshing!")
        player.heal(30)
        BrewPotions.endGoading(player)
        val max = player.skills.getMaxLevel(Skills.ATTACK)
        val boosted = max + 2 + max * 2 / 100 // OSRS Wiki "Cup of tea": Attack 2 + 2%
        if (player.skills.getCurrentLevel(Skills.ATTACK) < boosted) player.skills.setCurrentLevel(Skills.ATTACK, boosted)
        if (servings(flask) == 0) player.message("The flask is now empty!")
        return true
    }
}
