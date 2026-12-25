package gg.rsmod.plugins.content.skills.fletching.javelins

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.doubleItemMessageBox
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.grantOrRefund
import gg.rsmod.plugins.api.ext.player

object JavelinAction {
    suspend fun attach(
        task: QueueTask,
        data: JavelinData,
        amount: Int,
    ) {
        val player = task.player
        val inventory = player.inventory
        repeat(amount) {
            if (!canAttach(task, data)) return
            val made = minOf(inventory.getItemCount(data.shaft), inventory.getItemCount(data.tip), SET)
            if (made < 1) return
            if (!inventory.remove(data.shaft, made, assureFullRemoval = true).hasSucceeded()) return
            if (!inventory.remove(data.tip, made, assureFullRemoval = true).hasSucceeded()) {
                inventory.add(data.shaft, made)
                return
            }
            if (!player.grantOrRefund(Item(data.product, made), listOf(Item(data.shaft, made), Item(data.tip, made)))) return
            player.addXp(Skills.FLETCHING, data.experience * made)
            player.filterableMessage("You attach the javelin tips to the shafts.")
            task.wait(1)
        }
    }

    /** OSRS Wiki "Rune javelin" (15 shafts, 15 tips, 1 tick): a set per action. The last one may be smaller. */
    const val SET = 15

    /** How many sets (the last one possibly smaller) the player can make. */
    fun sets(player: Player, data: JavelinData): Int =
        (minOf(player.inventory.getItemCount(data.shaft), player.inventory.getItemCount(data.tip)) + SET - 1) / SET

    private suspend fun canAttach(
        task: QueueTask,
        data: JavelinData,
    ): Boolean {
        val player = task.player
        val inventory = player.inventory

        if (!inventory.contains(data.shaft) || !inventory.contains(data.tip)) {
            return false
        }

        if (player.skills.getCurrentLevel(Skills.FLETCHING) < data.levelRequirement) {
            task.doubleItemMessageBox(
                "You need a Fletching level of ${data.levelRequirement} to attach these tips.",
                item1 = data.shaft,
                item2 = data.tip,
            )
            return false
        }

        return true
    }
}
