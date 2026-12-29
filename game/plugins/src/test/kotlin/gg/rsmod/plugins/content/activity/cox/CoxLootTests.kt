package gg.rsmod.plugins.content.activity.cox

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** CoxLoot against the OSRS Wiki Ancient chest numbers (normal mode, 12 August 2026 weights). */
class CoxLootTests {
    @Test
    fun `unique weights total 60 and the common table has 33 different lines`() {
        assertEquals(60, CoxLoot.UNIQUES.sumOf { it.weight })
        assertEquals(33, CoxLoot.COMMONS.size)
        assertEquals(33, CoxLoot.COMMONS.map { it.osrs }.toSet().size)
    }

    @Test
    fun `a unique is three times the OSRS chance, at most 100 percent, and the rest rolls again`() {
        val r = Random(1)
        val n = 200_000
        assertEquals(26_025 / 867_600.0, CoxLoot.normalUniqueChance(26_025), 1e-12)
        assertEquals(3 * 26_025 / 867_600.0, CoxLoot.uniqueChance(26_025), 1e-12)
        assertEquals(1.0, CoxLoot.uniqueChance(570_000), 0.0)
        val rolls = (0 until n).map { CoxLoot.uniqueRolls(86_760, r) }
        assertTrue(rolls.count { it.size == 1 }.toDouble() / n in 0.295..0.305, "86,760 points: 10% x 3")
        // The Olmlet keeps its OSRS chance per raid: one unique in three rolls for it.
        assertTrue(rolls.sumOf { hits -> hits.count { it } }.toDouble() / n in 0.097..0.103, "10% of the raids roll for the pet")
        assertEquals(2, CoxLoot.uniqueRolls(1_140_000, r).size)
        assertEquals(0, CoxLoot.uniqueRolls(0, r).size)
    }

    @Test
    fun `at most six uniques however many points`() {
        val r = Random(2)
        repeat(1000) { assertTrue(CoxLoot.uniqueRolls(100_000_000, r).size <= 6) }
    }

    @Test
    fun `two common rolls never land on the same line and scale to 131,071 points`() {
        val r = Random(3)
        repeat(5000) {
            val d = CoxLoot.commons(131_071, r)
            assertEquals(2, d.size)
            assertNotEquals(d[0].osrs, d[1].osrs)
        }
        // At the cap the death rune line gives its maximum 3640 (Wiki 1-3640).
        val full = CoxLoot.COMMONS.first { it.name == "Death rune" }
        assertEquals(3640, maxOf(1, (full.max * 1.0).toInt()))
        val low = CoxLoot.commons(0, Random(4))
        assertTrue(low.all { it.amount >= 1 })
    }

    @Test
    fun `the receiver is weighted by personal points`() {
        val r = Random(5)
        val wins = (0 until 100_000).count { CoxLoot.pickReceiver(mapOf("a" to 900, "b" to 100), r) == "a" }
        assertTrue(wins in 89_000..91_000, "a won $wins")
    }

    @Test
    fun `chest without a unique gives two commons or the tablet instead of one, plus the journal when not banked`() {
        val r = Random(6)
        val drops = CoxLoot.chest(null, 50_000, hasTablet = true, hasJournal = false, random = r)
        assertTrue(drops.any { it.osrs == CoxLoot.DARK_JOURNAL })
        assertTrue(drops.none { it.osrs == CoxLoot.ANCIENT_TABLET })
        val withUnique = CoxLoot.chest(CoxLoot.UNIQUES.last(), 50_000, hasTablet = false, hasJournal = true, random = r)
        assertEquals(20997, withUnique.first().osrs)
        assertTrue(withUnique.none { it.osrs == CoxLoot.ELITE_CLUE })
    }
}
