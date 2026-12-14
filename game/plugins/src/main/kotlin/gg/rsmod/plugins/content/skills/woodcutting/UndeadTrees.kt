package gg.rsmod.plugins.content.skills.woodcutting

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Varbits
import gg.rsmod.plugins.api.ext.*

object UndeadTrees {
    const val CHOP_STAGE = 150

    fun showChoppableTrees(player: Player) {
        if (player.getVarbit(Varbits.ANIMAL_MAGNETISM_PROGRESS) < CHOP_STAGE) {
            player.setVarbit(Varbits.ANIMAL_MAGNETISM_PROGRESS, CHOP_STAGE)
        }
    }

    fun chop(player: Player) {
        when {
            player.skills.getCurrentLevel(Skills.WOODCUTTING) < 35 ||
                player.skills.getCurrentLevel(Skills.SLAYER) < 18 ->
                player.message("You need 35 Woodcutting and 18 Slayer to chop this tree.")
            !player.inventory.contains(Items.BLESSED_HATCHET) && !player.equipment.contains(Items.BLESSED_HATCHET) ->
                player.message("You need a blessed axe to chop this tree.")
            player.inventory.add(Items.UNDEAD_TWIGS, 1).hasSucceeded() -> {
                player.animate(Anims.CHOP_MITHRIL_HATCHET)
                player.addXp(Skills.WOODCUTTING, 5.0)
                player.filterableMessage("You chop some twigs from the undead tree.")
                Woodcutting.tryBirdNest(player, 1.0 / 268, "tree")
            }
            else -> player.message("Your inventory is too full to hold any twigs.")
        }
    }

    fun blessAxe(player: Player): Boolean {
        val inventory = player.inventory
        if (!inventory.contains(Items.MITHRIL_HATCHET) || !inventory.contains(Items.HOLY_SYMBOL)) return false
        inventory.remove(Items.MITHRIL_HATCHET, 1)
        inventory.remove(Items.HOLY_SYMBOL, 1)
        inventory.add(Items.BLESSED_HATCHET, 1)
        return true
    }
}
