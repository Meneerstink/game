package gg.rsmod.plugins.content.items.food

import gg.rsmod.plugins.api.Skills
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Audit 30-12: the levels of every ale, spirit and cocktail, next to their OSRS Wiki pages. */
class DrinkEffectsTests {
    /** Change at level 99: skill to +up / -down. */
    private fun at99(name: String, magic: Int = 99) =
        DrinkEffects.of(name, magic).associate { it.skill to if (it.up) it.of(99) else -it.of(99) }

    @Test
    fun `an ale is not a strength or magic potion`() {
        assertEquals(mapOf(Skills.STRENGTH to 2, Skills.ATTACK to -6), at99("Asgarnian ale"))
        assertEquals(mapOf(Skills.STRENGTH to 3, Skills.ATTACK to -6), at99("Asgarnian ale (m)"))
        assertEquals(mapOf(Skills.MAGIC to 3, Skills.ATTACK to -5, Skills.STRENGTH to -5, Skills.DEFENCE to -5), at99("Wizard's mind bomb"))
        assertEquals(2, at99("Wizard's mind bomb", magic = 49)[Skills.MAGIC])
        assertEquals(mapOf(Skills.STRENGTH to 2, Skills.ATTACK to -6), at99("Beer"))
        assertEquals(mapOf(Skills.STRENGTH to 4, Skills.ATTACK to -7), at99("Grog"))
        assertEquals(mapOf(Skills.MINING to 1, Skills.SMITHING to 1, Skills.ATTACK to -5, Skills.STRENGTH to -5, Skills.DEFENCE to -5), at99("Dwarven stout"))
        assertEquals(mapOf(Skills.STRENGTH to 6, Skills.ATTACK to -4), at99("Drunk dragon"))
        assertEquals(mapOf(Skills.ATTACK to 3), at99("Cup of tea"))
    }

    @Test
    fun `both halves of a pie give its boost`() {
        for (name in listOf("Wild pie", "Half a wild pie")) assertEquals(mapOf(Skills.SLAYER to 5, Skills.RANGED to 4), at99(name))
        assertEquals(mapOf(Skills.FARMING to 3), at99("Half a garden pie"))
        assertEquals(mapOf(Skills.FISHING to 5), at99("Half an admiral pie"))
        assertEquals(mapOf(Skills.AGILITY to 5), at99("Summer pie"))
    }

    @Test
    fun `every alcoholic drink of the table does something`() {
        val still = setOf("moonlight mead", "moonlight mead (m)", "fruit blast", "pineapple punch", "premade fr' blast", "premade p' punch")
        val drinks =
            File("../../data/cfg/consumables.tsv").readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split("\t") }
                .filter { it[1] == "drink" && it[4] in setOf("1919", "2026", "7742") && GeDrinks.keg(it[0].toInt()) == null }
        assertTrue(drinks.size > 35, "${drinks.size}")
        val nothing = drinks.map { it[8].trim().lowercase() }.filter { it !in still && it != "poison chalice" && DrinkEffects.of(it).isEmpty() }
        assertEquals(emptyList(), nothing)
    }
}
