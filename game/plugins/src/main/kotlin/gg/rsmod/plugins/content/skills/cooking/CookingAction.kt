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

    /**
     * OSRS Wiki "Raw oomlie": level 50, always burns, "even with a cooking cape", and gives no experience; only the wrapped one can be cooked.
     */
    suspend fun burnOomlie(
        task: QueueTask,
        amount: Int,
    ) {
        val player = task.player
        if (player.skills.getCurrentLevel(Skills.COOKING) < OOMLIE_LEVEL) {
            task.messageBox("You need a Cooking level of $OOMLIE_LEVEL to cook an oomlie.")
            return
        }
        val range = player.getInteractingGameObj()
        val fire = player.world.definitions.get(ObjectDef::class.java, range.id).name.contains("Fire")
        var burnt = 0
        while (burnt < amount && player.world.isSpawned(range) && player.inventory.contains(Items.RAW_OOMLIE)) {
            player.animate(if (fire) Anims.COOK_FIRE else Anims.COOK_RANGE)
            player.playSound(Sfx.FRY)
            player.filterableMessage("You cook the Oomlie Meat on the fire...")
            task.wait(2)
            if (!player.inventory.remove(Items.RAW_OOMLIE, assureFullRemoval = true).hasSucceeded()) break
            player.inventory.add(Items.BURNT_OOMLIE)
            burnt++
            task.wait(2)
        }
        player.animate(Anims.RESET)
        if (burnt > 0) {
            task.itemMessageBox(
                "The meat is far too delicate to cook like this. Perhaps you should wrap it up to protect it from the heat.",
                Items.BURNT_OOMLIE,
            )
        }
    }

    const val OOMLIE_LEVEL = 50

    /**
     * Lumbridge Castle range (Cook's Assistant): what it adds to the low and the high end of the curve, for the foods on the OSRS Wiki page
     * "Cooking range (Lumbridge Castle)" (31-12-2026, the burn chart of each food). Everything else cooks there as on any range.
     */
    private val LUMBRIDGE_RANGE: Map<CookingData, Pair<Int, Int>> =
        listOf(
            CookingData.BREAD, CookingData.BEEF, CookingData.BEAR, CookingData.RAT, CookingData.BOAR_MEAT, CookingData.CHICKEN, CookingData.SHRIMPS,
            CookingData.ANCHOVIES, CookingData.CRAYFISH, CookingData.SARDINE, CookingData.HERRING, CookingData.MACKEREL, CookingData.THIN_SNAIL,
            CookingData.TROUT, CookingData.GIANT_CARP, CookingData.LEAN_SNAIL, CookingData.PIKE, CookingData.MEAT_PIE, CookingData.FAT_SNAIL, CookingData.STEW,
        ).associateWith { 10 to 20 } +
            mapOf(CookingData.REDBERRY_PIE to (10 to 10), CookingData.SALMON to (10 to 10), CookingData.COD to (5 to 10))

    /**
     * The two clay ovens of the Hosidius Kitchen (OSRS Wiki): "a flat increase to the low and high values (+12 for the easy diary and +25 for the
     * elite diary)". The Kourend & Kebos diary does not exist here, so they are open to everybody and give the 5%.
     */
    const val HOSIDIUS_OVEN = 68817
    const val HOSIDIUS_BONUS = 12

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
        val (low, high) =
            when (objectId) {
                gg.rsmod.plugins.api.cfg.Objs.COOKING_RANGE -> LUMBRIDGE_RANGE[data] ?: (0 to 0)
                HOSIDIUS_OVEN -> HOSIDIUS_BONUS to HOSIDIUS_BONUS
                else -> 0 to 0
            }
        if (cookingGauntlets && data.gauntletLowChance != null && data.gauntletHighChance != null) {
            return data.gauntletLowChance + low to data.gauntletHighChance + high
        }
        if (usingFire) return data.lowChance to data.highChance
        return (data.rangeLowChance ?: data.lowChance) + low to (data.rangeHighChance ?: data.highChance) + high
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
