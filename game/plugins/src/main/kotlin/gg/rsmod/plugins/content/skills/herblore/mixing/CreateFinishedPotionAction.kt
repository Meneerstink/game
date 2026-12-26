package gg.rsmod.plugins.content.skills.herblore.mixing

import gg.rsmod.plugins.content.scrolls.TreasureTrailSherlock as ClueTasks

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.doubleItemMessageBox
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.api.ext.player

class CreateFinishedPotionAction {
    suspend fun mix(
        task: QueueTask,
        potion: PotionData,
        amount: Int,
    ) {
        val player = task.player
        val inventory = player.inventory
        if (!canMix(task, potion)) {
            return
        }
        player.animate(Anims.MIX_POTION)
        player.playSound(Sfx.GRIND)
        task.wait(1)
        repeat(amount) {
            if (!canMix(task, potion)) {
                return
            }
            val secondaryUsed =
                if (inventory.contains(potion.secondary)) {
                    potion.secondary
                } else {
                    potion.secondaryAlt
                }
            val success =
                secondaryUsed != null &&
                    inventory.remove(potion.primary, assureFullRemoval = true).hasSucceeded() &&
                    // PROJECT48 S08 Sigil of Sustenance: a 50% chance not to consume the secondary ingredient.
                    (
                        (gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils.effective(player, gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil.SUSTENANCE) &&
                            player.world.randomDouble() < 0.50) ||
                            inventory
                                .remove(
                                    secondaryUsed,
                                    assureFullRemoval = true,
                                ).hasSucceeded()
                    )
            if (success) {
                player.addXp(Skills.HERBLORE, potion.experience)
                // Amulet of chemistry: 5% chance of the four-dose potion, same experience.
                val amuletWorn = gg.rsmod.plugins.content.items.jewellery.SilverJewellery.worn(player, gg.rsmod.plugins.content.items.jewellery.SilverJewellery.Jewel.AMULET_OF_CHEMISTRY)
                val made = player.inventory.add(gg.rsmod.plugins.content.items.jewellery.SilverJewellery.brewed(player, potion.product))
                if (made.hasSucceeded() && potion.product == Items.SUPER_DEFENCE_3) ClueTasks.succeeded(player, ClueTasks.Action.SUPER_DEFENCE)
                val ingredientName =
                    player.world.definitions
                        .get(ItemDef::class.java, secondaryUsed!!)
                        .name
                        .lowercase()
                player.filterableMessage("You mix the $ingredientName into your potion.")
                if (amuletWorn && !gg.rsmod.plugins.content.items.jewellery.SilverJewellery.worn(player, gg.rsmod.plugins.content.items.jewellery.SilverJewellery.Jewel.AMULET_OF_CHEMISTRY) && player.attr[gg.rsmod.plugins.content.items.jewellery.SilverJewellery.CHEMISTRY_STOP] == true) return
            }
            player.animate(Anims.MIX_POTION)
            player.playSound(Sfx.GRIND)
            task.wait(2)
        }
    }

    private suspend fun canMix(
        task: QueueTask,
        potion: PotionData,
    ): Boolean {
        val player = task.player
        val inventory = player.inventory
        if (player.skills.getCurrentLevel(Skills.HERBLORE) < potion.levelRequirement) {
            val message = "You need a Herblore level of ${potion.levelRequirement} to make this potion."
            task.doubleItemMessageBox(message, item1 = potion.primary, item2 = potion.secondary)
            player.filterableMessage(message)
            return false
        }
        val hasSecondary = inventory.contains(potion.secondary) || (potion.secondaryAlt?.let { inventory.contains(it) } ?: false)
        return inventory.contains(potion.primary) && hasSecondary
    }
}
