package gg.rsmod.plugins.content.skills.fletching.tippedbolts

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.doubleItemMessageBox
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.grantOrRefund
import gg.rsmod.plugins.api.ext.player

object TippedBoltAction {
    suspend fun attach(
        task: QueueTask,
        data: TippedBoltData,
        amount: Int,
    ) {
        val player = task.player
        val inventory = player.inventory
        repeat(amount) {
            if (!canAttach(task, data)) return
            val made = minOf(inventory.getItemCount(data.plainBolt), inventory.getItemCount(data.tip), SET)
            if (made < 1) return
            if (!inventory.remove(data.plainBolt, made, assureFullRemoval = true).hasSucceeded()) return
            if (!inventory.remove(data.tip, made, assureFullRemoval = true).hasSucceeded()) {
                inventory.add(data.plainBolt, made)
                return
            }
            if (!player.grantOrRefund(Item(data.product, made), listOf(Item(data.plainBolt, made), Item(data.tip, made)))) return
            player.addXp(Skills.FLETCHING, data.experience * made)
            player.filterableMessage("You attach the bolt tips to the bolts.")
            task.wait(2)
        }
    }

    /** OSRS Wiki "Ruby bolts" (10 bolts, 10 tips, 2 ticks): a set per action. The last one may be smaller. */
    const val SET = 10

    /** How many sets (the last one possibly smaller) the player can make. */
    fun sets(player: Player, data: TippedBoltData): Int =
        (minOf(player.inventory.getItemCount(data.plainBolt), player.inventory.getItemCount(data.tip)) + SET - 1) / SET

    private suspend fun canAttach(
        task: QueueTask,
        data: TippedBoltData,
    ): Boolean {
        val player = task.player
        val inventory = player.inventory

        if (!inventory.contains(data.plainBolt) || !inventory.contains(data.tip)) {
            return false
        }

        if (player.skills.getCurrentLevel(Skills.FLETCHING) < data.levelRequirement) {
            task.doubleItemMessageBox(
                "You need a Fletching level of ${data.levelRequirement} to attach these tips.",
                item1 = data.plainBolt,
                item2 = data.tip,
            )
            return false
        }

        return true
    }
}
