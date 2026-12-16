package gg.rsmod.plugins.content.areas.catherby

import gg.rsmod.game.model.container.ItemContainer
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.addXp
import gg.rsmod.plugins.api.ext.interpolate
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.diaries.Diaries
import kotlin.random.Random

object HarryPetFish {
    fun addSeaweed(inventory: ItemContainer): Boolean {
        val bowl = inventory.rawItems.indexOfFirst { it?.id == Items.FISHBOWL_6668 }
        if (bowl < 0 || inventory.remove(Items.SEAWEED, assureFullRemoval = true).hasFailed()) return false
        inventory[bowl] = Item(Items.FISHBOWL_6669)
        return true
    }

    fun buyNet(inventory: ItemContainer): Boolean {
        if (!inventory.contains(Items.FISHBOWL_6669) &&
            !(inventory.contains(Items.FISHBOWL_6668) && inventory.contains(Items.SEAWEED))
        ) return false

        val planned = ItemContainer(inventory)
        if (planned.remove(Items.COINS_995, 10, assureFullRemoval = true).hasFailed() ||
            planned.add(Items.TINY_NET, assureFullInsertion = true).hasFailed()
        ) return false

        for (slot in 0 until inventory.capacity) {
            val before = inventory[slot]
            val after = planned[slot]
            if (before?.id != after?.id || before?.amount != after?.amount) inventory[slot] = after
        }
        return true
    }

    fun fish(player: Player) {
        val level = player.skills.getCurrentLevel(Skills.FISHING)
        if (level < 10) {
            player.message("You need level 10 Fishing to fish in the aquarium.")
            return
        }

        val inventory = player.inventory
        val bowl = inventory.rawItems.indexOfFirst { it?.id == Items.FISHBOWL_6669 }
        if (bowl < 0 || !inventory.contains(Items.TINY_NET)) {
            player.message("You need a tiny net and a fishbowl with water and seaweed.")
            return
        }

        val fish = when {
            level >= 70 && Random.nextInt(256) < 51 -> Items.FISHBOWL_6672
            level >= 70 && Random.nextInt(256) < 128 -> Items.FISHBOWL_6671
            level < 70 && Random.nextInt(256) < level.interpolate(25, 112, 1, 99) -> Items.FISHBOWL_6671
            else -> Items.FISHBOWL_6670
        }
        inventory[bowl] = Item(fish)
        player.addXp(Skills.FISHING, 1.0)
        Diaries.event(player, "harry:catch-pet-fish")
        player.message("You catch a tiny fish in your net and put it in the fishbowl.")
    }
}
