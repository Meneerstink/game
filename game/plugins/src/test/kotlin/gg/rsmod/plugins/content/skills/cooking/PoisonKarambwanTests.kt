package gg.rsmod.plugins.content.skills.cooking

import gg.rsmod.plugins.api.cfg.Items
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** SKILLS-OSRS-GATEN/08: OSRS Wiki Poison karambwan - cook a raw karambwan with the poison choice, Cooking 1, 80 xp, never burns. */
class PoisonKarambwanTests {
    @Test
    fun `poison karambwan is level 1, 80 xp and never burns`() {
        val d = CookingData.POISON_KARAMBWAN
        assertEquals(Items.RAW_KARAMBWAN, d.raw)
        assertEquals(Items.POISON_KARAMBWAN, d.cooked)
        assertEquals(Items.POISON_KARAMBWAN, d.burnt, "no burnt poison karambwan")
        assertEquals(1, d.levelRequirement)
        assertEquals(80.0, d.experience)
        assertEquals(255, d.lowChance)
    }

    @Test
    fun `the raw karambwan still maps to the thorough cook`() {
        assertEquals(CookingData.KARAMBWAN, CookingData.cookingDefinitions[Items.RAW_KARAMBWAN])
    }

    @Test
    fun `the cook menu offers both karambwans`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/skills/cooking/raw_food_cooking.plugin.kts").readText()
        assertTrue("Items.COOKED_KARAMBWAN,\n                    Items.POISON_KARAMBWAN," in src.replace("\r\n", "\n"))
        assertTrue("Items.POISON_KARAMBWAN -> CookingData.POISON_KARAMBWAN to false" in src)
    }
}
