package gg.rsmod.plugins.content.areas.falador

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.content.skills.summoning.SummoningTestCache
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MoleLairTests {
    private val definitions = SummoningTestCache.definitions

    @Test
    fun `six hills in the park lead into the lair and the rope leads back to the park`() {
        assertEquals(6, MoleLair.HILLS.size)
        assertTrue(MoleLair.inside(MoleLair.LANDING))
        assertTrue(MoleLair.HILLS.none { MoleLair.inside(it) })
        assertFalse(MoleLair.inside(MoleLair.EXIT))
        assertTrue(MoleLair.inside(Tile(1752, 5136)), "the rope is in the lair")
        assertTrue(MoleLair.HILLS.any { it.getDistance(MoleLair.EXIT) <= 2 }, "the rope ends next to a hill")
        assertTrue(definitions.get(ObjectDef::class.java, Objs.ROPE_12230).options.any { it.equals("Climb", true) })
    }

    @Test
    fun `the worn options of the falador shield and the ardougne cloak are still in the cache`() {
        fun worn(id: Int) = definitions.get(ItemDef::class.java, id).equipmentMenu.filterNotNull()
        val shields = listOf(Items.FALADOR_SHIELD_1, Items.FALADOR_SHIELD_2, Items.FALADOR_SHIELD_3, Items.FALADOR_SHIELD_4)
        assertTrue(shields.all { "Emote" in worn(it) })
        assertTrue("Find-mole" in worn(Items.FALADOR_SHIELD_4))
        assertTrue("Summoning-restore" in worn(Items.ARDOUGNE_CLOAK_4))
    }
}
