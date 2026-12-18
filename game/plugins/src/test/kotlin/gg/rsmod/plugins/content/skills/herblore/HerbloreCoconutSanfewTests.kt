package gg.rsmod.plugins.content.skills.herblore

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.skills.herblore.mixing.PotionData
import kotlin.test.Test
import kotlin.test.assertEquals

/** DONORS-HERCONTROLE-ALLES-1712: Antidote+/++, Weapon poison+/++ and Sanfew serum = Zenyte Combine.java:97-149 (OSRS Wiki values). */
class HerbloreCoconutSanfewTests {
    private fun row(product: Int) = PotionData.definitions.getValue(product)

    private fun check(product: Int, primary: Int, secondary: Int, level: Int, xp: Double) {
        val r = row(product)
        assertEquals(listOf(primary, secondary, level), listOf(r.primary, r.secondary, r.levelRequirement), "${r.name}")
        assertEquals(xp, r.experience, "${r.name} xp")
    }

    @Test
    fun `coconut milk potions follow the donor`() {
        check(Items.ANTIPOISON_UNF, Items.COCONUT_MILK, Items.CLEAN_TOADFLAX, 68, 0.0)
        check(Items.ANTIPOISON_3_5945, Items.ANTIPOISON_UNF, Items.YEW_ROOTS, 68, 155.0)
        check(Items.ANTIPOISON_UNF_5951, Items.COCONUT_MILK, Items.CLEAN_IRIT, 79, 0.0)
        check(Items.ANTIPOISON_3_5954, Items.ANTIPOISON_UNF_5951, Items.MAGIC_ROOTS, 79, 177.5)
        check(Items.WEAPON_POISON_UNF, Items.COCONUT_MILK, Items.CACTUS_SPINE, 73, 0.0)
        check(Items.WEAPON_POISON_5937, Items.WEAPON_POISON_UNF, Items.RED_SPIDERS_EGGS, 73, 165.0)
        check(Items.WEAPON_POISON_UNF_5939, Items.COCONUT_MILK, Items.CAVE_NIGHTSHADE, 82, 0.0)
        check(Items.WEAPON_POISON_5940, Items.WEAPON_POISON_UNF_5939, Items.POISON_IVY_BERRIES, 82, 190.0)
    }

    @Test
    fun `sanfew serum is three steps per dose`() {
        check(Items.MIXTURE__STEP_1_4, Items.SUPER_RESTORE_4, Items.UNICORN_HORN_DUST, 65, 63.0)
        check(Items.MIXTURE__STEP_2_4, Items.MIXTURE__STEP_1_4, Items.CLEAN_SNAKE_WEED, 65, 72.0)
        check(Items.SANFEW_SERUM_4, Items.MIXTURE__STEP_2_4, Items.NAIL_BEAST_NAILS, 65, 192.0)
        check(Items.MIXTURE__STEP_1_1, Items.SUPER_RESTORE_1, Items.UNICORN_HORN_DUST, 65, 31.5)
        check(Items.SANFEW_SERUM_3, Items.MIXTURE__STEP_2_3, Items.NAIL_BEAST_NAILS, 65, 160.0)
        check(Items.SANFEW_SERUM_2, Items.MIXTURE__STEP_2_2, Items.NAIL_BEAST_NAILS, 65, 128.0)
    }

    @Test
    fun `every ingredient pair makes one product`() {
        val pairs = PotionData.values().map { setOf(it.primary, it.secondary) }
        assertEquals(pairs.size, pairs.toSet().size, "duplicate primary+secondary pair in PotionData")
    }
}
