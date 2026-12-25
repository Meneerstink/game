package gg.rsmod.plugins.content.diaries

import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.api.ext.options
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.content.diaries.DiaryDailyRewards.Result

object DiaryDailyDialogue {
    // The existing 667 Rantz at his Feldip Hills cave is a morph NPC (spawns_10542).
    private const val FELDIP_RANTZ = 8659

    suspend fun offer(task: QueueTask, npc: Npc): Boolean {
        return when (npc.id) {
            FELDIP_RANTZ -> {
                if (Diaries.claimed(task.player, Diaries.Diary.WESTERN) < 1) return false
                if (task.options("Collect daily ogre arrows", "Keep talking") != 1) return false
                val line = when (DiaryDailyRewards.claimArrows(task.player)) {
                    Result.LOCKED -> "Finish the easy Western Provinces Diary before asking for arrows."
                    Result.USED -> "You's already claimed da stabbies today 'uman. Come toe'morrow for mor'"
                    Result.NO_SPACE -> "No space 'uman. Make some for da stabbies."
                    Result.SUCCESS -> "Hav' da stabbies. More toe'morrow if you come see Rantz."
                    Result.NO_BONES -> error("Arrow claims don't take bones")
                }
                task.chatNpc(line, npc = Npcs.RANTZ)
                true
            }
            Npcs.ROBIN -> {
                if (Diaries.claimed(task.player, Diaries.Diary.MORYTANIA) < 2) return false
                if (task.options("Exchange bones for bonemeal and slime", "Keep talking") != 1) return false
                val line = when (DiaryDailyRewards.exchangeBones(task.player)) {
                    Result.LOCKED -> "Complete the medium Morytania Diary to use my bone exchange."
                    Result.USED -> "You've used today's allowance. Return tomorrow for more."
                    Result.NO_BONES -> "Bring me some bones I can grind, with the banknotes left behind."
                    Result.NO_SPACE -> "Make room for both the pots and the buckets and try again."
                    Result.SUCCESS -> "Here's your bonemeal and slime."
                }
                task.chatNpc(line, npc = Npcs.ROBIN)
                true
            }
            else -> false
        }
    }
}
