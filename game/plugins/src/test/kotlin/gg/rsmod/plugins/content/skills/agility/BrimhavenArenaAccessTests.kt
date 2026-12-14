package gg.rsmod.plugins.content.skills.agility

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BrimhavenArenaAccessTests {
    @Test
    fun `only one full payment is taken per entry`() {
        val player = BacklogBundleWorld.player()
        player.tile = Tile(2809, 3193)
        player.inventory[0] = Item(Items.COINS_995, 199)
        BrimhavenArenaAccess.pay(player)
        assertEquals(199, player.inventory.getItemCount(Items.COINS_995))
        assertFalse(BrimhavenArenaAccess.enter(player))
        assertEquals(Tile(2809, 3193), player.tile)

        player.inventory[0] = Item(Items.COINS_995, 450)
        BrimhavenArenaAccess.pay(player)
        BrimhavenArenaAccess.pay(player)
        assertEquals(250, player.inventory.getItemCount(Items.COINS_995))
        assertTrue(BrimhavenArenaAccess.enter(player))
        assertEquals(Tile(2805, 9589, 3), player.tile)
        assertFalse(BrimhavenArenaAccess.enter(player))
    }
}
