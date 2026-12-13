package gg.rsmod.plugins.content.areas.mudskipperpoint

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SkippyTests {
    @Test
    fun `Skippy accepts water tea and cure in order and advances the persistent morph`() {
        val player = BacklogBundleWorld.player()
        val spawn = player.world.definitions.get(NpcDef::class.java, 2795)
        assertEquals(Skippy.forms, requireNotNull(spawn.transforms).toList())
        player.inventory.add(Items.BUCKET_OF_WATER)
        player.inventory.add(Items.NETTLE_TEA)
        player.inventory.add(Items.HANGOVER_CURE)

        assertFalse(Skippy.give(player, Items.NETTLE_TEA))
        assertTrue(Skippy.give(player, Items.BUCKET_OF_WATER))
        assertEquals(Skippy.Stage.COLD, Skippy.stage(player))
        assertFalse(Skippy.give(player, Items.HANGOVER_CURE))
        assertTrue(Skippy.give(player, Items.NETTLE_TEA))
        assertEquals(Skippy.Stage.HUNGOVER, Skippy.stage(player))
        assertTrue(Skippy.give(player, Items.HANGOVER_CURE))
        assertEquals(Skippy.Stage.SOBER, Skippy.stage(player))
        assertFalse(Skippy.give(player, Items.HANGOVER_CURE))
        assertEquals(2, player.inventory.getItemCount(Items.BUCKET))
        assertEquals(1, player.inventory.getItemCount(Items.BOWL))
        assertEquals(0, player.inventory.getItemCount(Items.HANGOVER_CURE))
    }
}
