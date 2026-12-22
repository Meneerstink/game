package gg.rsmod.plugins.content.mechanics.shops

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * WINKELS-OSRS-AFWIJKING/01 (n3 nacht 18-12): starting stock of the linked OSRS shops follows the OSRS Wiki storeline
 * (reference/osrs-wiki-storeline-20261210.json, store_stock), 722 lines via work/nacht1812/n3/winkel_voorraad.py. Prices untouched.
 */
class OsrsShopStockTests {
    private val base = "src/main/kotlin/gg/rsmod/plugins/content/"

    private fun text(path: String) = File(base + path).readText()

    @Test
    fun `hand-written shops carry the wiki stock`() {
        assertTrue("ShopItem(Items.BRONZE_ARROW, 2000," in text("areas/varrock/lowe.plugin.kts"), "Lowe's bronze arrow 2000")
        assertTrue("ShopItem(Items.FIRE_RUNE, 5000," in text("areas/varrock/aubury.plugin.kts"), "Aubury's fire rune 5000 (sellPrice follows since eefa0c94c)")
        assertTrue("ShopItem(Items.MYSTIC_HAT, 1000," in text("areas/yanille/magic_guild/robe_store_owner.plugin.kts"), "Mystic hat 1000")
    }

    @Test
    fun `bulk shops carry the wiki stock`() {
        val bulk = text("mechanics/shops/bulk_shops.plugin.kts")
        val quality = bulk.substringAfter("BulkShop(\"Quality Weapons Shop\"", "").substringBefore("\n")
        assertTrue("1365 to 2," in quality && "888 to 800," in quality, "Quality Weapons Shop: steel battleaxe 2, mithril arrow 800 - $quality")
    }

    @Test
    fun `no hand-written shop puts two items in the same slot`() {
        val slot = Regex("""^\s*(items|sampleItems)\[(\d+)] = """)
        val doubles = mutableListOf<String>()
        File(base).walkTopDown().filter { it.name.endsWith(".plugin.kts") }.forEach { file ->
            val seen = mutableSetOf<String>()
            file.forEachLine { line ->
                if ("create_shop" in line) seen.clear()
                slot.find(line)?.let { if (!seen.add(it.value.trim())) doubles += "${file.name}: ${it.value.trim()}" }
            }
        }
        assertTrue(doubles.isEmpty(), "Kofi's Karamja General Store only showed its last item: $doubles")
    }

    @Test
    fun `the rest of point 01 follows the wiki`() {
        assertTrue("to 10," !in text("areas/wilderness/wilderness_cape_merchants.plugin.kts"), "team capes 100")
        assertTrue("ShopItem(Items.UNLIT_TORCH, 10," in text("areas/karamja/jiminua.plugin.kts"), "Jiminua sells unlit torches")
        assertTrue("ShopItem(Items.VIAL, 10," in text("areas/karamja/jiminua.plugin.kts"), "Jiminua sells the ordinary vial")
    }
}
