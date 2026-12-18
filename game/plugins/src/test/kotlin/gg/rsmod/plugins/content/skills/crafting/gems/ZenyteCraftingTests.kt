package gg.rsmod.plugins.content.skills.crafting.gems

import gg.rsmod.plugins.api.cfg.Items
import kotlin.test.Test
import kotlin.test.assertEquals

/** DONORS-HERCONTROLE-ALLES-1712 (crafting): zenyte chain naast Friendscape Crafting.kt + Zenyte CraftingDefinitions/UncutZenyteCreationAction. */
class ZenyteCraftingTests {
    @Test
    fun `uncut zenyte cuts at 89 for 200 xp (Friendscape crafting_cut_zenyte, Zenyte GemCuttingData)`() {
        val gem = GemData.gemDefinitions.getValue(Items.UNCUT_ZENYTE)
        assertEquals(Items.ZENYTE, gem.cut)
        assertEquals(89, gem.levelRequirement)
        assertEquals(200.0, gem.experience)
        assertEquals(-1, gem.lowChance, "zenyte never crushes")
    }

    @Test
    fun `zenyte shard on uncut onyx makes uncut zenyte for 15 xp (Zenyte UncutZenyteCreationAction)`() {
        assertEquals(Items.ZENYTE_SHARD, ZenyteInfusion.SHARD)
        assertEquals(Items.UNCUT_ONYX, ZenyteInfusion.ONYX)
        assertEquals(Items.UNCUT_ZENYTE, ZenyteInfusion.RESULT)
        assertEquals(15.0, ZenyteInfusion.EXPERIENCE)
    }
}
