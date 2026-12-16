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

    /**
     * OSRS Wiki Elder maul + Statius's warhammer (Deadman Mode): "the first special attack from <weapon> is guaranteed to hit against
     * Tekton". One guard per weapon; weak keys, so a finished raid's Tekton is forgotten. [claim] is true only the first time per Tekton.
     */
    class TektonFirstSpecial {
        private val seen = java.util.Collections.newSetFromMap(java.util.WeakHashMap<Any, Boolean>())
        fun claim(tekton: Any): Boolean = synchronized(seen) { seen.add(tekton) }
    }

    fun isTektonName(name: String?): Boolean = name.equals("Tekton", ignoreCase = true)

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
