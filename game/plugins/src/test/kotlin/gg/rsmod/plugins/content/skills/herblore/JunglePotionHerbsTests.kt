package gg.rsmod.plugins.content.skills.herblore

import gg.rsmod.plugins.api.cfg.Items
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Trufitus only takes clean herbs: each of the five Jungle Potion herbs needs a "Clean" (27-12: Ardrigal, Sito foil and Volencia moss had none). */
class JunglePotionHerbsTests {
    @Test
    fun `every herb of Jungle Potion can be cleaned`() {
        val clean = HerbData.questHerbs
        assertEquals(Zahur.jungleHerbs, clean.keys)
        assertEquals(Items.CLEAN_ARDRIGAL, clean.getValue(Items.GRIMY_ARDRIGAL).clean)
        assertEquals(Items.CLEAN_SITO_FOIL, clean.getValue(Items.GRIMY_SITO_FOIL).clean)
        assertEquals(Items.CLEAN_VOLENCIA_MOSS, clean.getValue(Items.GRIMY_VOLENCIA_MOSS).clean)
        clean.values.forEach { assertEquals(3, it.levelRequirement) }
        assertFalse(clean.keys.any { it in HerbData.grimyHerbDefinitions })
    }
}
