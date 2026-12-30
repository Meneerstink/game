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

    /**
     * Audit 30-12, OSRS Wiki "Web" (Mod Ash): the chance in percent that a blade cuts the web. A knife 50; a weapon 20 from +1 slash, its slash bonus
     * from +20 to +99 (a slash sword at least 50), always from +100. The old rule grew tired: after three webs it could not succeed for a while.
     */
    fun weaponChance(type: WeaponType, slashBonus: Int): Int {
        if (type !in SLASHING || type == WeaponType.SALAMANDER) return 0
        val scaled = if (slashBonus >= 20) slashBonus.coerceAtMost(100) else 20
        return if (type == WeaponType.LONG_SWORD) scaled.coerceAtLeast(KNIFE) else scaled
    }

    const val KNIFE = 50
}
