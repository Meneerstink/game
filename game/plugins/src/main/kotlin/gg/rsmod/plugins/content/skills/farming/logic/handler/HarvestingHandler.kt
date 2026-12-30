package gg.rsmod.plugins.content.skills.farming.logic.handler

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.entity.GroundItem
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.hasEquipped
import gg.rsmod.plugins.api.ext.hit
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.content.skills.farming.data.Patch
import gg.rsmod.plugins.content.skills.farming.data.Seed
import gg.rsmod.plugins.content.skills.farming.logic.PatchState
import mu.KLogging
import kotlin.math.ceil

/**
 * Logic related to harvesting a patch that is fully grown
 */
class HarvestingHandler(
    private val state: PatchState,
    private val patch: Patch,
    private val player: Player,
) {
    private val farmingTimerDelayer = FarmingTimerDelayer(player)

    fun harvest() {
        if (!canHarvest()) {
            return
        }

        player.queue {
            player.filterableMessage(
                "You begin to harvest the ${state.seed!!.seedName.replace("sapling", "tree").replace(" seed", "")}.",
            )
            while (state.livesLeft > 0 && canHarvest()) {
                player.animate(
                    state.seed!!
                        .seedType.harvest.harvestAnimation,
                )
                farmingTimerDelayer.delayIfNeeded(harvestWaitTime)
                wait(harvestWaitTime)
                if (canHarvest()) {
                    // Owner 2026-12-26 "ja 1 tot 9 ook erbij": the giant ent's and the wolpertinger's extra harvest.
                    val extraHarvest = gg.rsmod.plugins.content.skills.summoning.FamiliarPerks.extraHarvest(player, state.seed!!.seedType)
                    val familiarXp = if (extraHarvest >= 100) 2 else 1
                    player.addXp(Skills.FARMING, familiarXp * state.seed!!.harvest.harvestXp * gg.rsmod.plugins.content.diaries.DiaryItems.faladorFarmFactor(player, state.patch))
                    if (state.seed!! == Seed.Limpwurt || state.seed!! == Seed.Belladonna) {
                        val extra = (player.world.random(player.skills.getCurrentLevel(Skills.FARMING) - 1) - 1) / 10
                        // OSRS Wiki "Belladonna": always six, more with the level, eighteen at most at 99. ADAPTED: the Wiki gives no formula.
                        val produced =
                            if (state.seed!! == Seed.Belladonna) 6 + player.world.random(player.skills.getCurrentLevel(Skills.FARMING).coerceAtMost(99)) / 8 else 3 + extra
                        val transaction =
                            player.inventory.add(
                                state.seed!!.produce.id,
                                amount = produced + produced * extraHarvest / 100,
                                assureFullInsertion = false,
                            )
                        for (i in 0 until transaction.getLeftOver()) {
                            player.world.spawn(GroundItem(state.seed!!.produce.id, 1, player.tile, player))
                        }
                        rollFinalHarvest()
                        state.clear()
                    } else {
                        // PROJECT48 S03 / S14 / S43 / S58: the harvest sigils (3x / 2x, to the bank).
                        gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilSkilling.give(player, state.seed!!.produce.id, state.seed!!.produce.amount)
                        if (extraHarvest > player.world.random(99)) giveExtra(state.seed!!.produce.id, state.seed!!.produce.amount)
                        if (rollRemoveLive()) {
                            state.removeLife()
                            if (state.livesLeft == 0 &&
                                !state.seed!!
                                    .seedType.harvest.livesReplenish
                            ) {
                                rollFinalHarvest()
                                state.clear()
                            }
                        }
                    }
                }
            }
            if (state.livesLeft < 1 &&
                state.seed
                    ?.seedType
                    ?.harvest
                    ?.livesReplenish == false
            ) {
                player.filterableMessage("The ${patch.patchName} is now empty.")
            }
        }
    }

    /** The familiar's share: into the inventory, else on the ground. */
    private fun giveExtra(
        item: Int,
        amount: Int,
    ) {
        val left = amount - player.inventory.add(item, amount, assureFullInsertion = false).completed
        if (left > 0) player.world.spawn(GroundItem(item, left, player.tile, player))
    }

    /** OSRS Wiki Tangleroot: a patch without a check-health stage rolls the pet "during the final harvest". */
    private fun rollFinalHarvest() {
        val seed = state.seed ?: return
        if (seed.harvest.healthCheckXp == null) gg.rsmod.plugins.content.skills.summoning.SkillingPets.farming(player, seed)
    }

    private fun canHarvest(): Boolean {
        if (!state.isPlantFullyGrown) {
            return false
        }

        if (player.inventory.freeSlotCount < state.seed!!.produce.amount) {
            player.message("You don't have enough inventory space for that.")
            return false
        }

        // OSRS Wiki "Belladonna": without gloves the plant hits for 2 (poison hitsplat) instead of giving nightshade.
        if (state.seed!! == Seed.Belladonna && player.equipment[EquipmentType.GLOVES.id] == null) {
            player.message("The belladonna stings you! You should wear gloves to pick it.")
            player.hit(damage = 2, type = gg.rsmod.plugins.api.HitType.POISON)
            return false
        }

        val tool =
            state.seed!!
                .seedType.harvest.harvestingTool
        if (tool != null && !player.inventory.contains(tool)) {
            player.message(
                "You need a ${player.world.definitions.get(ItemDef::class.java, tool).name.lowercase()} to do that.",
            )
            return false
        }

        return true
    }

    private fun rollRemoveLive(): Boolean {
        if (state.seed!!
                .seedType.harvest.fixedLives
        ) {
            return true
        }

        val harvest = state.seed!!.harvest
        val baseSlots = saveSlots(harvest.minLiveSaveBaseSlots, harvest.maxLiveSaveBaseSlots, player.skills.getCurrentLevel(Skills.FARMING))
        // OSRS Wiki "Farming" (harvest lives): the item bonuses add up - magic secateurs +10% ("equipped or in the inventory"), and (K03 N410) the Farming cape +5% on
        // herb patches ("Herb patches get a 5% higher base chance to save harvest lives").
        val secateurs = if (player.hasEquipped(EquipmentType.WEAPON, Items.MAGIC_SECATEURS) || player.inventory.contains(Items.MAGIC_SECATEURS)) 0.1 else 0.0
        val farmingCape =
            if (state.seed!!.seedType == gg.rsmod.plugins.content.skills.farming.data.SeedType.Herb &&
                gg.rsmod.plugins.content.skills.SkillcapePerks.worn(player, gg.rsmod.plugins.content.skills.Skillcapes.FARMING)
            ) {
                0.05
            } else {
                0.0
            }
        val slots = ceil(baseSlots * (1.0 + secateurs + farmingCape)).toInt()
        return !player.world.chance(slots, 256)
    }

    companion object : KLogging() {
        private const val harvestWaitTime = 2

        /**
         * Out of 256: the chance that a pick costs no harvest life. OSRS Wiki "Farming" (Variable crop yield, Mod Kieren) and the
         * calculators on the seed pages: a straight line from [low] at level 1 to [high] at level 99 - guam 53 and irit 63 at level 50,
         * Asgarnian hops 44.1% at level 8. Before, a level counted one slot from the seed's own level and every vegetable was the same.
         */
        fun saveSlots(
            low: Int,
            high: Int,
            level: Int,
        ): Int {
            val l = level.coerceIn(1, 99)
            return low * (99 - l) / 98 + high * (l - 1) / 98 + 1
        }
    }
}
