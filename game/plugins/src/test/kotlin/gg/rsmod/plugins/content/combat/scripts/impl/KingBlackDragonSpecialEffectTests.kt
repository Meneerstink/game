package gg.rsmod.plugins.content.combat.scripts.impl

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * WILDY-BAZEN-1512/03: the poison, freeze and shock side effects of the King Black Dragon's coloured breaths land 1 in 3.
 * Donor values: OpenRune-Server KingBlackDragon.kt (poison/freeze chance = 1, outOf = 3; statDrain odds(1, 3)) and
 * Kronos-184 KingBlackDragon.java (Random.rollDie(3, 1) for freeze, shock and poison).
 */
class KingBlackDragonSpecialEffectTests {
    @Test
    fun `the coloured breath side effects land 1 in 3 like the donors`() {
        assertEquals(3, KingBlackDragonCombatScript.SPECIAL_EFFECT_OUT_OF)
        val landed = (0 until KingBlackDragonCombatScript.SPECIAL_EFFECT_OUT_OF).count { KingBlackDragonCombatScript.specialEffectLands(it) }
        assertEquals(1, landed)
        assertTrue(KingBlackDragonCombatScript.specialEffectLands(0))
        assertFalse(KingBlackDragonCombatScript.specialEffectLands(1))
        assertFalse(KingBlackDragonCombatScript.specialEffectLands(2))
    }

    @Test
    fun `poison, freeze and shock are each gated by the roll instead of firing on every breath`() {
        val src =
            File("src/main/kotlin/gg/rsmod/plugins/content/combat/scripts/impl/KingBlackDragonCombatScript.kt").readText()
        // World.random(n) is inclusive, so the roll must ask for 0..2.
        assertTrue(src.contains("world.random(SPECIAL_EFFECT_OUT_OF - 1)"))
        listOf("target.poison(8)", "target.freeze(cycles = 6)", "player.skills.decrementCurrentLevel(it, drain, capped = false)").forEach { effect ->
            val at = src.indexOf(effect)
            assertTrue(at > 0, effect)
            val gate = src.lastIndexOf("if (rollSpecialEffect(npc.world))", at)
            assertTrue(gate in 0 until at && at - gate < 300, "$effect is not behind the 1 in 3 roll")
        }
    }
}
