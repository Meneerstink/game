package gg.rsmod.plugins.content.skills.farming.logic.handler

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.skills.farming.data.Patch
import gg.rsmod.plugins.content.skills.farming.data.Seed
import gg.rsmod.plugins.content.skills.farming.data.SeedType
import gg.rsmod.plugins.content.skills.farming.logic.PatchState

/**
 * Logic related to planting a seed in an empty patch
 */
class PlantingHandler(
    private val state: PatchState,
    private val patch: Patch,
    private val player: Player,
) {
    private val farmingTimerDelayer = FarmingTimerDelayer(player)

    fun plant(seed: Seed) {
        player.lockingQueue {
            if (!canPlant(seed)) {
                return@lockingQueue
            }

            // Amulet of bounty: 25% chance that an allotment takes one seed (canPlant still asked for all of them).
            val seeds = if (seed.seedType == SeedType.Allotment && gg.rsmod.plugins.content.items.jewellery.SilverJewellery.savesSeeds(player)) 1 else seed.amountToPlant()
            if (player.inventory.remove(seed.seedId, amount = seeds, assureFullRemoval = true).hasSucceeded()) {
                seed.seedType.plant.plantingTool.replacementId
                    ?.let(player.inventory::add)
                player.animate(seed.seedType.plant.plantingTool.animation)
                player.playSound(seed.seedType.plant.plantingTool.plantingSound)
                farmingTimerDelayer.delayIfNeeded(plantingWaitTime)
                wait(plantingWaitTime)
                player.addXp(Skills.FARMING, seed.plant.plantXp * gg.rsmod.plugins.content.diaries.DiaryItems.faladorFarmFactor(player, state.patch))
                player.filterableMessage(
                    seed.seedType.plant.plantingTool
                        .plantedMessage(seed, patch),
                )
                state.plantSeed(seed)
                gg.rsmod.plugins.content.diaries.Diaries.event(player, "plant:${seed.seedName}") // DIARIES-OSRS (Kandarin easy jute)
            }
        }
    }

    private fun canPlant(seed: Seed): Boolean {
        if (seed.seedType !in patch.seedTypes) {
            player.message("You can't plant a ${seed.seedName} in this patch.")
            return false
        }

        if (player.skills.getCurrentLevel(Skills.FARMING) < seed.plant.level) {
            player.message("You must be a Level ${seed.plant.level} Farmer to plant those.")
            return false
        }

        if (seed == Seed.SpiritTree) {
            val planted = Patch.values().count { SeedType.SpiritTree in it.seedTypes && player.farmingManager().getPatchManager(it).state.seed == seed }
            val next = SPIRIT_TREE_LEVELS.getOrNull(planted) ?: 1
            if (player.skills.getCurrentLevel(Skills.FARMING) < next) {
                player.message("You need a Farming level of at least $next to grow another spirit tree at the same time.")
                return false
            }
        }

        if (state.isWeedy) {
            player.message("This patch needs weeding first.")
            return false
        }

        if (!state.isEmpty) {
            player.message("You can only plant ${seed.seedName} in an empty patch.")
            return false
        }

        if (!player.inventory.contains(seed.seedType.plant.plantingTool.id)) {
            player.message(seed.seedType.plant.plantingTool.messageWhenMissing)
            return false
        }

        if (player.inventory.getItemCount(seed.seedId) < seed.amountToPlant()) {
            player.message(
                "You need ${seed.amountToPlant()} ${seed.seedName.pluralSuffix(seed.amountToPlant())} to grow those.",
            )
            return false
        }

        return true
    }

    companion object {
        private const val plantingWaitTime = 3

        /** OSRS Wiki "Spirit seed": "one planted at 83, two at 88, three at 93, and four at 96"; no limit from 99. */
        val SPIRIT_TREE_LEVELS = listOf(83, 88, 93, 96, 99)
    }
}
