package gg.rsmod.plugins.content.skills.fletching.whittling

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.content.skills.summoning.FamiliarPerks
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.doubleItemMessageBox
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.grantOrRefund
import gg.rsmod.plugins.api.ext.player
import kotlin.math.min

class WhittleAction(
    val definitions: DefinitionSet,
) {
    suspend fun cut(
        task: QueueTask,
        raw: Int,
        whittleItem: WhittleItem,
        amount: Int,
    ) {
        val player = task.player
        val inventory = player.inventory
        val rawName =
            player.world.definitions
                .get(ItemDef::class.java, raw)
                .name
                .lowercase()
        val productName =
            player.world.definitions
                .get(ItemDef::class.java, whittleItem.product)
                .name
                .removeSuffix("(u)")
                .trim()
                .lowercase()
        val maxCount = min(amount, inventory.getItemCount(raw))

        repeat(maxCount) {
            if (!canCut(task, raw, whittleItem)) {
                player.animate(Anims.RESET)
                return
            }
            if (inventory.contains(Items.KNIFE)) player.animate(Anims.CUT_LOGS) else FamiliarPerks.gnaw(player)
            task.wait(2)
            if (!inventory.remove(raw, assureFullRemoval = true).hasSucceeded()) {
                return
            }
            val made = player.world.random(whittleItem.amountRange)
            if (!player.grantOrRefund(Item(whittleItem.product, made), listOf(Item(raw, 1)))) {
                return
            }
            val message =
                "You carefully cut the $rawName into ${if (made > 1) "$made ${productName}s" else "a $productName"}."
            player.filterableMessage(message)
            player.addXp(Skills.FLETCHING, whittleItem.experience)
            task.wait(1)
        }
    }

    private suspend fun canCut(
        task: QueueTask,
        raw: Int,
        data: WhittleItem,
    ): Boolean {
        val player = task.player
        val inventory = player.inventory
        if (!inventory.contains(Items.KNIFE) && !FamiliarPerks.actsAsKnife(player)) {
            return false
        }
        if (!inventory.contains(raw)) {
            return false
        }
        if (player.skills.getCurrentLevel(Skills.FLETCHING) < data.levelRequirement) {
            task.doubleItemMessageBox(
                "You need a Fletching level of at least ${data.levelRequirement} to make a ${data.itemName}.",
                item1 = raw,
                item2 = data.product,
            )
            return false
        }
        return true
    }
}
