package gg.rsmod.plugins.content.objs

import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.api.WeaponType
import gg.rsmod.plugins.api.ext.CombatStyle
import gg.rsmod.plugins.content.combat.WeaponCombatData

/**
 * SPELER-20261224-27 (owner: "dogsword kan geen web slashen... controleer alle wapens daarop"): OSRS Wiki "Web" - a web is cut
 * with a knife or with ANY weapon that has a slash attack style, whichever style is selected. The old rule was a fixed list of six
 * weapon classes, which left out every two-handed sword (godswords, the Dogsword), whips and the bladed staves.
 */
object WebSlash {
    fun canSlash(type: WeaponType): Boolean =
        CombatStyle.values().any { WeaponCombatData.getAttackStyleType(type, it)?.styleType == StyleType.SLASH }

    /** Every weapon class that cuts a web. */
    val SLASHING: Set<WeaponType> = WeaponType.values().filter(::canSlash).toSet()
}
