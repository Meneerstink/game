package gg.rsmod.plugins.content.areas.lumbridge

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.areas.yanille.SinisterChest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HamStoreroomsTests {
    @Test
    fun `the small chest rolls the 150 slots of the wiki`() {
        assertEquals(HamStorerooms.TOTAL, HamStorerooms.LOOT.sumOf { it.first })
        val rolls = (0 until HamStorerooms.TOTAL).map { HamStorerooms.loot(it, 99).map { item -> item.id to item.amount } }
        assertEquals(75, rolls.count { it == listOf(Items.COINS_995 to 99) })
        assertEquals(2, rolls.count { it.any { (id, _) -> id == Items.DIAMOND } })
        assertEquals(4, rolls.count { it.any { (id, _) -> id == Items.EMERALD } })
        assertTrue(HamStorerooms.loot(0, 0).isEmpty())
    }

    @Test
    fun `six chests take four keys`() {
        assertEquals(6, HamStorerooms.KEYS.size)
        assertEquals(3, HamStorerooms.KEYS.values.count { it == Items.STEEL_KEY })
        assertEquals(4, HamStorerooms.KEYS.values.toSet().size)
    }

    @Test
    fun `the sinister chest holds nine noted herbs`() {
        assertEquals(9, SinisterChest.LOOT.sumOf { it.amount })
        assertEquals(6, SinisterChest.LOOT.map { it.id }.toSet().size)
    }
}
