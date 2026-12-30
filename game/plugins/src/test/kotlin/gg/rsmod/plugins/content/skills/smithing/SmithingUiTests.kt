package gg.rsmod.plugins.content.skills.smithing

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.skills.smithing.data.BarProducts
import gg.rsmod.plugins.content.skills.smithing.data.BarType
import gg.rsmod.plugins.content.skills.smithing.data.SmithingType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * INTERFACES-OSRS-GROOTTE/27 (09-12): the OSRS smithing window 312 ([proc,smithing_setup] 430 / [proc,smithing_item] 431, Joshua-F
 * osrs-dumps). Every product we can smith has exactly one OSRS slot per bar; pickaxes (667 only) have none, as in OSRS.
 */
class SmithingUiTests {
    @Test
    fun `every product except the pickaxe has its own OSRS slot for its bar`() {
        for (bar in BarType.values) {
            val products = BarProducts.getBars(bar).filterNotNull()
            val shown = (9..38).mapNotNull { SmithingUi.productAt(bar, it) }
            assertEquals(shown.size, shown.toSet().size, "$bar: a product in two slots")
            for (p in products) {
                if (p.smithingType == SmithingType.TYPE_PICKAXE) {
                    assertTrue(p !in shown, "$bar: pickaxes are not on the OSRS anvil")
                } else {
                    assertTrue(p in shown, "$bar: ${p.name} has no slot")
                }
            }
            // never two products of this bar competing for one slot
            for ((slot, kinds) in SmithingUi.SLOT_TYPES) {
                assertTrue(products.count { it.smithingType in kinds } <= 1, "$bar slot $slot has more than one product")
            }
        }
    }

    @Test
    fun `the OSRS slots - dagger 9, platebody 22, lamp frame 28, studs 32, limbs 35 - and empty slots are hidden`() {
        assertEquals(SmithingType.TYPE_DAGGER, SmithingUi.productAt(BarType.BRONZE, 9)?.smithingType)
        assertEquals(SmithingType.TYPE_PLATEBODY, SmithingUi.productAt(BarType.RUNITE, 22)?.smithingType)
        assertEquals(SmithingType.TYPE_OIL_LANTERN, SmithingUi.productAt(BarType.IRON, 28)?.smithingType)
        assertEquals(SmithingType.TYPE_BULLSEYE, SmithingUi.productAt(BarType.STEEL, 28)?.smithingType)
        assertEquals(SmithingType.TYPE_STUDS, SmithingUi.productAt(BarType.STEEL, 32)?.smithingType)
        assertEquals(SmithingType.TYPE_WIRE, SmithingUi.productAt(BarType.BRONZE, 32)?.smithingType)
        assertEquals(SmithingType.TYPE_CROSSBOW_LIMBS, SmithingUi.productAt(BarType.IRON, 35)?.smithingType)
        assertNull(SmithingUi.productAt(BarType.BRONZE, 28), "bronze has no lamp frame")
        for (slot in listOf(36, 37, 38)) assertNull(SmithingUi.productAt(BarType.STEEL, slot), "slot $slot")
    }

    @Test
    fun `smithing a bar yields five javelin tips at the OSRS level and slot`() {
        val bars = listOf(BarType.BRONZE, BarType.IRON, BarType.STEEL, BarType.MITHRIL, BarType.ADAMANT, BarType.RUNITE)
        val items = listOf(Items.BRONZE_JAVELIN_TIPS, Items.IRON_JAVELIN_TIPS, Items.STEEL_JAVELIN_TIPS,
            Items.MITHRIL_JAVELIN_TIPS, Items.ADAMANT_JAVELIN_TIPS, Items.RUNE_JAVELIN_TIPS)
        val levels = listOf(6, 21, 36, 56, 76, 91)
        val experience = listOf(12.5, 25.0, 37.5, 50.0, 62.5, 75.0)
        for ((index, bar) in bars.withIndex()) {
            val slot = if (index < 4) 33 else 32
            val product = requireNotNull(SmithingUi.productAt(bar, slot))
            assertTrue(slot in SmithingUi.CLICK_SLOTS, "slot $slot can be clicked")
            assertEquals(items[index], product.result)
            assertEquals(levels[index], product.level)
            assertEquals(1, product.smithingType.barRequirement)
            assertEquals(5, product.smithingType.producedAmount)
            assertEquals(experience[index], product.barType.experience)
        }
    }

    @Test
    fun `every slot that shows a product can be clicked`() {
        for (bar in BarType.values) {
            for (slot in (9..38).filter { SmithingUi.productAt(bar, it) != null }) assertTrue(slot in SmithingUi.CLICK_SLOTS, "$bar slot $slot")
        }
    }

    @Test
    fun `texts follow smithing_item - bars orange or green, name black below the level, Smith set for more than one`() {
        assertEquals("1 bar", SmithingUi.barsText(1, 0))
        assertEquals("<col=00ff00>5 bars</col>", SmithingUi.barsText(5, 5))
        assertEquals("3 bars", SmithingUi.barsText(3, 2))
        assertEquals("<col=000000>Platebody</col>", SmithingUi.nameText("Platebody", 17, 18))
        assertEquals("Platebody", SmithingUi.nameText("Platebody", 18, 18))
        val nails = BarProducts.getBars(BarType.BRONZE).filterNotNull().first { it.smithingType == SmithingType.TYPE_NAILS }
        val dagger = BarProducts.getBars(BarType.BRONZE).filterNotNull().first { it.smithingType == SmithingType.TYPE_DAGGER }
        assertEquals("Smith set <col=ff9040>Bronze nails</col>", SmithingUi.opText(nails, "Bronze nails"))
        assertEquals("Smith <col=ff9040>Bronze dagger</col>", SmithingUi.opText(dagger, "Bronze dagger"))
        for (kinds in SmithingUi.SLOT_TYPES.values) kinds.forEach { assertTrue(it in SmithingUi.LABELS, "label for $it") }
    }

    /** Audit 30-12: in the 667 window (300) wire and studs listened to the buttons of the iron spit, and "Make 1" grapple tip made five. */
    @Test
    fun `every product of the 667 smithing window has its own four buttons`() {
        gg.rsmod.plugins.content.skills.smithing.data.SmithingType.values().filter { it.componentId > 0 }.forEach {
            assertEquals(listOf(it.componentId + 5, it.componentId + 4, it.componentId + 3, it.componentId + 2), it.buttonIds.toList(), it.name)
        }
    }
}
