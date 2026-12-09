package gg.rsmod.plugins.content.areas

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * DMM-OSRS-GELIJK 43: OSRS Wiki Deadman Mode - "the Dorgeshuun crossbow and related accessories being offered for sale at Lowe's
 * Archery Emporium in Varrock, Hickton's Archery Emporium in Catherby" (bone bolts, Lowe's page). Both hand-written shops list them.
 */
class DeadmanArcheryShopStockTests {
    @Test
    fun `Lowe's and Hickton's sell the Dorgeshuun crossbow and bone bolts`() {
        val base = "src/main/kotlin/gg/rsmod/plugins/content/areas/"
        for (file in listOf("varrock/lowe.plugin.kts", "catherby/hickton.plugin.kts")) {
            val text = File(base + file).readText()
            assertTrue("ShopItem(Items.DORGESHUUN_CBOW," in text, "$file sells the Dorgeshuun crossbow")
            assertTrue("ShopItem(Items.BONE_BOLTS," in text, "$file sells bone bolts")
        }
    }

    @Test
    fun `DMM 44 - the Ranging Guild's Bow and Arrow salesman (Dargaud's shop, npc 683) also sells the Dorgeshuun crossbow and bone bolts`() {
        val text = File("src/main/kotlin/gg/rsmod/plugins/content/mechanics/shops/bulk_shops.plugin.kts").readText()
        val start = text.indexOf("BulkShop(\"Dargaud's Bows And Arrows\", intArrayOf(683)")
        assertTrue(start >= 0, "the salesman keeps his one shop")
        val entry = text.substring(start).substringBefore("\n    BulkShop(")
        assertTrue("8880 to 5" in entry && "8882 to 1000" in entry, "Dorgeshuun crossbow + bone bolts in his stock")
        assertTrue(text.split("intArrayOf(683)").size == 2, "npc 683 has exactly one bulk shop")
    }
}
