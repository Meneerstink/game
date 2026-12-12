package gg.rsmod.plugins.content.mechanics.exchange

import com.displee.cache.CacheLibrary
import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.items.potion.PotionDecanting
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** GE-HUIS-OVERGIETEN: the same doses, fruit or pieces in another wrapping never sell for more than they cost. */
class GeRepackRoutesTests {
    private fun withDefinitions(block: (DefinitionSet) -> Unit) {
        val library = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
        try {
            val definitions = DefinitionSet()
            definitions.load(library, ItemDef::class.java)
            GeHouseLoops.useDefinitions(definitions)
            block(definitions)
        } finally {
            library.close()
        }
    }

    private fun bid(
        item: Int,
        own: Int,
        prices: Map<Int, Int>,
    ): Int = GeHouseLoops.bound(item, GeHouseQuote(own, own)) { id -> prices[id]?.let { GeHouseQuote(it, it) } }.bid

    @Test
    fun `pouring doses together or apart no longer pays`() =
        withDefinitions {
            // Testserver 12-12: two Antipoison+ (3) cost 200, the three (2) poured from them fetched 2,277.
            val antipoison = mapOf(Items.ANTIPOISON_3_5945 to 100, Items.VIAL to 4)
            assertEquals((2 * 100 + 4) / 3, bid(Items.ANTIPOISON_2_5947, 774, antipoison))
            // Merging four (3) into three (4) leaves an empty vial, which sells as well.
            assertEquals((4 * 100 - 4) / 3, bid(Items.ANTIPOISON_4_5943, 774, antipoison))
            assertEquals(50, bid(Items.ANTIPOISON_4_5943, 50, antipoison), "a fair price stays")
        }

    @Test
    fun `every dose of every potion that can be poured is bound to the other three`() =
        withDefinitions { definitions ->
            val families = PotionDecanting.cacheFamilies(definitions)
            assertTrue(families.size > 100, "only ${families.size} dose families")
            for (family in families) {
                for (id in family) {
                    val others = GeHouseLoops.routesOf(id).filter { it.kind == GeRepackRoutes.DECANT }.flatMap { it.parts.keys }.toSet() - Items.VIAL
                    assertEquals(family.toSet() - id, others, "doses behind $id")
                }
            }
        }

    @Test
    fun `filling a sack or a basket and opening a pack no longer pays`() =
        withDefinitions {
            val onions = mapOf(Items.ONION to 31, Items.EMPTY_SACK to 3)
            assertEquals(313, bid(Items.ONIONS_10, 1_318, onions))
            val apples = mapOf(Items.COOKING_APPLE to 43, Items.BASKET to 4)
            assertEquals(219, bid(Items.APPLES_5, 1_029, apples))
            val pack = GeHouseLoops.bound(Items.BASKET_PACK, GeHouseQuote(50, 50)) { id -> GeHouseQuote(4, 4).takeIf { id == Items.BASKET } }
            assertEquals(200, pack.ask, "50 baskets of 4 gp")
        }

    @Test
    fun `using a charge never raises what the house pays`() =
        withDefinitions {
            assertEquals(11_843, bid(Items.AMULET_OF_GLORY_3, 17_625, mapOf(Items.AMULET_OF_GLORY_4 to 11_843)))
            // Two steps: (6) to (4).
            assertEquals(12_399, bid(Items.SKILLS_NECKLACE_4, 24_301, mapOf(SKILLS_NECKLACE_5 to 20_200, SKILLS_NECKLACE_6 to 12_399)))
            // The second step of a two-dose mix.
            assertEquals(319, bid(Items.HUNTING_MIX_1, 47_058, mapOf(Items.HUNTING_MIX_2 to 319)))
            assertEquals(1_000, bid(MILESTONE_CAPE_80, 1_000, mapOf(MILESTONE_CAPE_90 to 90)), "a level, not a charge")
        }

    private companion object {
        const val SKILLS_NECKLACE_6 = 25636
        const val SKILLS_NECKLACE_5 = 25638
        const val MILESTONE_CAPE_90 = 20762
        const val MILESTONE_CAPE_80 = 20742
    }

    @Test
    fun `the house does not deal in random event gifts`() =
        withDefinitions { definitions ->
            definitions.get(ItemDef::class.java, Items.RANDOM_EVENT_GIFT_14664).tradeable = true
            val house = GrandExchangeService().apply { useDefinitions(definitions) }
            assertNull(house.houseQuote(Items.RANDOM_EVENT_GIFT_14664))
        }
}
