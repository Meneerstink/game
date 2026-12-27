package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanBrackets.Bracket
import gg.rsmod.plugins.content.quests.foundation.QuestBrackets
import gg.rsmod.plugins.content.quests.foundation.StorylineLamps

/**
 * What a combat bracket unlocks by itself: the quests and storylines of [QuestBrackets] as the Quest List shows them. The Combat Brackets
 * window that was drawn from this is gone (SPELER-20261227-5): the storyline choice is in [StorylineLamps], the rates in the Info window.
 */
object CombatBracketsUi {
    /** Recipe for Disaster subquests in OSRS order (wiki); a bracket frees those after the previous bracket's count up to its own. */
    val RFD_NAMES =
        listOf(
            "RFD: Another Cook's Quest", "RFD: Mountain Dwarf", "RFD: Goblin Generals", "RFD: Pirate Pete", "RFD: Lumbridge Guide",
            "RFD: Evil Dave", "RFD: Skrach Uglogwee", "RFD: King Awowogei", "RFD: Sir Amik Varze",
        )

    /** The quests a bracket unlocks by itself, as the photo lists them (RFD subquests first). */
    fun bracketQuests(bracket: Bracket): List<String> {
        val i = QuestBrackets.STEPS.indexOfFirst { it.bracket == bracket }
        val step = QuestBrackets.STEPS[i]
        val before = if (i == 0) -1 else QuestBrackets.STEPS[i - 1].rfdSubquests
        val rfd = if (step.rfdSubquests in 0 until QuestBrackets.RFD_COMPLETE) RFD_NAMES.subList(before + 1, step.rfdSubquests + 1) else emptyList()
        return rfd + step.fixed
    }

    fun reached(player: Player, bracket: Bracket): Boolean = bracket.ordinal <= DeadmanBrackets.of(player).ordinal
}
