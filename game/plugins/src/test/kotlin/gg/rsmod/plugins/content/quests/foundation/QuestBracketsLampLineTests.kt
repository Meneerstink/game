package gg.rsmod.plugins.content.quests.foundation

import kotlin.test.Test
import kotlin.test.assertEquals

/** DMM-OSRS-GELIJK 12: choosing a storyline says the OSRS Deadman: Annihilation quest-lamp line; every storyline has one. */
class QuestBracketsLampLineTests {
    @Test
    fun `every storyline of every bracket has a lamp line`() {
        val labels = QuestBrackets.STEPS.flatMap { it.options }.map { it.label }.toSet()
        assertEquals(labels, QuestBrackets.LAMP_LINES.keys, "storylines without (or extra) lamp line")
    }

    @Test
    fun `the lamp line follows the OSRS wording`() {
        val fremennik = QuestBrackets.STEPS.flatMap { it.options }.first { it.label == "Fremennik storyline" }
        assertEquals(
            "You <col=ef1020>complete the Fremennik quest storyline, up to Fremennik Exiles!</col> Check the Quest List to see your new unlocks.",
            QuestBrackets.lampLine(fremennik),
        )
        assertEquals(
            "You rub the lamp and <col=ef1020>complete the Fremennik quest storyline, up to Fremennik Exiles!</col> Check the Quest List to see your new unlocks.",
            QuestBrackets.rubLine(fremennik),
        )
    }
}
