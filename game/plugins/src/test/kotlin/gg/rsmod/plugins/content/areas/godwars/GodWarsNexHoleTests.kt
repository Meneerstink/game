package gg.rsmod.plugins.content.areas.godwars

import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.fs.def.VarbitDef
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.container.ItemTransaction
import gg.rsmod.game.model.varp.VarpSet
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.getVarbit
import gg.rsmod.plugins.content.skills.summoning.SummoningTestCache
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * BOSSES-BARROWS-GWD 25 (nachtrun 02-12). The bot (probes/gwd_nex.py) found the Zaros-wing hole 57254 answering 'Nothing interesting
 * happens.': it is a multiloc on varbit 8726 (0 = 57255 'Tie-rope', 1 = 57256 'Climb-down') and only Climb-down had a handler.
 */
class GodWarsNexHoleTests {
    private val defs = SummoningTestCache.definitions

    private fun player(hasRope: Boolean): Player {
        val world = mockk<World>(relaxed = true)
        every { world.definitions } returns defs
        val varp = defs.get(VarbitDef::class.java, GodWars.NEX_HOLE_ROPE_VARBIT).varp
        val removal = mockk<ItemTransaction>(relaxed = true) { every { hasSucceeded() } returns hasRope }
        return mockk<Player>(relaxed = true).also {
            every { it.world } returns world
            every { it.varps } returns VarpSet(setOf(varp))
            every { it.inventory.remove(Items.ROPE) } returns removal
        }
    }

    @Test fun `the cache hole is a rope multiloc on varbit 8726 - tie-rope first, then climb-down`() {
        val hole = defs.get(ObjectDef::class.java, 57254)
        assertEquals(GodWars.NEX_HOLE_ROPE_VARBIT, hole.varbit)
        // ObjectDef keeps the 667 decoder's trailing fallback slot (count + 2), here -1
        assertEquals(listOf(57255, 57256), hole.transforms?.toList()?.take(2))
        assertTrue(defs.get(ObjectDef::class.java, 57255).options.any { it.equals("Tie-rope", true) })
        assertTrue(defs.get(ObjectDef::class.java, 57256).options.any { it.equals("Climb-down", true) })
    }

    @Test fun `tying a rope uses it up and shows the climb-down hole`() {
        val p = player(hasRope = true)
        assertTrue(GodWars.tieNexHoleRope(p))
        assertEquals(1, p.getVarbit(GodWars.NEX_HOLE_ROPE_VARBIT))
        verify(exactly = 1) { p.inventory.remove(Items.ROPE) }
    }

    @Test fun `without a rope the hole stays closed`() {
        val p = player(hasRope = false)
        kotlin.test.assertFalse(GodWars.tieNexHoleRope(p))
        assertEquals(0, p.getVarbit(GodWars.NEX_HOLE_ROPE_VARBIT))
    }

    @Test fun `once tied no second rope is taken`() {
        val p = player(hasRope = true)
        GodWars.tieNexHoleRope(p)
        GodWars.tieNexHoleRope(p)
        verify(exactly = 1) { p.inventory.remove(Items.ROPE) }
    }

    @Test fun `both hole children have a handler`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/areas/godwars/godwars_dungeon.plugin.kts").readText()
        assertTrue("on_obj_option(obj = Objs.HOLE_57255, option = \"Tie-rope\")" in src)
        assertTrue("on_obj_option(obj = Objs.HOLE_57256, option = \"climb-down\")" in src)
    }
}
