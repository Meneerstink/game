package gg.rsmod.plugins.content.skills.summoning

import gg.rsmod.plugins.api.Skills
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * RS Wiki "Geyser titan": "When spoken with, the familiar grants a 1 + 3% (rounded down) Ranged temporary level boost."
 * (2011 Knowledge Base: "Ranged Boost (1 + 3% of your level)"). Visible, on Interact - never an invisible boost.
 */
class FamiliarInteractBoostTests {
    @Test
    fun `geyser titan interact boost is 1 plus 3 percent of the base Ranged level, rounded down`() {
        assertEquals(99 + 1 + 2, SummoningBoosts.interactBoostLevel(SummoningPouchData.GEYSER_TITAN, Skills.RANGED, 99))
        assertEquals(70 + 1 + 2, SummoningBoosts.interactBoostLevel(SummoningPouchData.GEYSER_TITAN, Skills.RANGED, 70))
        assertEquals(1 + 1 + 0, SummoningBoosts.interactBoostLevel(SummoningPouchData.GEYSER_TITAN, Skills.RANGED, 1))
        assertNull(SummoningBoosts.interactBoostLevel(SummoningPouchData.GEYSER_TITAN, Skills.MAGIC, 99))
    }

    @Test
    fun `farming familiars boost Farming by the Knowledge Base amounts`() {
        assertEquals(99 + 1, SummoningBoosts.interactBoostLevel(SummoningPouchData.DREADFOWL, Skills.FARMING, 99))
        assertEquals(99 + 1 + 1, SummoningBoosts.interactBoostLevel(SummoningPouchData.COMPOST_MOUND, Skills.FARMING, 99))
        assertEquals(99 + 1 + 3, SummoningBoosts.interactBoostLevel(SummoningPouchData.STRANGER_PLANT, Skills.FARMING, 99))
    }

    /** Owner 2026-12-26 (donor round, point 5): the three Farming familiars joined the geyser titan. */
    @Test
    fun `exactly the four boosting familiars give an interact boost and none of it is invisible`() {
        val boosting = SummoningPouchData.values.filter { pouch -> (0 until 25).any { SummoningBoosts.interactBoostLevel(pouch, it, 99) != null } }.toSet()
        assertEquals(
            setOf(SummoningPouchData.GEYSER_TITAN, SummoningPouchData.DREADFOWL, SummoningPouchData.COMPOST_MOUND, SummoningPouchData.STRANGER_PLANT),
            boosting,
        )
        boosting.forEach { assertEquals(false, it.npc in SummoningBoosts.boostedFamiliars) }
    }
}
