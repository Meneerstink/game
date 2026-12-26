package gg.rsmod.plugins.content.skills.recipes

import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items

/**
 * AUDIT-2612: gnome cooking, the 13 dishes of the OSRS Wiki "Gnome cooking" recipe tables (26-12-2026). Hudo sold the dough, the moulds and
 * the ingredients, but nothing could be made of them, so the medium Western Provinces diary task ("Make a Chocolate Bomb at the Grand
 * Tree") could not be done by anyone. Dough in a mould, bake, fill, bake again (both on a range: [CookingData]), finish. Gnome spice never
 * runs out. The lines are ADAPTED.
 */
object GnomeCooking {
    private fun mould(raw: Int, mould: Int, name: String) =
        WikiRecipes.Recipe(raw, linkedMapOf(mould to 1, Items.GIANNE_DOUGH to 1), ticks = 1, line = "You put the dough in the $name.")

    private fun fill(result: Int, half: Int, level: Int, xp: Double, spice: Boolean, vararg parts: Pair<Int, Int>) =
        WikiRecipes.Recipe(
            result, linkedMapOf(half to 1, *parts), tool = if (spice) Items.GNOME_SPICE else null, skill = Skills.COOKING, level = level, xp = xp,
            ticks = 1, line = "You add the ingredients.", anyPart = true,
        )

    private fun finish(result: Int, unfinished: Int, xp: Double, vararg parts: Pair<Int, Int>) =
        WikiRecipes.Recipe(
            result, linkedMapOf(unfinished to 1, *parts), tool = if (parts.isEmpty()) Items.GNOME_SPICE else null, skill = Skills.COOKING, xp = xp,
            ticks = 1, line = "You add the finishing touches.", anyPart = true,
        )

    val RECIPES: List<WikiRecipes.Recipe> =
        listOf(
            mould(Items.RAW_CRUNCHIES, Items.CRUNCHY_TRAY, "crunchy tray"),
            mould(Items.RAW_BATTA, Items.BATTA_TIN, "batta tin"),
            mould(Items.RAW_GNOMEBOWL, Items.GNOMEBOWL_MOULD, "gnomebowl mould"),
            // Crunchies.
            fill(Items.HALF_MADE_CRUNCHY_9581, Items.HALF_BAKED_CRUNCHY, 10, 30.0, true, Items.TOADS_LEGS to 2),
            fill(Items.HALF_MADE_CRUNCHY_9579, Items.HALF_BAKED_CRUNCHY, 12, 30.0, true, Items.EQUA_LEAVES to 2),
            fill(Items.HALF_MADE_CRUNCHY_9583, Items.HALF_BAKED_CRUNCHY, 14, 30.0, true, Items.EQUA_LEAVES to 1, Items.KING_WORM to 2),
            fill(Items.HALF_MADE_CRUNCHY, Items.HALF_BAKED_CRUNCHY, 16, 30.0, true, Items.CHOCOLATE_BAR to 2),
            finish(Items.TOAD_CRUNCHIES, Items.UNFINISHED_CRUNCHY_9582, 40.0, Items.EQUA_LEAVES to 1),
            finish(Items.SPICY_CRUNCHIES, Items.UNFINISHED_CRUNCHY_9580, 42.0),
            finish(Items.WORM_CRUNCHIES, Items.UNFINISHED_CRUNCHY_9584, 44.0),
            finish(Items.CHOCCHIP_CRUNCHIES, Items.UNFINISHED_CRUNCHY, 46.0, Items.CHOCOLATE_DUST to 1),
            // Battas (the toad batta is ready when it comes out of the range).
            fill(Items.HALF_MADE_BATTA, Items.HALF_BAKED_BATTA, 25, 40.0, false, Items.EQUA_LEAVES to 4, Items.LIME_CHUNKS to 1,
                Items.ORANGE_CHUNKS to 1, Items.PINEAPPLE_CHUNKS to 1),
            fill(Items.HALF_MADE_BATTA_9482, Items.HALF_BAKED_BATTA, 26, 40.0, true, Items.EQUA_LEAVES to 1, Items.CHEESE to 1, Items.TOADS_LEGS to 1),
            fill(Items.HALF_MADE_BATTA_9480, Items.HALF_BAKED_BATTA, 27, 40.0, true, Items.KING_WORM to 1, Items.CHEESE to 1),
            fill(Items.HALF_MADE_BATTA_9485, Items.HALF_BAKED_BATTA, 28, 40.0, false, Items.TOMATO to 2, Items.CHEESE to 1, Items.DWELLBERRIES to 1,
                Items.ONION to 1, Items.CABBAGE to 1),
            fill(Items.HALF_MADE_BATTA_9483, Items.HALF_BAKED_BATTA, 29, 40.0, false, Items.TOMATO to 1, Items.CHEESE to 1),
            finish(Items.FRUIT_BATTA, Items.UNFINISHED_BATTA_9479, 80.0),
            finish(Items.WORM_BATTA, Items.UNFINISHED_BATTA_9481, 84.0, Items.EQUA_LEAVES to 1),
            finish(Items.VEGETABLE_BATTA, Items.UNFINISHED_BATTA_9486, 86.0, Items.EQUA_LEAVES to 1),
            finish(Items.CHEESETOM_BATTA, Items.UNFINISHED_BATTA_9484, 88.0, Items.EQUA_LEAVES to 1),
            // Gnomebowls (the tangled toad's legs are ready when they come out of the range).
            fill(Items.HALF_MADE_BOWL_9559, Items.HALF_BAKED_BOWL, 30, 50.0, true, Items.KING_WORM to 4, Items.ONION to 2),
            fill(Items.HALF_MADE_BOWL_9561, Items.HALF_BAKED_BOWL, 35, 50.0, true, Items.POTATO to 2, Items.ONION to 2),
            fill(Items.HALF_MADE_BOWL, Items.HALF_BAKED_BOWL, 40, 50.0, true, Items.TOADS_LEGS to 4, Items.CHEESE to 2, Items.DWELLBERRIES to 1,
                Items.EQUA_LEAVES to 2),
            fill(Items.HALF_MADE_BOWL_9563, Items.HALF_BAKED_BOWL, 42, 50.0, false, Items.CHOCOLATE_BAR to 4, Items.EQUA_LEAVES to 1),
            finish(Items.WORM_HOLE, Items.UNFINISHED_BOWL, 90.0, Items.EQUA_LEAVES to 1),
            finish(Items.VEG_BALL, Items.UNFINISHED_BOWL_9562, 95.0, Items.EQUA_LEAVES to 1),
            finish(Items.CHOCOLATE_BOMB, Items.UNFINISHED_BOWL_9564, 110.0, Items.CHOCOLATE_DUST to 1, Items.POT_OF_CREAM to 2),
        )
}
