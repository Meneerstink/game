package gg.rsmod.plugins.content.n11

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** SNELPLAN 31-12 blok F: figures from the wiki that live in data files or script tables (food, spells, shops, weapon speeds). */
class SnelplanF3112Tests {
    private val content = "src/main/kotlin/gg/rsmod/plugins/content/"

    private fun text(path: String) = File(content + path).readText()

    private val items: Map<Int, Map<String, String>> by lazy {
        val all = HashMap<Int, MutableMap<String, String>>()
        var current: MutableMap<String, String>? = null
        File("../../data/cfg/items.yml").forEachLine { line ->
            if (line.startsWith("- id: ")) {
                current = all.getOrPut(line.substring(6).trim().toInt()) { HashMap() }
            } else if (line.startsWith("    ") && ':' in line) {
                val key = line.substringBefore(':').trim()
                assertTrue(current?.put(key, line.substringAfter(':').trim()) == null || key == "level" || key == "- skill", "double $key: $line")
            }
        }
        all
    }

    @Test
    fun `weapons swing at the speed of the wiki`() {
        // RuneScape Wiki 2011 (ticks = 10 - aspeed); decorative swords also OSRS Wiki.
        val ticks = mapOf(4068 to 5, 4503 to 5, 4508 to 5, 18705 to 5, 14679 to 5, 14684 to 6, 15403 to 7, 20929 to 7, 21364 to 7, 21365 to 7, 5646 to 6, 5652 to 6, 14713 to 3, 21744 to 5, 20785 to 5, 15438 to 5)
        assertEquals(ticks, ticks.keys.associateWith { items.getValue(it).getValue("attack_speed").toInt() })
    }

    @Test
    fun `bonuses follow the wiki and the striped shirt keeps the arms`() {
        assertEquals("15", items.getValue(21340)["melee_strength"])
        assertEquals("0", items.getValue(20762)["defence_stab"])
        assertEquals("3", items.getValue(1033)["prayer"])
        assertEquals("4", items.getValue(12666)["absorb_ranged"])
        for (id in listOf(7110, 13358, 13360, 13362)) assertEquals("false", items.getValue(id)["remove_arms"], "$id")
    }

    @Test
    fun `spells and herbs give the wiki experience`() {
        assertTrue("LUNAR_TROLLHEIM(\"Trollheim Teleport\", TeleportType.LUNAR, Area(2830, 3676, 2832, 3678), 101.0" in text("magic/teleports/TeleportSpell.kt"))
        assertTrue("Triple(Tile(2831, 3677, 0), 102.0" in text("magic/lunar/lunar_spells.plugin.kts"))
        val bolts = text("magic/standard/standard_utility_spells.plugin.kts")
        assertTrue("SAPPHIRE_BOLTS_E, 7, 17.5" in bolts && "PEARL_BOLTS_E, 24, 29.5" in bolts)
        assertTrue("experience = 7.5" in text("skills/herblore/HerbData.kt").substringAfter("SPIRIT_WEED(").substringBefore("),"))
    }

    @Test
    fun `the stalls carry the whole wiki stock with price and restock time`() {
        val bulk = text("mechanics/shops/bulk_shops.plugin.kts").lines().first { "\"Vermundi's Clothes Stall\"" in it }
        val prices = gg.rsmod.plugins.content.mechanics.shops.BulkShopPrices.PRICES.getValue("Vermundi's Clothes Stall")
        val restock = File("../../data/cfg/shops/restock.tsv").readLines()
        for ((id, price) in mapOf(5048 to 455, 5036 to 715, 5042 to 364, 5024 to 650, 5030 to 585)) {
            assertTrue("$id to 3" in bulk, "$id")
            assertEquals(price, prices[id])
            assertTrue(restock.any { it.startsWith("Vermundi's Clothes Stall\t$id\t") }, "$id")
        }
    }
}
