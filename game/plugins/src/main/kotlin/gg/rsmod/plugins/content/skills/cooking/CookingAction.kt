package gg.rsmod.plugins.content.skills.cooking

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Anims
import gg.rsmod.plugins.api.cfg.Sfx
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.util.Misc

object CookingAction {
    const val SINEW_XP = 3.0

    suspend fun cook(
        task: QueueTask,
        data: CookingData,
        amount: Int,
        cookSecondary: Boolean = false,
    ) {
        val player = task.player
        val inventory = player.inventory
        // AUDIT-2612, OSRS Wiki "Sinew": drying meat gives 3 experience (it gave the 30 of cooking it) and there is nothing to burn.
        val dried = cookSecondary && data.secondaryCooked == Items.SINEW
        val itemToCook = if (cookSecondary && data.secondaryCooked != null) data.secondaryCooked else data.cooked
        val usingFire =
            player.world.definitions
                .get(
                    ObjectDef::class.java,
                    player.getInteractingGameObj().id,
                ).name
                .contains("Fire")
        if (data.rangeOnly && usingFire) {
            player.message("You can't cook this on a fire; you need a range or oven.")
            return
        }
        if (data.fireOnly && !usingFire) {
            player.message("You need to roast this over a fire.")
            return
        }
        val (low, high) = burnCurve(data, usingFire, player.getInteractingGameObj().id, player.hasEquipped(EquipmentType.GLOVES, Items.COOKING_GAUNTLETS))
        val maxCount = minOf(amount, inventory.getItemCount(data.raw))
        task.wait(if (amount > 1) 2 else 1)
        repeat(maxCount) {
            if (!canCook(task, data)) {
                player.animate(Anims.RESET)
                return
            }

            player.animate(if (usingFire) Anims.COOK_FIRE else Anims.COOK_RANGE)
            player.playSound(Sfx.FRY)
            task.wait(1)
            val removeResult = inventory.remove(data.raw, assureFullRemoval = true)
            if (removeResult.hasFailed()) return

            // OSRS Wiki "Cooking cape": "When worn, food will never be burned while cooking" (the max cape carries it too).
            val success =
                dried ||
                gg.rsmod.plugins.content.skills.SkillcapePerks.worn(player, gg.rsmod.plugins.content.skills.Skillcapes.COOKING) ||
                    interpolate(low, high, player.skills.getCurrentLevel(Skills.COOKING)) > RANDOM.nextInt(256)

            if (success) {
                inventory.add(itemToCook)
                player.addXp(Skills.COOKING, if (dried) SINEW_XP else data.experience, checkBrawlingGloves = true)
            } else {
                inventory.add(data.burnt)
            }
            if (data.leftover != null) {
                player.giveBack(data.leftover)
            }
            task.wait(2)
        }
    }

    /** Lumbridge Castle range (Cook's Assistant): +10 on both ends of the curve for foods below level 30 (OSRS Wiki burn charts). */
    const val LUMBRIDGE_RANGE_BONUS = 10

    /**
     * Burn curve per surface, taken over from friendscape CookingEvents.burnCurve: gauntlets of cooking use their own curve
     * where OSRS has one, a fire uses the base curve, a range its own curve when the food has one.
     */
    fun burnCurve(
        data: CookingData,
        usingFire: Boolean,
        objectId: Int,
        cookingGauntlets: Boolean,
    ): Pair<Int, Int> {
        val bonus = if (!usingFire && objectId == gg.rsmod.plugins.api.cfg.Objs.COOKING_RANGE && data.levelRequirement < 30) LUMBRIDGE_RANGE_BONUS else 0
        if (cookingGauntlets && data.gauntletLowChance != null && data.gauntletHighChance != null) {
            return data.gauntletLowChance + bonus to data.gauntletHighChance + bonus
        }
        if (usingFire) return data.lowChance to data.highChance
        return (data.rangeLowChance ?: data.lowChance) + bonus to (data.rangeHighChance ?: data.highChance) + bonus
    }

    private fun canCook(
        task: QueueTask,
        data: CookingData,
    ): Boolean {
        val player = task.player
        val inventory = player.inventory

        if (!player.world.isSpawned(player.getInteractingGameObj())) {
            return false
        }

        if (!inventory.contains(data.raw)) {
            return false
        }

        if (player.skills.getCurrentLevel(Skills.COOKING) < data.levelRequirement) {
            player.queue {
                val name =
                    player.world.definitions
                        .get(ItemDef::class.java, data.cooked)
                        .name
                        .lowercase()
                messageBox(
                    "You need a Cooking level of ${data.levelRequirement} to cook ${Misc.formatForVowel(name)} $name.",
                )
            }
            return false
        }

        return true
    }
}
