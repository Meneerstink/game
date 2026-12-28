package gg.rsmod.plugins.content.skills.recipes

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.filterableMessage
import gg.rsmod.plugins.api.ext.grantOrRefund
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.content.skills.cooking.giveBack

/**
 * AUDIT-2612: recipes of the OSRS Wiki (its recipe tables, 26-12-2026) of which every item was here but using them on each other did
 * nothing. Levels, experience, amounts and ticks are the wiki's. The lines without a wiki source are ADAPTED.
 */
object WikiRecipes {
    /**
     * [parts] make [amount] of [result]; [tool] stays, [back] is given back (emptied containers). [partial]: a smaller last set is
     * allowed, with its share of the experience. [cost] is what the house counts as the price of the parts (water is free).
     */
    data class Recipe(
        val result: Int,
        val parts: Map<Int, Int>,
        val amount: Int = 1,
        val tool: Int? = null,
        val back: List<Int> = emptyList(),
        val skill: Int = -1,
        val level: Int = 1,
        val xp: Double = 0.0,
        val ticks: Int = 2,
        val partial: Boolean = false,
        val line: String,
        val cost: Map<Int, Int> = parts,
        /** False where the tool on the first part already does something else (the pestle grinds guam). */
        val toolOnPart: Boolean = true,
        /** Every part can be used on the first one, not only the second (the half baked gnome dishes). */
        val anyPart: Boolean = false,
        /** A second skill that is asked too, without experience: skill to level. */
        val also: Pair<Int, Int>? = null,
    ) {
        /** The two items a player uses on each other; the tool on the first part works as well. */
        val pairs: List<Pair<Int, Int>>
            get() {
                val ids = parts.keys.toList()
                val others = if (anyPart) ids.drop(1) else ids.drop(1).take(1)
                return others.map { ids[0] to it } + listOfNotNull(tool?.takeIf { toolOnPart }?.let { it to ids[0] })
            }
    }

    private val WATER =
        mapOf(Items.BUCKET_OF_WATER to Items.BUCKET, Items.JUG_OF_WATER to Items.JUG, Items.BOWL_OF_WATER to Items.BOWL, Items.VIAL_OF_WATER to Items.VIAL)

    /** The plain capes by colour: red 1007, black 1019, blue 1021, yellow 1023, green 1027, purple 1029, orange 1031, pink 6959. */
    private val CAPES = intArrayOf(1007, 1019, 1021, 1023, 1027, 1029, 1031, 6959)
    private val CAPE_DYES =
        mapOf(
            Items.RED_DYE to 1007, Items.BLUE_DYE to 1021, Items.YELLOW_DYE to 1023, Items.GREEN_DYE to 1027,
            Items.PURPLE_DYE to 1029, Items.ORANGE_DYE to 1031, Items.PINK_DYE to 6959,
        )

    val ALL: List<Recipe> =
        buildList {
            // Crafting supplies and dyes.
            for ((water, empty) in WATER) {
                add(Recipe(Items.SOFT_CLAY, linkedMapOf(Items.CLAY to 1, water to 1), back = listOf(empty), cost = mapOf(Items.CLAY to 1),
                    line = "You now have some soft, workable clay."))
            }
            add(Recipe(Items.PURPLE_DYE, linkedMapOf(Items.BLUE_DYE to 1, Items.RED_DYE to 1), line = "You mix the two dyes and make a purple dye."))
            add(Recipe(Items.GREEN_DYE, linkedMapOf(Items.BLUE_DYE to 1, Items.YELLOW_DYE to 1), line = "You mix the two dyes and make a green dye."))
            for ((dye, dyed) in CAPE_DYES) {
                for (cape in CAPES) {
                    if (cape != dyed) add(Recipe(dyed, linkedMapOf(cape to 1, dye to 1), skill = Skills.CRAFTING, xp = 2.5, line = "You dye the cape."))
                }
            }
            for ((product, parts, level) in listOf(
                Triple(Items.SPLITBARK_GAUNTLETS, 1, 60), Triple(Items.SPLITBARK_BOOTS, 1, 60), Triple(Items.SPLITBARK_HELM, 2, 61),
                Triple(Items.SPLITBARK_LEGS, 3, 62), Triple(Items.SPLITBARK_BODY, 4, 62),
            )) {
                add(Recipe(product, linkedMapOf(Items.BARK to parts, Items.FINE_CLOTH to parts, Items.THREAD to 1), tool = Items.NEEDLE,
                    skill = Skills.CRAFTING, level = level, xp = 62.0 * parts, ticks = 3, line = "You sew the bark and the fine cloth together."))
            }
            add(Recipe(Items.STRUNG_RABBIT_FOOT, linkedMapOf(Items.RABBIT_FOOT to 1, Items.BALL_OF_WOOL to 1), skill = Skills.CRAFTING, level = 37, xp = 4.0,
                line = "You thread the wool through the rabbit foot."))
            add(Recipe(Items.LIGHT_ORB, linkedMapOf(Items.EMPTY_LIGHT_ORB to 1, Items.CAVE_GOBLIN_WIRE to 1), skill = Skills.CRAFTING, level = 87, xp = 104.0,
                line = "You put the wire in the light orb."))
            add(Recipe(Items.CLEANING_CLOTH, linkedMapOf(Items.SILK to 1, Items.KARAMJAN_RUM to 1), line = "You soak the silk in the rum and make a cleaning cloth."))
            add(Recipe(Items.RAKE, linkedMapOf(Items.RAKE_HEAD to 1, Items.RAKE_HANDLE to 1), line = "You put the rake together."))

            // Fletching: brutal arrows (the only arrows that hurt a zogre) and the bow for them.
            for ((nails, brutal, stats) in listOf(
                Triple(Items.BRONZE_NAILS, Items.BRONZE_BRUTAL, 7 to 8.4), Triple(Items.IRON_NAILS, Items.IRON_BRUTAL, 18 to 15.6),
                Triple(Items.STEEL_NAILS, Items.STEEL_BRUTAL, 33 to 30.6), Triple(Items.BLACK_NAILS, Items.BLACK_BRUTAL, 38 to 39.0),
                Triple(Items.MITHRIL_NAILS, Items.MITHRIL_BRUTAL, 49 to 45.0), Triple(Items.ADAMANTITE_NAILS, Items.ADAMANT_BRUTAL, 62 to 61.2),
                Triple(Items.RUNE_NAILS, Items.RUNE_BRUTAL, 77 to 75.0),
            )) {
                add(Recipe(brutal, linkedMapOf(Items.FLIGHTED_OGRE_ARROW to 6, nails to 6), amount = 6, tool = Items.HAMMER, skill = Skills.FLETCHING,
                    level = stats.first, xp = stats.second, partial = true, line = "You hammer the nails onto the ogre arrows."))
            }
            add(Recipe(Items.COMP_OGRE_BOW, linkedMapOf(Items.UNSTRUNG_COMP_BOW to 1, Items.BOW_STRING to 1), skill = Skills.FLETCHING, level = 30, xp = 45.0,
                line = "You add a string to the bow."))
            add(Recipe(Items.MITH_GRAPPLE, linkedMapOf(Items.MITH_GRAPPLE_TIP to 1, Items.MITHRIL_BOLTS to 1), skill = Skills.FLETCHING, level = 59, xp = 11.0,
                line = "You put the grapple tip on the bolt."))
            add(Recipe(Items.MITH_GRAPPLE_9419, linkedMapOf(Items.MITH_GRAPPLE to 1, Items.ROPE to 1), skill = Skills.FLETCHING, level = 59,
                line = "You tie the rope to the grapple."))

            // Herblore: the ammunition of the salamanders, and the oil for the lava eel rod.
            for ((herb, tar, stats) in listOf(
                Triple(Items.CLEAN_GUAM, Items.GUAM_TAR, 19 to 30.0), Triple(Items.CLEAN_MARRENTILL, Items.MARRENTILL_TAR, 31 to 42.5),
                Triple(Items.CLEAN_TARROMIN, Items.TARROMIN_TAR, 39 to 55.0), Triple(Items.CLEAN_HARRALANDER, Items.HARRALANDER_TAR, 44 to 72.5),
            )) {
                add(Recipe(tar, linkedMapOf(herb to 1, Items.SWAMP_TAR to 15), amount = 15, tool = Items.PESTLE_AND_MORTAR, skill = Skills.HERBLORE,
                    level = stats.first, xp = stats.second, ticks = 3, line = "You add the herb to the swamp tar.", toolOnPart = false))
            }
            for (snail in intArrayOf(Items.THIN_SNAIL, Items.LEAN_SNAIL, Items.FAT_SNAIL)) {
                add(Recipe(Items.BLAMISH_SNAIL_SLIME, linkedMapOf(snail to 1, Items.SAMPLE_BOTTLE to 1), tool = Items.PESTLE_AND_MORTAR,
                    line = "You grind the snail and catch its slime in the bottle."))
            }
            add(Recipe(Items.BLAMISH_OIL, linkedMapOf(Items.BLAMISH_SNAIL_SLIME to 1, Items.HARRALANDER_POTION_UNF to 1), skill = Skills.HERBLORE, level = 25,
                xp = 80.0, line = "You mix the slime into the potion."))
            add(Recipe(Items.OILY_FISHING_ROD, linkedMapOf(Items.FISHING_ROD to 1, Items.BLAMISH_OIL to 1), line = "You rub the oil into the fishing rod."))

            // Cooking.
            for (meat in intArrayOf(Items.COOKED_MEAT, Items.COOKED_CHICKEN)) {
                add(Recipe(Items.INCOMPLETE_STEW_1999, linkedMapOf(meat to 1, Items.BOWL_OF_WATER to 1), skill = Skills.COOKING, level = 25,
                    line = "You cut up the meat and put it into the bowl."))
            }
            add(Recipe(Items.UNCOOKED_STEW, linkedMapOf(Items.INCOMPLETE_STEW_1999 to 1, Items.POTATO to 1), skill = Skills.COOKING, level = 25,
                line = "You cut up the potato and put it into the stew."))
            add(Recipe(Items.CHOPPED_TUNA, linkedMapOf(Items.TUNA to 1, Items.BOWL to 1), tool = Items.KNIFE, line = "You chop the tuna into the bowl."))
            add(Recipe(Items.MINCED_MEAT, linkedMapOf(Items.COOKED_MEAT to 1, Items.BOWL to 1), tool = Items.KNIFE, line = "You chop the meat into the bowl."))
            add(Recipe(Items.CHILLI_CON_CARNE, linkedMapOf(Items.SPICY_SAUCE to 1, Items.MINCED_MEAT to 1), back = listOf(Items.BOWL), skill = Skills.COOKING, level = 11,
                line = "You mix the meat into the spicy sauce."))
            add(Recipe(Items.TUNA_AND_CORN, linkedMapOf(Items.SWEETCORN_7088 to 1, Items.CHOPPED_TUNA to 1), back = listOf(Items.BOWL), skill = Skills.COOKING, level = 67,
                line = "You mix the tuna and the sweetcorn."))
            add(Recipe(Items.TUNA_AND_CORN, linkedMapOf(Items.COOKED_SWEETCORN to 1, Items.CHOPPED_TUNA to 1), skill = Skills.COOKING, level = 67,
                line = "You mix the tuna and the sweetcorn."))
            for ((fruit, juice, count) in listOf(
                Triple(Items.WINTER_SQIRK, Items.WINTER_SQIRKJUICE, 5), Triple(Items.SPRING_SQIRK, Items.SPRING_SQIRKJUICE, 4),
                Triple(Items.AUTUMN_SQIRK, Items.AUTUMN_SQIRKJUICE, 3), Triple(Items.SUMMER_SQIRK, Items.SUMMER_SQIRKJUICE, 2),
            )) {
                add(Recipe(juice, linkedMapOf(fruit to count, Items.BEER_GLASS to 1), tool = Items.PESTLE_AND_MORTAR, skill = Skills.COOKING, xp = 5.0,
                    line = "You squeeze the sq'irks into the empty glass."))
            }
            // SKILLS-2812: one part and a tool; the OSRS Wiki recipe tables of 28-12-2026.
            for ((raw, skewered, level) in listOf(
                Triple(Items.RAW_BIRD_MEAT, Items.SKEWERED_BIRD_MEAT, 11), Triple(Items.RAW_RABBIT, Items.SKEWERED_RABBIT, 16),
                Triple(Items.RAW_BEAST_MEAT, Items.SKEWERED_BEAST, 21), Triple(Items.RAW_CHOMPY, Items.SKEWERED_CHOMPY, 30),
            )) {
                add(Recipe(skewered, linkedMapOf(raw to 1, Items.IRON_SPIT to 1), skill = Skills.COOKING, level = level, also = Skills.FIREMAKING to 20,
                    ticks = 1, line = "You put the meat on the spit."))
            }
            add(Recipe(Items.KEBBIT_BOLTS, linkedMapOf(Items.KEBBIT_SPIKE to 1), amount = 12, tool = Items.CHISEL, skill = Skills.FLETCHING, level = 32,
                xp = 5.8, ticks = 3, line = "You carve the kebbit spike into bolts."))
            add(Recipe(Items.LONG_KEBBIT_BOLTS, linkedMapOf(Items.LONG_KEBBIT_SPIKE to 1), amount = 12, tool = Items.CHISEL, skill = Skills.FLETCHING, level = 42,
                xp = 7.9, line = "You carve the kebbit spike into bolts."))
            addAll(GnomeCooking.RECIPES)
        }

    private fun key(a: Int, b: Int) = minOf(a, b) to maxOf(a, b)

    /** Every pair of items with what it can become; a few pairs give a choice (bark and fine cloth). */
    val BY_PAIR: Map<Pair<Int, Int>, List<Recipe>> =
        LinkedHashMap<Pair<Int, Int>, MutableList<Recipe>>().also { map ->
            ALL.forEach { recipe -> recipe.pairs.forEach { (a, b) -> map.getOrPut(key(a, b)) { mutableListOf() }.add(recipe) } }
        }

    /** How many sets of [recipe] the player can make now. */
    fun sets(player: Player, recipe: Recipe): Int =
        recipe.parts.minOf { (id, n) ->
            val held = player.inventory.getItemCount(id)
            if (recipe.partial) (held + n - 1) / n else held / n
        }

    /** What still misses, as a line for the player; null = it can be made. */
    fun refusal(player: Player, recipe: Recipe, name: (Int) -> String): String? {
        if (recipe.skill >= 0 && player.skills.getCurrentLevel(recipe.skill) < recipe.level) {
            return "You need a ${Skills.getSkillName(player.world, recipe.skill)} level of ${recipe.level} to make this."
        }
        recipe.also?.let { (skill, level) ->
            if (player.skills.getCurrentLevel(skill) < level) return "You need a ${Skills.getSkillName(player.world, skill)} level of $level to make this."
        }
        recipe.tool?.let { if (!player.inventory.contains(it)) return "You need a ${name(it).lowercase()} to do that." }
        recipe.parts.forEach { (id, n) ->
            val held = player.inventory.getItemCount(id)
            if (held < (if (recipe.partial) 1 else n)) return if (n == 1) "You need some ${name(id).lowercase()} to do that." else "You need $n ${name(id).lowercase()} to do that."
        }
        return null
    }

    /** One set; false (and nothing changed) when it cannot be made. */
    fun makeOne(player: Player, recipe: Recipe, name: (Int) -> String): Boolean {
        refusal(player, recipe, name)?.let {
            player.message(it)
            return false
        }
        val full = recipe.parts.values.first()
        val share = if (recipe.partial) recipe.parts.keys.minOf { player.inventory.getItemCount(it) }.coerceAtMost(full) else full
        val used = recipe.parts.map { (id, n) -> Item(id, if (recipe.partial) share else n) }
        used.forEach { player.inventory.remove(it.id, it.amount) }
        val made = if (recipe.partial) share else recipe.amount
        if (!player.grantOrRefund(Item(recipe.result, made), used)) return false
        recipe.back.forEach { player.giveBack(it) }
        if (recipe.xp > 0.0) player.addXp(recipe.skill, recipe.xp * made / recipe.amount)
        player.filterableMessage(recipe.line)
        return true
    }

    suspend fun make(task: QueueTask, recipe: Recipe, count: Int, name: (Int) -> String) {
        repeat(count) { round ->
            if (round > 0 && sets(task.player, recipe) == 0) return
            if (!makeOne(task.player, recipe, name)) return
            task.wait(recipe.ticks)
        }
    }
}
