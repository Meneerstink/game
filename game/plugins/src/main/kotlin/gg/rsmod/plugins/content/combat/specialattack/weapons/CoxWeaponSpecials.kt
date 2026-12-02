package gg.rsmod.plugins.content.combat.specialattack.weapons

import gg.rsmod.plugins.api.NpcSkills

/**
 * The arithmetic of the CoX weapon specials (cox_weapon_specials.plugin.kts; OSRS Wiki Elder maul / Dinh's bulwark), kept apart so it
 * can be tested (COX-TESTGATEN 12).
 */
object CoxWeaponSpecials {
    const val PULVERIZE_PERCENT = 35
    const val TEKTON_MISS_PERCENT = 5
    const val BASH_DRAIN_PERCENT = 5

    /** Elder maul: the CURRENT level loses [percent] (rounded down), so repeated specials stack from the lowered level. */
    fun lowered(level: Int, percent: Int): Int = level - level * percent / 100

    /** Which NpcSkills levels a Shield Bash drains: the highest offensive stat; melee first on a tie. */
    fun bashDrains(attack: Int, strength: Int, ranged: Int, magic: Int): List<Int> {
        val melee = maxOf(attack, strength)
        val top = maxOf(melee, ranged, magic)
        return when (top) {
            melee -> listOf(NpcSkills.ATTACK, NpcSkills.STRENGTH)
            ranged -> listOf(NpcSkills.RANGED)
            else -> listOf(NpcSkills.MAGIC)
        }
    }
}
