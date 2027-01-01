package gg.rsmod.plugins.content.mechanics.travel

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.quests.QuestStatus

/** The boats from Rellekka to Miscellania, Jatizso and Neitiznot sail for a Fremennik: The Fremennik Trials done (OSRS Wiki). The way back is free. */
object FremennikPassage {
    const val QUEST = "The Fremennik Trials"

    fun open(player: Player): Boolean {
        if (QuestStatus.isCompleted(player, QUEST)) return true
        player.message("You need to complete $QUEST to sail there.")
        return false
    }
}
