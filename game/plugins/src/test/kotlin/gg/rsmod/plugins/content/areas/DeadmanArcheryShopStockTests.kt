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
}
