package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.openInterface
import gg.rsmod.plugins.api.ext.options
import gg.rsmod.plugins.api.ext.setComponentHidden
import gg.rsmod.plugins.api.ext.setComponentSprite
import gg.rsmod.plugins.api.ext.setComponentText
import gg.rsmod.plugins.content.quests.Quest
import gg.rsmod.plugins.content.quests.QuestList
import gg.rsmod.plugins.content.quests.QuestStatus
import gg.rsmod.plugins.content.quests.buildQuestOverview
import gg.rsmod.plugins.content.quests.foundation.ChoiceGroup
import gg.rsmod.plugins.content.quests.foundation.FoundationQuests
import gg.rsmod.plugins.content.quests.foundation.QuestChoices
import gg.rsmod.plugins.content.quests.foundation.QuestGuideUi
import gg.rsmod.plugins.content.quests.foundation.bracket.RecipeForDisaster

/** N500: resolve display aliases once, then use the same live Quest as the classic list's overview. */
object QuestTabDetails {
    private fun canonical(name: String): String = when (name) {
        "Monkey Madness I" -> "Monkey Madness"
        "Mourning's End Part II" -> "Mourning's Ends Part II"
        else -> name
    }

    fun quest(name: String): Quest? =
        gg.rsmod.plugins.content.areas.wilderness.MageArenaIIQuest.takeIf { it.name == name }
            ?: QuestGuideUi.NAMES.entries.firstOrNull { it.value == name }?.key
            ?: Quest.getQuest(canonical(name))
            ?: (FoundationQuests.SHORT + FoundationQuests.COMPLETED).firstOrNull { it.name == canonical(name) }

    const val CHOOSE = "Make my quest choice."

    /** SPELER-20261211-5: the permanent choice ([QuestGuideUi]) starts here, at a quest that is still one of its open cards. */
    fun canChoose(player: Player, quest: Quest): Boolean = ChoiceGroup.values().any { quest in QuestChoices.available(player, it) }

    fun open(player: Player, name: String) {
        val recipePart = CombatBracketsUi.RFD_NAMES.indexOf(name)
        if (recipePart >= 0) {
            player.buildQuestOverview(RecipeForDisaster, name, RecipeForDisaster.partStatus(player, recipePart))
            return
        }
        // N415: MA1 has no registered Quest (no classic quest slot): its journal directly. MA2 is the registered MageArenaIIQuest
        // and opens the same overview as every other quest (its journal through getObjective).
        if (name == "Mage Arena I") {
            val journal = gg.rsmod.plugins.content.areas.wilderness.MageArenaJournal
            journal.open(player, name, journal.first(player))
            return
        }
        quest(name)?.let { quest ->
            if (canChoose(player, quest)) {
                player.queue(TaskPriority.STRONG) {
                    when (options(CHOOSE, "Open the quest journal.", "Cancel.", title = name)) {
                        1 -> if (canChoose(player, quest)) QuestGuideUi.open(player)
                        2 -> player.buildQuestOverview(quest)
                    }
                }
                return
            }
            player.buildQuestOverview(quest)
            return
        }
        // List-only quests still use the same progress calculation as quests with playable implementations.
        val entry = QuestList.ENTRIES.firstOrNull { it.name == canonical(name) }
        val status = entry?.let { QuestStatus.state(player, it.slot) }
        player.setComponentText(178, 14, name)
        player.setComponentSprite(178, 79, 0)
        player.setComponentText(178, 52, if (status == QuestStatus.State.COMPLETED) "Already completed on this server; no playable start location." else "No playable server implementation.")
        player.setComponentText(178, 55, "No requirements enforced on this server.")
        player.setComponentText(178, 59, "<br>No required items on this server.")
        player.setComponentText(178, 62, "No quest combat on this server.")
        player.setComponentText(178, 66, if (entry != null) "<br>${entry.points} quest points in the server quest list." else "<br>No server rewards defined.")
        player.setComponentText(178, 70, status?.journalText ?: "Reference only")
        player.setComponentHidden(178, 27, true)
        player.setComponentHidden(178, 28, false)
        player.openInterface(178, InterfaceDestination.MAIN_SCREEN)
    }
}
