package gg.rsmod.plugins.content.skills.farming

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.skills.farming.data.Patch
import gg.rsmod.plugins.content.skills.farming.data.Seed
import gg.rsmod.plugins.content.skills.farming.logic.PatchState
import gg.rsmod.plugins.content.skills.farming.logic.handler.ProtectHandler
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LletyaFruitTreeTests {
    @Test
    fun `the real Lletya patch can be protected once for the crop payment`() {
        val player = BacklogBundleWorld.player()
        val patch = Patch.LletyaFruitTree
        val mapObject = player.world.getObject(Tile(2345, 3162), ObjectType.INTERACTABLE)
        assertEquals(patch, mapObject?.let { Patch.byPatchId(it.id) })

        Patch.initialize(player.world)
        val state = PatchState(patch, player)
        state.clear()
        val protection = ProtectHandler(state, patch, player)
        assertFalse(protection.canProtect())
        state.plantSeed(Seed.Papaya)

        repeat(9) { player.inventory[it] = Item(Items.PINEAPPLE) }
        assertFalse(protection.protect())
        assertEquals(9, player.inventory.getItemCount(Items.PINEAPPLE))

        player.inventory[9] = Item(Items.PINEAPPLE)
        player.inventory[10] = Item(Items.PINEAPPLE)
        assertTrue(protection.protect())
        assertTrue(state.isProtectedThroughPayment)
        assertFalse(protection.protect())
        assertEquals(1, player.inventory.getItemCount(Items.PINEAPPLE))
    }
}
