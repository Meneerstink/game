package gg.rsmod.plugins.content.skills.smithing

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.RING_OF_FORGING_CHARGES
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.skills.mining.MiningBags
import gg.rsmod.plugins.content.skills.smithing.data.SmeltingData
import kotlin.math.min

/**
 * @author Triston Plummer ("Dread")
 *
 * Handles the action of smelting bars at a furnace.
 */
class SmeltingAction(
    private val defs: DefinitionSet,
) {
    /**
     * A map of bar ids to their item names
     */
    private val barNames =
        SmeltingData.values.associate {
            it.product to
                defs.getNullable(ItemDef::class.java, it.product)?.name?.lowercase().orEmpty()
        }

    /**
     * A map of ore ids to their item names
     */
    private val oreNames =
        SmeltingData.values
            .map {
                Pair(
                    it.primaryOre,
                    it.secondaryOre,
                )
            }.flatMap { it.toList() }
            .distinct()
            .associateWith {
                defs.getNullable(ItemDef::class.java, it)?.name?.lowercase().orEmpty()
            }

    /**
     * Handles the smelting of a bar
     *
     * @param task      The queued action task
     * @param bar       The bar definition
     * @param amount    The amount the player is trying to smelt
     */
    suspend fun smelt(
        task: QueueTask,
        bar: SmeltingData,
        amount: Int,
    ) {
        val player = task.player
        val level = player.skills.getCurrentLevel(Skills.SMITHING)

        if (!canSmelt(task, bar, level)) return

        val inventory = player.inventory
        val wearingRing = hasForgingRing(player)
        val maxRingCharges = 140
        var ringCharges = player.attr[RING_OF_FORGING_CHARGES] ?: maxRingCharges

        val primaryCount = inventory.getItemCount(bar.primaryOre)
        val secondaryCount = secondaries(player, bar)

        val barCount =
            if (bar.secondaryCount >
                0
            ) {
                min(primaryCount, secondaryCount / bar.secondaryCount)
            } else {
                primaryCount
            }
        val maxCount = min(amount, barCount)

        repeat(maxCount) {
            player.animate(Anims.SMELT_FURNACE)
            player.playSound(SMELT_SOUND)
            task.wait(ANIMATION_CYCLE)

            if (!canSmelt(task, bar, level)) {
                player.animate(Anims.RESET)
                return
            }

            val removePrimary = inventory.remove(item = bar.primaryOre)
            // Coal of the inventory first, then of a coal bag (OSRS Wiki "Coal bag").
            val removeSecondary =
                if (bar.secondaryOre == Items.COAL) {
                    MiningBags.takeCoal(player, bar.secondaryCount)
                } else {
                    inventory.remove(item = bar.secondaryOre, amount = bar.secondaryCount, assureFullRemoval = true).hasSucceeded()
                }

            val removedFromInventory = removePrimary.hasSucceeded() && removeSecondary

            var ironBarSuccess =
                if (wearingRing && bar.product == Items.IRON_BAR) {
                    true
                } else {
                    bar.product != Items.IRON_BAR || rollIronBar(player.skills.getCurrentLevel(Skills.SMITHING), player)
                }

            if (wearingRing && bar.product == Items.IRON_BAR) {
                ringCharges--

                if (ringCharges <= 0) {
                    player.equipment.remove(Items.RING_OF_FORGING)
                    player.filterableMessage("Your Ring of Forging has crumbled to dust.")
                    ringCharges = maxRingCharges
                }

                player.attr[RING_OF_FORGING_CHARGES] = ringCharges
            }

            if (removedFromInventory && ironBarSuccess) {
                inventory.add(bar.product)
                // OSRS Wiki "Smithing cape": "When worn, acts as a pair of goldsmith gauntlets" - "Goldsmith gauntlets": gold bars give
                // 56.2 experience instead of 22.5; the cape and the plain max cape carry the same effect.
                val goldsmith =
                    bar == SmeltingData.GOLD &&
                        (
                            player.hasEquipped(EquipmentType.GLOVES, Items.GOLDSMITH_GAUNTLETS) ||
                                gg.rsmod.plugins.content.skills.SkillcapePerks.worn(player, gg.rsmod.plugins.content.skills.Skillcapes.SMITHING)
                        )
                player.addXp(Skills.SMITHING, if (goldsmith) 56.2 else bar.experience, checkBrawlingGloves = true)
            }

            task.wait(WAIT_CYCLE)
        }
    }

    private fun hasForgingRing(player: Player): Boolean {
        return player.hasEquipped(EquipmentType.RING, Items.RING_OF_FORGING)
    }

    /**
     * Checks if a bar can be smelted
     *
     * @param task  The queued task
     * @param bar   The bar to smelt
     */
    private fun secondaries(player: Player, bar: SmeltingData): Int =
        if (bar.secondaryOre == Items.COAL) MiningBags.coalAvailable(player) else player.inventory.getItemCount(bar.secondaryOre)

    private suspend fun canSmelt(
        task: QueueTask,
        bar: SmeltingData,
        level: Int,
    ): Boolean {
        val player = task.player
        val inventory = player.inventory

        if (!inventory.contains(bar.primaryOre) || secondaries(player, bar) < bar.secondaryCount) {
            val message =
                when (bar.secondaryCount) {
                    0 -> "You don't have any ${oreNames[bar.primaryOre]} to smelt."
                    else -> "You need one ${oreNames[bar.primaryOre]} and ${bar.secondaryCount.toLiteral()} ${oreNames[bar.secondaryOre]} to make ${barNames[bar.product]?.prefixAn()}."
                }

            task.messageBox(message)
            return false
        }

        if (task.player.skills.getCurrentLevel(Skills.SMITHING) < bar.levelRequired) {
            task.messageBox(
                "You need a ${Skills.getSkillName(
                    player.world,
                    Skills.SMITHING,
                )} level of at least ${bar.levelRequired} to smelt ${oreNames[bar.primaryOre]}.",
            )
            return false
        }

        return true
    }

    private fun rollIronBar(
        level: Int,
        player: Player,
    ) = level.coerceAtMost(45).interpolate(50, 80, 15, 45, 100).also {
        if (!it) {
            player.filterableMessage("The ore is too impure and you fail to refine it.")
        }
    }

    companion object {
        /**
         * The sound played when smelting a bar
         */
        const val SMELT_SOUND = 2725

        /**
         * The number of ticks between starting the animation, and locking the player to the action
         */
        const val ANIMATION_CYCLE = 2

        /**
         * The number of ticks before automatically continuing the produce the next bar
         */
        const val WAIT_CYCLE = 3
    }
}
