package gg.rsmod.plugins.content.skills.summoning

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** PET-SPEC-ICOON: every battle pet with a special has a name, a sentence with real figures and a scroll of its own. */
class PetSpecialTooltipTests {
    private fun lines(name: String) = PetsTests.TABLE.resolveSibling(name).readLines()

    @Test
    fun `every battle pet with a special has a text and nobody else`() {
        assertEquals(FightingPet.ALL.filter { it.special != FightingPet.Special.NONE }.toSet(), PetSpecialTooltip.ALL.keys)
    }

    @Test
    fun `the special move button fires on a click for every battle pet with a special`() {
        PetSpecialTooltip.ALL.keys.forEach { assertTrue(SummoningUi.firesOnClick(null, it), it.petName) }
        assertTrue(SummoningUi.firesOnClick(FamiliarSpecialTarget.INSTANT, null))
        assertFalse(SummoningUi.firesOnClick(FamiliarSpecialTarget.NPC, null), "a familiar that aims still selects his target")
        assertFalse(SummoningUi.firesOnClick(null, null))
    }

    @Test
    fun `every pet has its own scroll with the same name on it`() {
        val scrolls = PetSpecialTooltip.parse(lines("pet_special_scroll_ids.tsv"))
        val drawn = lines("pet_special_scrolls.tsv").filter { !it.startsWith("#") && it.isNotBlank() }.associate { it.split('\t').let { f -> f[0] to f[1] } }
        val pets = PetSpecialTooltip.ALL.mapKeys { PetSpecialTooltip.key(it.key) }
        assertEquals(pets.keys, scrolls.keys)
        assertEquals(scrolls.size, scrolls.values.toSet().size)
        assertEquals(pets.mapValues { it.value.move }, drawn)
    }

    @Test
    fun `the title says how often it is ready and the sentence has its figures`() {
        PetSpecialTooltip.ALL.values.forEach {
            assertTrue(it.title.endsWith(" (ready every 3 minutes)"), it.title)
            assertFalse(it.description.endsWith("."), it.description)
            assertFalse('$' in it.description || '{' in it.description, it.description)
        }
        assertEquals("Guthan's next attack will heal him for ${BarrowsPets.GUTHAN_HEAL} hitpoints", PetSpecialTooltip.ALL.getValue(BarrowsPets.Brother.GUTHAN).description)
    }

    /** Three pets have another name in the game than their constant (Backstabber, Loose Cannon, Slow Death); the sentence uses the name the player sees. */
    @Test
    fun `a sentence that starts with a name starts with the pet's own`() {
        val general = setOf("His", "He", "The")
        PetSpecialTooltip.ALL.forEach { (pet, text) ->
            val first = text.description.substringBefore(' ').substringBefore("'s").trimEnd('\'')
            assertTrue(first in general || first.lowercase() in pet.petName.lowercase(), "${pet.petName}: ${text.description}")
        }
    }
}
