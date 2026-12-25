package gg.rsmod.plugins.content.skills.cooking

import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.message

/**
 * Filling the pies with more than one ingredient, in the order OSRS asks for (OSRS Wiki "Garden pie", "Wild pie", "Summer pie" and
 * "Pie recipe book"; Void data/skill/cooking/pie.recipes.toml). No experience: that comes from baking (CookingData).
 */
object PieFilling {
    data class Step(val level: Int, val base: Int, val filling: Int, val result: Int, val empty: Int? = null)

    val STEPS: List<Step> =
        listOf(
            Step(20, Items.PIE_SHELL, Items.COOKED_MEAT, Items.UNCOOKED_MEAT_PIE),
            Step(20, Items.PIE_SHELL, Items.COOKED_CHICKEN, Items.UNCOOKED_MEAT_PIE),
            Step(29, Items.PIE_SHELL, Items.COMPOST, Items.PART_MUD_PIE, Items.BUCKET),
            Step(29, Items.PART_MUD_PIE, Items.BUCKET_OF_WATER, Items.PART_MUD_PIE_7166, Items.BUCKET),
            Step(29, Items.PART_MUD_PIE_7166, Items.CLAY, Items.RAW_MUD_PIE),
            Step(34, Items.PIE_SHELL, Items.TOMATO, Items.PART_GARDEN_PIE),
            Step(34, Items.PART_GARDEN_PIE, Items.ONION, Items.PART_GARDEN_PIE_7174),
            Step(34, Items.PART_GARDEN_PIE_7174, Items.CABBAGE, Items.RAW_GARDEN_PIE),
            Step(47, Items.PIE_SHELL, Items.TROUT, Items.PART_FISH_PIE),
            Step(47, Items.PART_FISH_PIE, Items.COD, Items.PART_FISH_PIE_7184),
            Step(47, Items.PART_FISH_PIE_7184, Items.POTATO, Items.RAW_FISH_PIE),
            Step(70, Items.PIE_SHELL, Items.SALMON, Items.PART_ADMIRAL_PIE),
            Step(70, Items.PART_ADMIRAL_PIE, Items.TUNA, Items.PART_ADMIRAL_PIE_7194),
            Step(70, Items.PART_ADMIRAL_PIE_7194, Items.POTATO, Items.RAW_ADMIRAL_PIE),
            Step(85, Items.PIE_SHELL, Items.RAW_BEAR_MEAT, Items.PART_WILD_PIE),
            Step(85, Items.PART_WILD_PIE, Items.RAW_CHOMPY, Items.PART_WILD_PIE_7204),
            Step(85, Items.PART_WILD_PIE_7204, Items.RAW_RABBIT, Items.RAW_WILD_PIE),
            Step(95, Items.PIE_SHELL, Items.STRAWBERRY, Items.PART_SUMMER_PIE),
            Step(95, Items.PART_SUMMER_PIE, Items.WATERMELON, Items.PART_SUMMER_PIE_7214),
            Step(95, Items.PART_SUMMER_PIE_7214, Items.COOKING_APPLE, Items.RAW_SUMMER_PIE),
        )

    fun add(
        player: Player,
        step: Step,
    ): Boolean {
        if (player.skills.getCurrentLevel(Skills.COOKING) < step.level) {
            player.message("You need a Cooking level of ${step.level} to make this.")
            return false
        }
        val inventory = player.inventory
        if (!inventory.contains(step.base) || !inventory.contains(step.filling)) return false
        inventory.remove(step.base)
        inventory.remove(step.filling)
        inventory.add(step.result)
        step.empty?.let { player.giveBack(it) }
        player.filterableMessage("You add the filling to the pie.")
        return true
    }
}
