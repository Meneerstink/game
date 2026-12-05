package gg.rsmod.plugins.content.mechanics.hud

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.hud.ClientHud
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.content.items.food.Food
import gg.rsmod.plugins.content.items.food.Foods

/**
 * RUNELITE-PLUGINS-12/17: Status Bars restore preview. RuneLite reads a food's heal from its ItemStatChanges table; here the
 * client gets what Foods REALLY heals this player (`heal|<item>:<hitpoints>,...`), at login: the fixed heals of the Food table,
 * anglerfish and sweetcorn from the player's Hitpoints level. Not here: the kebab (a random roll), prayer and run energy.
 */
object StatusBarsHeals {

    const val PREFIX = "heal|"

    fun pairs(hitpointsLevel: Int): List<String> =
        Food.values.mapNotNull { food ->
            val heal = when (food) {
                Food.KEBAB -> 0
                Food.ANGLERFISH, Food.BLIGHTED_ANGLERFISH -> Foods.anglerfishHeal(hitpointsLevel)
                Food.SWEETCORN_BOWL, Food.COOKED_SWEETCORN -> Foods.sweetcornHeal(hitpointsLevel)
                else -> food.hitpoints
            }
            if (heal > 0 && food.item > 0) "${food.item}:$heal" else null
        }.distinct()

    /** The pairs cut into hud messages of at most [ClientHud.MAX_PAYLOAD] characters. */
    fun payloads(pairs: List<String>): List<String> {
        val out = ArrayList<String>()
        val line = StringBuilder()
        for (pair in pairs) {
            if (line.isNotEmpty() && PREFIX.length + line.length + 1 + pair.length > ClientHud.MAX_PAYLOAD) {
                out.add(PREFIX + line)
                line.setLength(0)
            }
            if (line.isNotEmpty()) line.append(',')
            line.append(pair)
        }
        if (line.isNotEmpty()) out.add(PREFIX + line)
        return out
    }

    fun send(player: Player) {
        payloads(pairs(player.skills.getMaxLevel(Skills.CONSTITUTION))).forEach { ClientHud.send(player, it) }
    }
}
