package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.Area
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.diaries.Diaries
import gg.rsmod.plugins.content.diaries.Diaries.Diary
import gg.rsmod.plugins.content.diaries.DiaryItems
import gg.rsmod.plugins.content.diaries.Diaries.Tier

/**
 * SPELER-20261220-7 (owner 20-12 'rechtermuisknop op varrock portal in poh heeft geen grand ex teleport optie'). OSRS Wiki
 * 'Varrock Portal': "Players who have completed the medium Varrock Diary can toggle the portal to teleport to the Grand Exchange
 * instead"; the right-click Toggle changes the default destination of both the portal and the Varrock Teleport spell - here the
 * same [DiaryItems.VARROCK_GE] choice Toby sets (diary_taskmasters).
 */
object PohPortals {
    /** The Grand Exchange landing of the Varrock Teleport spell (teleport_spells.plugin.kts). */
    val GE_AREA = Area(3161, 3474, 3168, 3481)

    fun toggleVarrock(player: Player) {
        if (!Diaries.hasClaimed(player, Diary.VARROCK, Tier.MEDIUM)) {
            player.message("You need to complete the medium Varrock Diary to toggle this portal.")
            return
        }
        val ge = player.attr[DiaryItems.VARROCK_GE] != true
        player.attr[DiaryItems.VARROCK_GE] = ge
        player.message("Your Varrock Portal and Varrock Teleport will now take you to ${if (ge) "the Grand Exchange" else "Varrock Square"}.")
    }
}
