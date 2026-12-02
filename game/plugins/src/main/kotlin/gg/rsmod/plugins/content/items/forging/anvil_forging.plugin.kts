package gg.rsmod.plugins.content.items.forging

import gg.rsmod.plugins.content.quests.finishedQuest
import gg.rsmod.plugins.content.quests.impl.DoricsQuest

/**
 * BOSSES-BARROWS-GWD 27: godsword shards and Corporeal Beast sigils on an anvil (OSRS Wiki, see [AnvilForging]). A specific item-on-
 * anvil handler wins over the smithing/dragon-sq-shield 'any item' handlers (PluginRepository.executeItemOnObject).
 */
val forgingAnvils = arrayOf(Objs.ANVIL, Objs.ANVIL_12692, Objs.ANVIL_2783, Objs.ANVIL_24744)

// BOSSES-BARROWS-GWD 28: holy elixir on a spirit shield (either way round), 85 base Prayer.
on_item_on_item(item1 = Items.HOLY_ELIXIR, item2 = Items.SPIRIT_SHIELD) {
    AnvilForging.bless(player, basePrayer = player.skills.getMaxLevel(Skills.PRAYER))
}

forgingAnvils.forEach { anvil ->
    AnvilForging.INPUTS.forEach { input ->
        on_item_on_obj(obj = anvil, item = input) {
            val recipe = AnvilForging.recipeFor(input) { player.inventory.contains(it) }
            if (recipe == null) {
                player.message("You don't have all the items required to do that.")
                return@on_item_on_obj
            }
            if (anvil == Objs.ANVIL && !player.finishedQuest(DoricsQuest)) {
                player.message("You need to complete <col=0000ff>Doric's Quest</col> before you can use this anvil.")
                return@on_item_on_obj
            }
            val refusal = AnvilForging.refusal(
                recipe,
                smithing = player.skills.getCurrentLevel(Skills.SMITHING),
                prayer = player.skills.getCurrentLevel(Skills.PRAYER),
                hasHammer = player.inventory.contains(Items.HAMMER),
            )
            if (refusal != null) {
                player.message(refusal)
                return@on_item_on_obj
            }
            player.lockingQueue(lockState = gg.rsmod.game.model.LockState.FULL) {
                player.animate(Anims.HAMMER_FIX_SHIELD)
                wait(4)
                AnvilForging.forge(player, recipe)
            }
        }
    }
}
