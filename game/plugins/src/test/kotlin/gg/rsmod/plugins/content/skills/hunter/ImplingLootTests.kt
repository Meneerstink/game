package gg.rsmod.plugins.content.skills.hunter

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Night run 26-12: the impling jars against the OSRS Wiki (26-12-2026). */
class ImplingLootTests {
    private fun tier(npc: Int) = checkNotNull(ImplingData.byNpc(npc))

    @Test
    fun `ten rare items share a tenth, the best jars are one flat list`() {
        assertEquals(10, ImplingData.RARE_PERCENT)
        val split = listOf(Npcs.BABY_IMPLING, Npcs.YOUNG_IMPLING, Npcs.GOURMET_IMPLING, Npcs.EARTH_IMPLING, Npcs.ESSENCE_IMPLING,
            Npcs.ECLECTIC_IMPLING, Npcs.NATURE_IMPLING)
        assertTrue(split.all { tier(it).rare.size == 10 })
        assertEquals(listOf(8, 9, 9, 9, 9, 9, 9), split.map { tier(it).common.size })
        assertEquals(21 to 0, tier(Npcs.MAGPIE_IMPLING).let { it.common.size to it.rare.size })
        assertEquals(19 to 0, tier(Npcs.NINJA_IMPLING).let { it.common.size to it.rare.size })
    }

    @Test
    fun `tuna is twice as common in a gourmet jar and black dragonhide in a magpie jar`() {
        assertEquals(2, tier(Npcs.GOURMET_IMPLING).common.count { it.first == Items.TUNA })
        assertEquals(2, tier(Npcs.MAGPIE_IMPLING).common.count { it == (Items.BLACK_DRAGONHIDE_NOTED to 6..6) })
        assertTrue(tier(Npcs.MAGPIE_IMPLING).common.any { it.first == Items.SINISTER_KEY })
        assertTrue(tier(Npcs.NINJA_IMPLING).common.any { it == (Items.PRAYER_POTION_3_NOTED to 4..4) })
    }

    @Test
    fun `only the gourmet jar can hold a grubby key`() {
        assertEquals(listOf(Npcs.GOURMET_IMPLING), ImplingData.JAR_TIERS.filter(ImplingData::grubbyKey).map { it.npcId })
    }
}
