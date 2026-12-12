package gg.rsmod.plugins.content.combat.specialattack

import gg.rsmod.plugins.content.mechanics.deadman.CorruptedWeapons

object SpecialAttackTooltips {
    private val descriptions = buildMap {
        requireNotNull(SpecialAttackTooltips::class.java.getResourceAsStream("/special-attack-tooltips.tsv")).bufferedReader().useLines { lines ->
            lines.filter { it.isNotBlank() && !it.startsWith("#") }.forEach { line ->
                val (ids, description) = line.split('\t', limit = 2)
                require(description.isNotBlank())
                for (id in ids.split(',')) {
                    require(put(id.toInt(), description) == null) { "Duplicate special attack tooltip for item $id" }
                }
            }
        }
    }

    fun description(weaponId: Int): String? =
        descriptions[weaponId] ?: descriptions[CorruptedWeapons.specialBase(weaponId)]

    /** Native 667 specials without an OSRS counterpart keep the general 667 text. */
    fun hoverText(weaponId: Int): String = description(weaponId) ?: "Select to perform a special attack."
}
