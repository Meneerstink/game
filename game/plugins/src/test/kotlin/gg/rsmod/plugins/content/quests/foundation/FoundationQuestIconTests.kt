package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.tools.importer.QuestMapIconTool
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * QUEST-NPCS-STARTPLEK (owner 2027-01-01: "de minimap iconen verwijderen van de quest npcs op de minimap"): QuestMapIconTool takes the quest icon
 * off every npc that carried it, so the list has to hold every start npc of the old short quests.
 */
class FoundationQuestIconTests {
    @Test
    fun `every old short quest's npc loses the quest icon`() {
        assertEquals(FoundationQuests.OLD_SHORT.map(FoundationQuests::iconNpc).toSet(), QuestMapIconTool.QUEST_NPCS.toSet())
    }
}
