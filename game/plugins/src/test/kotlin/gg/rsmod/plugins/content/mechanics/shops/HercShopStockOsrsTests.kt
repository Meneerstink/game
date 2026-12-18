package gg.rsmod.plugins.content.mechanics.shops

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * HERC stap 6 N1 (18-12) ITEMS-WINKELS-GE: the beginvoorraad of 734 shop rows follows the OSRS Wiki storeline
 * (work/claude-scripts/tmp/winkel-diff.tsv VOORRAAD, patched by work/hercontrole/n1kaart/stockpatch.py). Prices are NOT
 * changed here (geld = besluit eigenaar). One sample per source: hand-written shop, bulk shop, wiki-shops.json.
 */
class HercShopStockOsrsTests {
    private val plugins = File("src/main/kotlin/gg/rsmod/plugins/content")

    private fun text(path: String) = File(plugins, path).readText()

    @Test
    fun `Lundail's rune shop stocks the OSRS amounts`() {
        val lundail = text("areas/wilderness/lundail.plugin.kts")
        listOf("FIRE_RUNE" to 200, "WATER_RUNE" to 200, "AIR_RUNE" to 200, "EARTH_RUNE" to 200, "MIND_RUNE" to 140, "BODY_RUNE" to 140,
            "NATURE_RUNE" to 250, "CHAOS_RUNE" to 250, "LAW_RUNE" to 250, "COSMIC_RUNE" to 20, "DEATH_RUNE" to 250)
            .forEach { (rune, amount) -> assertTrue(rune, Regex("Items\\.$rune, amount = $amount,").containsMatchIn(lundail)) }
    }

    @Test
    fun `Aubury and the bulk Aemad shop stock the OSRS amounts`() {
        // n3 WINKELS-OSRS-AFWIJKING adds sellPrice = 4 to the same row (proef ronde 2): only the stock is checked here.
        assertTrue(Regex("ShopItem\\(Items\\.FIRE_RUNE, 5000[,)]").containsMatchIn(text("areas/varrock/aubury.plugin.kts")))
        val aemad = text("mechanics/shops/bulk_shops.plugin.kts").lines().first { it.contains("BulkShop(\"Aemad's Adventuring Supplies\"") }
        listOf("227 to 500", "1265 to 2", "1759 to 30", "882 to 500", "954 to 20", "970 to 50").forEach { assertTrue(it, aemad.contains(it)) }
    }

    @Test
    fun `wiki-shops json keeps the OSRS stock of The Other Inn`() {
        val json = File("../../data/cfg/shops/wiki-shops.json").readText()
        val other = json.substringAfter("\"title\": \"The Other Inn\"").substringBefore("\"title\":")
        // The Other Inn (OSRS Wiki storeline): beer stock 3, price column untouched.
        assertTrue(other, Regex("1917,\\s*3,\\s*2").containsMatchIn(other))
    }
}
