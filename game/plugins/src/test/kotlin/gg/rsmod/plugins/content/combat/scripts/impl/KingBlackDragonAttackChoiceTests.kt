package gg.rsmod.plugins.content.combat.scripts.impl

import gg.rsmod.plugins.content.combat.scripts.impl.KingBlackDragonCombatScript.KbdAttack
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * KBD-AANVAL-OVERGESLAGEN-1812: donor OpenRune/friendscape content/bosses/kbd/KingBlackDragon.kt:74-80 weights
 * melee 3 (melee range only), dragonfire 3, poison 1, freeze 1, shock 1. Every roll gives an attack (none skipped).
 */
class KingBlackDragonAttackChoiceTests {
    private fun spread(inMelee: Boolean): Map<KbdAttack, Int> =
        (0 until KingBlackDragonCombatScript.attackWeightTotal(inMelee))
            .map { KingBlackDragonCombatScript.pickAttack(it, inMelee) }
            .groupingBy { it }
            .eachCount()

    @Test
    fun `in melee range the weights are 3 3 1 1 1 out of 9`() {
        assertEquals(9, KingBlackDragonCombatScript.attackWeightTotal(inMelee = true))
        assertEquals(
            mapOf(KbdAttack.MELEE to 3, KbdAttack.DRAGONFIRE to 3, KbdAttack.POISON to 1, KbdAttack.FREEZE to 1, KbdAttack.SHOCK to 1),
            spread(inMelee = true),
        )
    }

    @Test
    fun `out of melee range there is no melee and the breaths are 3 1 1 1 out of 6`() {
        assertEquals(6, KingBlackDragonCombatScript.attackWeightTotal(inMelee = false))
        assertEquals(
            mapOf(KbdAttack.DRAGONFIRE to 3, KbdAttack.POISON to 1, KbdAttack.FREEZE to 1, KbdAttack.SHOCK to 1),
            spread(inMelee = false),
        )
    }
}
