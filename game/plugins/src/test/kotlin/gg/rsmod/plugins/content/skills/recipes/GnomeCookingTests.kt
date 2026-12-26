package gg.rsmod.plugins.content.skills.recipes

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.skills.cooking.CookingData
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** AUDIT-2612: every gnome dish can be made from what Hudo sells, with the experience of the OSRS Wiki "Gnome cooking" table. */
class GnomeCookingTests {
    /** Dish to the experience of its second and later steps (the wiki column "Experience" + the 30 of the first bake). */
    private val dishes =
        mapOf(
            Items.TOAD_CRUNCHIES to 100.0, Items.SPICY_CRUNCHIES to 102.0, Items.WORM_CRUNCHIES to 104.0, Items.CHOCCHIP_CRUNCHIES to 106.0,
            Items.FRUIT_BATTA to 150.0, Items.TOAD_BATTA to 152.0, Items.WORM_BATTA to 154.0, Items.VEGETABLE_BATTA to 156.0, Items.CHEESETOM_BATTA to 158.0,
            Items.WORM_HOLE to 170.0, Items.VEG_BALL to 175.0, Items.TANGLED_TOADS_LEGS to 185.0, Items.CHOCOLATE_BOMB to 190.0,
        )

    /** The experience of making [item] from dough and a mould, or null when a step is missing. */
    private fun total(item: Int): Double? {
        if (item == Items.CRUNCHY_TRAY || item == Items.BATTA_TIN || item == Items.GNOMEBOWL_MOULD) return 0.0
        CookingData.values.singleOrNull { it.name.startsWith("GNOME_") && it.cooked == item }?.let { bake -> return total(bake.raw)?.plus(bake.experience) }
        val recipe = GnomeCooking.RECIPES.singleOrNull { it.result == item } ?: return null
        return total(recipe.parts.keys.first())?.plus(recipe.xp)
    }

    @Test
    fun `all 13 dishes go from dough to plate with the wiki experience`() {
        for ((dish, xp) in dishes) assertEquals(xp, total(dish), "dish $dish")
    }

    @Test
    fun `the mould comes back once and every baking step needs a range`() {
        val bakes = CookingData.values.filter { it.name.startsWith("GNOME_") }
        assertEquals(16, bakes.size)
        assertTrue(bakes.all { it.rangeOnly })
        assertEquals(setOf(Items.CRUNCHY_TRAY, Items.BATTA_TIN, Items.GNOMEBOWL_MOULD), bakes.mapNotNull { it.leftover }.toSet())
        assertEquals(bakes.size, bakes.map { it.raw }.distinct().size)
    }

    @Test
    fun `every ingredient can be used on the half baked dough`() {
        val bomb = GnomeCooking.RECIPES.single { it.result == Items.HALF_MADE_BOWL_9563 }
        assertEquals(listOf(Items.HALF_BAKED_BOWL to Items.CHOCOLATE_BAR, Items.HALF_BAKED_BOWL to Items.EQUA_LEAVES), bomb.pairs)
    }
}
