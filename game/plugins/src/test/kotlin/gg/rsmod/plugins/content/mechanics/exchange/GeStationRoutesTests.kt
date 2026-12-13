package gg.rsmod.plugins.content.mechanics.exchange

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.wilderness.FountainOfRune
import gg.rsmod.plugins.content.items.armor.BarrowsRepair
import gg.rsmod.plugins.content.items.armor.CombatPoints
import gg.rsmod.plugins.content.items.forging.AnvilForging
import gg.rsmod.plugins.content.items.osrs.BarkArmour
import gg.rsmod.plugins.content.items.pestle_and_mortar.PestleAndMortarData
import gg.rsmod.plugins.content.quests.foundation.extra.ScorpionCatcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** GE-HUIS-OPLADEN: what a fountain, an anvil, an altar or a pestle makes never sells for more than what went in costs. */
class GeStationRoutesTests {
    private fun bid(
        item: Int,
        own: Int,
        prices: Map<Int, Int>,
    ): Int = GeHouseLoops.bound(item, GeHouseQuote(own, own)) { id -> prices[id]?.let { GeHouseQuote(it, it) } }.bid

    @Test
    fun `charging empty jewellery at the fountain of rune no longer pays`() {
        // Testserver 12-12: bought empty, charged for free, sold full: +3,271 a necklace and +1,633 a ring.
        assertEquals(12_252, bid(FountainOfRune.SKILLS_6, 15_839, mapOf(Items.SKILLS_NECKLACE to 12_252)))
        assertEquals(11_733, bid(FountainOfRune.WEALTH_5, 13_638, mapOf(Items.RING_OF_WEALTH to 11_733)))
        assertEquals(17_625, bid(FountainOfRune.GLORY_T6, 50_448, mapOf(Items.AMULET_OF_GLORY_T1 to 17_625, Items.AMULET_OF_GLORY_T to 44_305)))
        assertEquals(10_000, bid(FountainOfRune.SKILLS_6, 10_000, mapOf(Items.SKILLS_NECKLACE to 12_252)), "a fair price stays")
    }

    @Test
    fun `every piece the fountain charges bounds the full one`() {
        for ((empty, charged) in FountainOfRune.CHARGES) {
            assertTrue(GeHouseLoops.routesOf(charged.first).any { it.makes && it.parts == mapOf(empty to 1) }, "$empty -> ${charged.first}")
        }
    }

    @Test
    fun `anvil, altar and pestle recipes are bound to their ingredients`() {
        for (recipe in AnvilForging.RECIPES) {
            assertTrue(GeHouseLoops.routesOf(recipe.product).any { it.makes && it.parts.keys == setOf(recipe.first, recipe.second) }, "${recipe.product}")
        }
        for (infusion in BarkArmour.INFUSIONS) {
            val price = bid(infusion.result, 10_000_000, mapOf(infusion.splitbark to 1_000, infusion.rune to 5))
            assertEquals(1_000 + 5 * infusion.runes, price, "${infusion.result}")
        }
        for (grind in PestleAndMortarData.values) assertEquals(7, bid(grind.result, 500, mapOf(grind.source to 7)), grind.name)
    }

    @Test
    fun `a broken barrows or moon piece repaired at the armour stand never sells for more than it cost`() {
        val repaired = CombatPoints.chains.filter { it.coinsPerPoint > 0 && it.unused >= 0 }
        assertTrue(repaired.size >= 24, "${repaired.size} chains")
        for (chain in repaired) {
            val atBob = chain.total * chain.coinsPerPoint
            val atStand = BarrowsRepair.standCost(atBob, 99)
            assertTrue(atStand < atBob, chain.displayName)
            val paid = bid(chain.unused, 100_000_000, mapOf(chain.end to 20_000))
            assertTrue(paid <= 20_000 + atStand, "${chain.displayName}: $paid for 20000 + $atStand")
            assertTrue(paid >= 20_000 + atBob * 45 / 100, "${chain.displayName}: $paid")
        }
    }

    @Test
    fun `plank and superglass spells bound their product`() {
        // Plank Make asks 1,050 instead of the sawmill's 1,500; the rest of the discount is spent on runes.
        val planks = mapOf(Items.MAHOGANY_LOGS to 500, Items.ASTRAL_RUNE to 150, Items.NATURE_RUNE to 100)
        assertEquals(500 + 1_050 + 2 * 150 + 100, bid(Items.MAHOGANY_PLANK, 2_400, planks))
        // 10 ash + 10 buckets of sand at 100 each, 10 empty buckets back at 35: 1,650 for 13 glass.
        val glass = mapOf(Items.SODA_ASH to 100, Items.BUCKET_OF_SAND to 100, Items.BUCKET to 35)
        assertEquals(1_650 / 13, bid(Items.MOLTEN_GLASS, 400, glass))
    }

    @Test
    fun `Thormac bids account for his fee and the appropriate battlestaff`() {
        for ((staff, mystic) in ScorpionCatcher.STAVES) {
            assertEquals(48_000, bid(mystic, 60_000, mapOf(staff to 8_000)))
        }
    }

    @Test
    fun `dialogue purchases cannot be resold for more than their lowest fee`() {
        assertEquals(1, bid(Items.KEBAB, 91, emptyMap()))
        assertEquals(20, bid(Items.SHIP_TICKET, 7_750, emptyMap()))
    }

    @Test
    fun `blessing a symbol or a clay ring no longer pays`() {
        assertEquals(120, bid(Items.HOLY_SYMBOL, 353, mapOf(Items.UNBLESSED_SYMBOL to 120)))
        assertEquals(100, bid(Items.RING_OF_DEVOTION, 156, mapOf(Items.CLAY_RING to 100)))
    }
}
