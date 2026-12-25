package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.attr.*
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.content.quests.QuestStatus
import gg.rsmod.plugins.content.skills.SkillcapePerks
import gg.rsmod.plugins.content.skills.Skillcapes
import gg.rsmod.plugins.content.skills.slayer.data.Assignment
import gg.rsmod.plugins.content.skills.slayer.data.SlayerMaster
import gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable

/** Shared assignment commit, also used after a suspended cape/sigil dialogue. World-thread transactions never suspend. */
object SlayerTasks {
    fun cancel(player: Player): Boolean {
        if (!player.attr.has(SLAYER_ASSIGNMENT) || !player.subtractSlayerPoints(30)) return false
        player.removeSlayerAssignment()
        return true
    }

    fun canUse(player: Player, master: SlayerMaster): Boolean {
        if (player.skills.getMaxLevel(Skills.SLAYER) < master.reqSlayerLevel) return false
        if (player.combatLevel < master.requiredCombatLevel && !SkillcapePerks.worn(player, Skillcapes.SLAYER)) return false
        val quest = when (master) {
            SlayerMaster.CHAELDAR -> "Lost City"
            SlayerMaster.DURADEL, SlayerMaster.LAPALOK -> "Shilo Village"
            else -> null
        }
        return quest == null || QuestStatus.isCompleted(player, quest)
    }

    fun assign(player: Player, master: SlayerMaster, task: Assignment, amount: Int, cost: Int = 0): Boolean {
        if (cost < 0 || player.attr.has(SLAYER_ASSIGNMENT) || (player.attr[SLAYER_AMOUNT] ?: 0) > 0) return false
        if (!canUse(player, master) || task !in gg.rsmod.plugins.content.skills.slayer.data.slayerData.getAssignmentsForMaster(master)) return false
        if (task.assignment.identifier in SlayerBlocks.tasks(player, master.id) ||
            task.requirement.any { !it.hasRequirement(player) } || task.questRequirement?.hasRequirement(player) == false) return false
        if (amount !in SlayerTaskTable.amount(player, task, master)) return false
        if (!SlayerPartners.canAssign(player, task)) return false
        if (master == SlayerMaster.KONAR && !Konar.offers(player, task.assignment)) return false
        if (cost > 0 && !player.subtractSlayerPoints(cost)) return false
        player.attr.remove(Krystilia.TASK)
        player.attr[SLAYER_ASSIGNMENT] = task.assignment.identifier
        player.attr[SLAYER_PREVIOUS_TASK] = task.assignment.identifier
        player.attr[SLAYER_AMOUNT] = amount
        player.attr[SLAYER_MASTER] = master.id
        if (master == SlayerMaster.KONAR) Konar.roll(player, task.assignment) else player.attr.remove(Konar.AREA)
        SlayerPartners.copyAssignment(player)
        return true
    }
}
