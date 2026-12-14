package gg.rsmod.plugins.content.skills.woodcutting

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UndeadTreesTests {
    @Test
    fun `Draynor trees expose Chop when the blessed axe becomes available`() {
        val definitions = BacklogBundleWorld.world.definitions
        val tree = definitions.get(NpcDef::class.java, Npcs.TREE_152)
        val transforms = requireNotNull(tree.transforms)
        assertEquals(Npcs.UNDEAD_TREE, transforms[UndeadTrees.CHOP_STAGE])
        assertEquals("Chop", definitions.get(NpcDef::class.java, Npcs.UNDEAD_TREE).options[0])
    }

    @Test
    fun `chop needs a blessed axe and both levels and gives one twig per click`() {
        val player = BacklogBundleWorld.player()
        player.skills.setCurrentLevel(Skills.WOODCUTTING, 35)
        player.skills.setCurrentLevel(Skills.SLAYER, 18)
        player.inventory.add(Items.MITHRIL_HATCHET, 1)

        assertFalse(UndeadTrees.blessAxe(player))
        UndeadTrees.chop(player)
        assertEquals(0, player.inventory.getItemCount(Items.UNDEAD_TWIGS))
        assertEquals(1, player.inventory.getItemCount(Items.MITHRIL_HATCHET))

        player.inventory.add(Items.HOLY_SYMBOL, 1)
        assertTrue(UndeadTrees.blessAxe(player))
        assertEquals(1, player.inventory.getItemCount(Items.BLESSED_HATCHET))
        assertEquals(0, player.inventory.getItemCount(Items.MITHRIL_HATCHET))
        assertEquals(0, player.inventory.getItemCount(Items.HOLY_SYMBOL))

        player.skills.setCurrentLevel(Skills.SLAYER, 17)
        UndeadTrees.chop(player)
        assertEquals(0, player.inventory.getItemCount(Items.UNDEAD_TWIGS))

        player.skills.setCurrentLevel(Skills.SLAYER, 18)
        UndeadTrees.chop(player)
        assertEquals(1, player.inventory.getItemCount(Items.UNDEAD_TWIGS))
    }
}
