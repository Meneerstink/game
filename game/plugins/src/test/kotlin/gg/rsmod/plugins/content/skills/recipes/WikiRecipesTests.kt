package gg.rsmod.plugins.content.skills.recipes

import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.mechanics.exchange.GeHouseLoops
import gg.rsmod.plugins.content.mechanics.exchange.GeHouseQuote
import gg.rsmod.plugins.content.skills.cooking.CookingData
import gg.rsmod.plugins.content.skills.fletching.feathering.FeatheringData
import gg.rsmod.plugins.content.skills.smithing.data.BarProducts
import gg.rsmod.plugins.content.skills.smithing.data.BarType
import gg.rsmod.plugins.content.skills.smithing.data.SmeltingData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** AUDIT-2612: the recipes that were missing, next to the OSRS Wiki recipe tables of 26-12-2026. */
class WikiRecipesTests {
    private fun of(result: Int) = WikiRecipes.ALL.filter { it.result == result }

    @Test
    fun `clay becomes soft with every water container and the container comes back`() {
        assertEquals(
            mapOf(Items.BUCKET_OF_WATER to Items.BUCKET, Items.JUG_OF_WATER to Items.JUG, Items.BOWL_OF_WATER to Items.BOWL, Items.VIAL_OF_WATER to Items.VIAL),
            of(Items.SOFT_CLAY).associate { r -> r.parts.keys.single { it != Items.CLAY } to r.back.single() },
        )
    }

    @Test
    fun `brutal arrows go by six with a hammer`() {
        val expected =
            mapOf(
                Items.BRONZE_BRUTAL to (7 to 8.4), Items.IRON_BRUTAL to (18 to 15.6), Items.STEEL_BRUTAL to (33 to 30.6), Items.BLACK_BRUTAL to (38 to 39.0),
                Items.MITHRIL_BRUTAL to (49 to 45.0), Items.ADAMANT_BRUTAL to (62 to 61.2), Items.RUNE_BRUTAL to (77 to 75.0),
            )
        for ((brutal, stats) in expected) {
            val recipe = of(brutal).single()
            assertEquals(stats, recipe.level to recipe.xp)
            assertEquals(listOf(6, 6), recipe.parts.values.toList())
            assertEquals(6, recipe.amount)
            assertEquals(Items.HAMMER, recipe.tool)
            assertEquals(Skills.FLETCHING, recipe.skill)
        }
    }

    @Test
    fun `ten dragon bolts give 120 experience at level 84`() {
        val bolts = FeatheringData.DRAGON_BOLTS
        assertEquals(84, bolts.levelRequirement)
        assertEquals(120.0, bolts.experience * 10)
    }

    @Test
    fun `a pair of items never offers the same product twice`() {
        for ((pair, recipes) in WikiRecipes.BY_PAIR) {
            assertEquals(recipes.size, recipes.map { it.result }.distinct().size, "pair $pair")
            assertTrue(recipes.none { it.result in it.parts.keys }, "pair $pair makes itself")
        }
        val bark = assertNotNull(WikiRecipes.BY_PAIR[Items.BARK to Items.FINE_CLOTH])
        assertEquals(5, bark.size)
    }

    @Test
    fun `a dyed cape keeps no way to its own colour`() {
        assertEquals(7 * 7, WikiRecipes.ALL.count { it.line == "You dye the cape." })
    }

    @Test
    fun `the house never pays more for soft clay than the clay costs`() {
        val quote = GeHouseLoops.bound(Items.SOFT_CLAY, GeHouseQuote(300, 290)) { id -> if (id == Items.CLAY) GeHouseQuote(100, 90) else null }
        assertTrue(quote.bid <= 100, "bid ${quote.bid}")
    }

    @Test
    fun `raw meat goes on the spit at its cooking level with firemaking 20 and roasts over a fire only`() {
        val expected =
            mapOf(
                Items.SKEWERED_BIRD_MEAT to (11 to 62.5), Items.SKEWERED_RABBIT to (16 to 72.5),
                Items.SKEWERED_BEAST to (21 to 82.5), Items.SKEWERED_CHOMPY to (30 to 100.0),
            )
        for ((skewered, stats) in expected) {
            val recipe = of(skewered).single()
            assertEquals(stats.first, recipe.level)
            assertEquals(Skills.FIREMAKING to 20, recipe.also)
            val roast = CookingData.cookingDefinitions.getValue(skewered)
            assertEquals(stats, roast.levelRequirement to roast.experience)
            assertEquals(Items.IRON_SPIT, roast.leftover)
            assertTrue(roast.fireOnly && !roast.rangeOnly)
        }
    }

    @Test
    fun `a kebbit spike becomes twelve bolts with a chisel`() {
        assertEquals(listOf(12, 32), of(Items.KEBBIT_BOLTS).single().let { listOf(it.amount, it.level) })
        assertEquals(listOf(12, 42), of(Items.LONG_KEBBIT_BOLTS).single().let { listOf(it.amount, it.level) })
        assertEquals(listOf(Items.CHISEL to Items.KEBBIT_SPIKE), of(Items.KEBBIT_BOLTS).single().pairs)
    }

    @Test
    fun `blurite and the iron spit ask the OSRS levels`() {
        assertEquals(13, SmeltingData.BLURITE.levelRequired)
        assertEquals(17.5, BarType.BLURITE.experience)
        assertEquals(17, BarProducts.IRON_SPIT.level)
    }
}
